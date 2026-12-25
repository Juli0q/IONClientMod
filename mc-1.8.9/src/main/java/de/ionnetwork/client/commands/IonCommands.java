package de.ionnetwork.client.commands;

import de.ionnetwork.client.IonCommandsProtocol;
import de.ionnetwork.client.lib.brigadier.CommandDispatcher;
import de.ionnetwork.client.lib.brigadier.LiteralMessage;
import de.ionnetwork.client.lib.brigadier.context.StringRange;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestion;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestions;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * What the current server told the client on {@link IonCommandsProtocol#CHANNEL}: its commands and
 * how long a chat message may be. Everything is forgotten on every Join Game, which the proxy sends
 * again on each server switch, so a server that says nothing gets vanilla 1.8 behaviour.
 *
 * <p>Only touched on the client thread: payloads are handed over by the network handler after
 * vanilla moved them there, and the chat screen runs there.
 */
public final class IonCommands {

    /** How long a suggestion request may go unanswered before it is asked again, and how often it is asked in all. */
    static final long ASK_AGAIN_MS = 500;
    static final int MAX_ASKS = 3;

    private static int maxChatLength = IonCommandsProtocol.VANILLA_CHAT_LENGTH;
    private static CommandDispatcher<Object> dispatcher;
    private static Consumer<byte[]> sender;

    private static int assemblingTree = -1;
    private static byte[][] treeParts;

    private static int nextRequestId;
    private static final Map<Integer, CompletableFuture<Suggestions>> pending = new HashMap<Integer, CompletableFuture<Suggestions>>();
    private static String pendingText;
    private static CompletableFuture<Suggestions> pendingFuture;
    private static long pendingAskedAt;
    private static int pendingAsks;

    private IonCommands() {
    }

    /** A new server: forget the last one's commands and limit, and send through {@code sender} from now on. */
    public static void reset(Consumer<byte[]> newSender) {
        maxChatLength = IonCommandsProtocol.VANILLA_CHAT_LENGTH;
        dispatcher = null;
        sender = newSender;
        assemblingTree = -1;
        treeParts = null;
        cancelPending();
    }

    /** The longest chat message the current server accepts. */
    public static int maxChatLength() {
        return maxChatLength;
    }

    /** The current server's commands, or null when it sent none. */
    public static CommandDispatcher<Object> dispatcher() {
        return dispatcher;
    }

    /** A payload on the channel. Anything malformed is ignored. */
    public static void handle(byte[] payload) {
        switch (IonCommandsProtocol.typeOf(payload)) {
            case IonCommandsProtocol.S2C_INFO: {
                Integer length = IonCommandsProtocol.decodeInfo(payload);
                if (length != null) {
                    maxChatLength = length;
                }
                break;
            }
            case IonCommandsProtocol.S2C_TREE_PART:
                handleTreePart(IonCommandsProtocol.decodeTreePart(payload));
                break;
            case IonCommandsProtocol.S2C_SUGGESTIONS:
                handleSuggestions(IonCommandsProtocol.decodeSuggestions(payload));
                break;
            default:
                break;
        }
    }

    private static void handleTreePart(IonCommandsProtocol.TreePart part) {
        if (part == null || part.count > IonCommandsProtocol.MAX_TREE_SIZE / IonCommandsProtocol.MAX_PART_SIZE) {
            return;
        }
        if (part.treeId != assemblingTree || treeParts == null || treeParts.length != part.count) {
            assemblingTree = part.treeId;
            treeParts = new byte[part.count][];
        }
        treeParts[part.part] = part.bytes;
        ByteArrayOutputStream joined = new ByteArrayOutputStream();
        for (byte[] bytes : treeParts) {
            if (bytes == null) {
                return;
            }
            joined.write(bytes, 0, bytes.length);
        }
        assemblingTree = -1;
        treeParts = null;
        IonCommandsProtocol.Tree tree = IonCommandsProtocol.decodeTree(joined.toByteArray());
        if (tree != null) {
            dispatcher = new CommandDispatcher<Object>(CommandTreeBuilder.build(tree,
                    (context, builder) -> requestSuggestions(builder.getInput())));
        }
    }

    /**
     * Asks the server for suggestions for {@code text}, the input up to the cursor. One request is
     * open at a time: asking about other text gives up on the previous one, which completes empty.
     */
    static CompletableFuture<Suggestions> requestSuggestions(String text) {
        if (pendingFuture != null && text.equals(pendingText)) {
            return pendingFuture;
        }
        cancelPending();
        if (sender == null) {
            return Suggestions.empty();
        }
        CompletableFuture<Suggestions> future = new CompletableFuture<Suggestions>();
        pendingText = text;
        pendingFuture = future;
        pendingAsks = 0;
        sendPending(System.currentTimeMillis());
        return future;
    }

    /**
     * Called while the chat screen is open. The server drops requests over its rate limit without a
     * word, which holding Backspace is enough to reach, so a request left unanswered is asked again.
     */
    public static void tick(long now) {
        if (pendingFuture != null && sender != null && pendingAsks < MAX_ASKS && now - pendingAskedAt >= ASK_AGAIN_MS) {
            sendPending(now);
        }
    }

    /** Under a new id each time; whichever request is answered first finishes the future. */
    private static void sendPending(long now) {
        int id = nextRequestId++ & 0x7FFFFFFF;
        pending.put(id, pendingFuture);
        pendingAskedAt = now;
        pendingAsks++;
        sender.accept(IonCommandsProtocol.encodeSuggest(id, pendingText));
    }

    private static void handleSuggestions(IonCommandsProtocol.Suggestions message) {
        if (message == null) {
            return;
        }
        CompletableFuture<Suggestions> future = pending.remove(message.id);
        if (future == null) {
            return;
        }
        StringRange range = StringRange.between(message.start, message.start + message.length);
        List<Suggestion> list = new ArrayList<Suggestion>(message.entries.size());
        for (IonCommandsProtocol.Suggestion entry : message.entries) {
            list.add(new Suggestion(range, entry.text, entry.tooltip == null ? null : new LiteralMessage(entry.tooltip)));
        }
        pending.values().removeAll(Collections.singleton(future));
        if (future == pendingFuture) {
            pendingFuture = null;
            pendingText = null;
        }
        future.complete(new Suggestions(range, list));
    }

    private static void cancelPending() {
        // Completing runs the chat screen's callbacks, which may ask again: clear first.
        List<CompletableFuture<Suggestions>> open = new ArrayList<CompletableFuture<Suggestions>>(pending.values());
        pending.clear();
        pendingText = null;
        pendingFuture = null;
        for (CompletableFuture<Suggestions> future : open) {
            future.complete(new Suggestions(StringRange.at(0), new ArrayList<Suggestion>()));
        }
    }
}
