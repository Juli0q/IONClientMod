package de.ionnetwork.client.commands;

import de.ionnetwork.client.lib.brigadier.context.StringRange;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestion;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestions;
import de.ionnetwork.client.lib.brigadier.suggestion.SuggestionsBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

/**
 * 1.8's tab completion as a source of suggestions: the proxy's commands, commands the server's tree
 * does not have, and every command on a server that sent no tree.
 *
 * <p>The packet has no id, so an answer is taken to be for the one request that waits for it, and
 * only one waits at a time: text typed meanwhile is asked for when the answer comes. Not every
 * request is answered, though. The proxy says nothing about the name of one of its own commands, nor
 * when it has nothing to suggest, and neither does a 1.13+ server with nothing to suggest. So a
 * request is given up on after {@link #NO_ANSWER_MS} and no longer holds up the next. Should its
 * answer come after all, it replaces what was assumed in its place.
 *
 * <p>Command names are asked for once. The first answer that lists any is kept and narrowed down
 * here as more of the name is typed, the way every server does it: by prefix, ignoring case.
 *
 * <p>No Minecraft imports: the chat screen sends the packets and hands over the answers.
 */
final class LegacyCompletions {

    /** Answers take a round trip, and one server tick on top where the server computes them there. */
    static final long NO_ANSWER_MS = 400;
    private static final Pattern FORMATTING = Pattern.compile("(?i)\u00a7[0-9A-FK-OR]");
    private static final Suggestions NONE = new Suggestions(StringRange.at(0), Collections.<Suggestion>emptyList());

    private final Consumer<String> sender;
    private final LongSupplier clock;

    /** The text last asked about, and its suggestions. */
    private String text;
    private CompletableFuture<Suggestions> future;

    /** The request whose answer is awaited, or null. */
    private String waiting;
    private long waitingSince;
    private String lastSent;

    /** The names the server listed for {@link #namesFor}, a command name or the start of one. */
    private List<String> names;
    private String namesFor;

    LegacyCompletions(Consumer<String> sender, LongSupplier clock) {
        this.sender = sender;
        this.clock = clock;
    }

    /** Suggestions for {@code typed}, the input up to the cursor. */
    CompletableFuture<Suggestions> ask(String typed) {
        if (future != null && typed.equals(text)) {
            return future;
        }
        CompletableFuture<Suggestions> before = future;
        CompletableFuture<Suggestions> asked = new CompletableFuture<Suggestions>();
        text = typed;
        future = asked;
        if (!completeFromNames() && waiting == null) {
            send();
        }
        // Last, as it runs the chat screen's callbacks: nobody waits for the text before any more.
        if (before != null) {
            before.complete(NONE);
        }
        return asked;
    }

    /** Called every frame: gives up on a request the server did not answer. */
    void tick() {
        if (waiting == null || clock.getAsLong() - waitingSince < NO_ANSWER_MS) {
            return;
        }
        String unanswered = waiting;
        waiting = null;
        if (future == null || future.isDone()) {
            return;
        }
        if (unanswered.equals(text)) {
            future.complete(NONE);
        } else {
            send();
        }
    }

    /**
     * The server answered. The matches replace the word before the cursor. Returns the text whose
     * suggestions, already finished, this answer replaced, for the chat screen to show them again;
     * null otherwise.
     */
    String answered(String[] matches) {
        // With nothing waiting, this answers a request given up on: the last one, as answers come in order.
        String request = waiting != null ? waiting : lastSent;
        waiting = null;
        if (request == null || future == null) {
            return null;
        }
        boolean name = isName(request);
        List<String> words = new ArrayList<String>(matches.length);
        for (String match : matches) {
            String word = FORMATTING.matcher(match).replaceAll("");
            // Command names come back with or without their '/', depending on the server.
            if (name && word.startsWith("/")) {
                word = word.substring(1);
            }
            if (!word.isEmpty()) {
                words.add(word);
            }
        }
        if (name && !words.isEmpty()) {
            names = words;
            namesFor = request;
        }
        if (!request.equals(text)) {
            if (!future.isDone() && !completeFromNames()) {
                send();
            }
            return null;
        }
        Suggestions suggestions = build(request, name ? 1 : lastWordStart(request), words);
        if (!future.isDone()) {
            future.complete(suggestions);
            return null;
        }
        future = CompletableFuture.completedFuture(suggestions);
        return request;
    }

    private void send() {
        waiting = text;
        waitingSince = clock.getAsLong();
        lastSent = text;
        sender.accept(text);
    }

    /** Answers the current text from the kept names, if it is a name they cover. */
    private boolean completeFromNames() {
        if (names == null || !isName(text) || !text.regionMatches(true, 0, namesFor, 0, namesFor.length())) {
            return false;
        }
        String start = text.substring(1);
        List<String> matching = new ArrayList<String>();
        for (String name : names) {
            if (name.regionMatches(true, 0, start, 0, start.length())) {
                matching.add(name);
            }
        }
        future.complete(build(text, 1, matching));
        return true;
    }

    private static Suggestions build(String input, int start, List<String> words) {
        SuggestionsBuilder builder = new SuggestionsBuilder(input, start);
        for (String word : words) {
            builder.suggest(word);
        }
        return builder.build();
    }

    /** A command name, still without arguments. */
    private static boolean isName(String typed) {
        return typed.startsWith("/") && typed.indexOf(' ') < 0;
    }

    static int lastWordStart(String text) {
        return text.lastIndexOf(' ') + 1;
    }
}
