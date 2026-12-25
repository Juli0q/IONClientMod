package de.ionnetwork.client.commands;

import de.ionnetwork.client.IonCommandsProtocol;
import de.ionnetwork.client.lib.brigadier.CommandDispatcher;
import de.ionnetwork.client.lib.brigadier.ParseResults;
import de.ionnetwork.client.lib.brigadier.StringReader;
import de.ionnetwork.client.lib.brigadier.arguments.IntegerArgumentType;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestion;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestions;
import de.ionnetwork.client.lib.brigadier.tree.CommandNode;
import org.junit.After;
import org.junit.Test;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class CommandTreeTest {

    private final List<byte[]> sent = new ArrayList<byte[]>();

    @After
    public void forget() {
        IonCommands.reset(null);
    }

    /** /tp &lt;target&gt; [&lt;count&gt;], /teleport -> /tp, /say &lt;message&gt;. */
    private static IonCommandsProtocol.Tree tree() {
        byte[] intRange = ByteBuffer.allocate(9).put((byte) 3).putInt(1).putInt(64).array();
        return new IonCommandsProtocol.Tree(Arrays.asList(
                node(IonCommandsProtocol.TYPE_ROOT, new int[]{1, 4, 5}, -1, null, null, new byte[0], 0),
                node(IonCommandsProtocol.TYPE_LITERAL, new int[]{2}, -1, "tp", null, new byte[0], 0),
                node(IonCommandsProtocol.TYPE_ARGUMENT | IonCommandsProtocol.FLAG_EXECUTABLE | IonCommandsProtocol.FLAG_ASK_SERVER,
                        new int[]{3}, -1, "target", "minecraft:entity", new byte[]{1}, IonCommandsProtocol.SHAPE_WORD),
                node(IonCommandsProtocol.TYPE_ARGUMENT | IonCommandsProtocol.FLAG_EXECUTABLE,
                        new int[0], -1, "count", "brigadier:integer", intRange, 0),
                node(IonCommandsProtocol.TYPE_LITERAL | IonCommandsProtocol.FLAG_REDIRECT, new int[0], 1, "teleport", null, new byte[0], 0),
                node(IonCommandsProtocol.TYPE_LITERAL, new int[]{6}, -1, "say", null, new byte[0], 0),
                node(IonCommandsProtocol.TYPE_ARGUMENT | IonCommandsProtocol.FLAG_EXECUTABLE,
                        new int[0], -1, "message", "minecraft:message", new byte[0], IonCommandsProtocol.SHAPE_GREEDY)), 0);
    }

    private static IonCommandsProtocol.Node node(int flags, int[] children, int redirect, String name, String parser, byte[] props, int shape) {
        return new IonCommandsProtocol.Node(flags, children, redirect, name, parser, props, shape);
    }

    private void receive(IonCommandsProtocol.Tree tree) {
        IonCommands.reset(sent::add);
        for (byte[] part : IonCommandsProtocol.encodeTreeParts(1, IonCommandsProtocol.encodeTree(tree))) {
            IonCommands.handle(part);
        }
    }

    private static ParseResults<Object> parse(CommandDispatcher<Object> dispatcher, String text) {
        StringReader reader = new StringReader(text);
        reader.skip();
        return dispatcher.parse(reader, new Object());
    }

    @Test
    public void buildsTheTree() {
        receive(tree());
        CommandDispatcher<Object> dispatcher = IonCommands.dispatcher();
        assertNotNull(dispatcher);
        CommandNode<Object> count = dispatcher.getRoot().getChild("tp").getChild("target").getChild("count");
        IntegerArgumentType type = (IntegerArgumentType) ((de.ionnetwork.client.lib.brigadier.tree.ArgumentCommandNode<Object, ?>) count).getType();
        assertEquals(1, type.getMinimum());
        assertEquals(64, type.getMaximum());
        assertSame(dispatcher.getRoot().getChild("tp"), dispatcher.getRoot().getChild("teleport").getRedirect());
    }

    @Test
    public void parsesSelectorsAsOneWordAndChecksIntegers() {
        receive(tree());
        CommandDispatcher<Object> dispatcher = IonCommands.dispatcher();
        ParseResults<Object> ok = parse(dispatcher, "/tp @e[type=cow, limit=1] 5");
        assertFalse(ok.getReader().canRead());
        assertEquals("@e[type=cow, limit=1]", ok.getContext().getArguments().get("target").getResult());

        ParseResults<Object> tooBig = parse(dispatcher, "/tp Steve 99");
        assertTrue(tooBig.getReader().canRead());
        assertNotNull(CommandHighlighter.parseError(tooBig));

        ParseResults<Object> redirected = parse(dispatcher, "/teleport Steve 3");
        assertFalse(redirected.getReader().canRead());

        ParseResults<Object> greedy = parse(dispatcher, "/say hello there, world");
        assertFalse(greedy.getReader().canRead());
    }

    @Test
    public void asksTheServerForArgumentSuggestions() {
        receive(tree());
        CommandDispatcher<Object> dispatcher = IonCommands.dispatcher();
        CompletableFuture<Suggestions> future = dispatcher.getCompletionSuggestions(parse(dispatcher, "/tp Al"), 6);
        assertFalse(future.isDone());
        assertEquals(1, sent.size());
        String request = IonCommandsProtocolHex.hex(sent.get(0));
        assertTrue(request, request.startsWith("00") && request.endsWith("062f747020416c"));
        int id = sent.get(0)[1];

        IonCommands.handle(IonCommandsProtocol.encodeSuggestions(new IonCommandsProtocol.Suggestions(id, 4, 2,
                Arrays.asList(new IonCommandsProtocol.Suggestion("Alice", null), new IonCommandsProtocol.Suggestion("Alex", "tip")))));
        assertTrue(future.isDone());
        List<Suggestion> list = future.join().getList();
        assertEquals(2, list.size());
        assertEquals("/tp Alice", list.get(0).apply("/tp Al"));
        assertEquals("tip", list.get(1).getTooltip().getString());
    }

    @Test
    public void suggestsLiteralsLocally() {
        receive(tree());
        CommandDispatcher<Object> dispatcher = IonCommands.dispatcher();
        Suggestions suggestions = dispatcher.getCompletionSuggestions(parse(dispatcher, "/t"), 2).join();
        assertEquals(2, suggestions.getList().size());
        assertEquals("teleport", suggestions.getList().get(0).getText());
        assertTrue(sent.isEmpty());
    }

    @Test
    public void newerRequestGivesUpOnTheOlder() {
        receive(tree());
        CompletableFuture<Suggestions> first = IonCommands.requestSuggestions("/tp A");
        CompletableFuture<Suggestions> again = IonCommands.requestSuggestions("/tp A");
        assertSame(first, again);
        IonCommands.requestSuggestions("/tp Al");
        assertTrue(first.isDone());
        assertTrue(first.join().isEmpty());
        assertEquals(2, sent.size());
    }

    /** The server drops requests over its rate limit without a word. */
    @Test
    public void anUnansweredRequestIsAskedAgain() {
        receive(tree());
        CompletableFuture<Suggestions> future = IonCommands.requestSuggestions("/tp A");
        long asked = System.currentTimeMillis();
        IonCommands.tick(asked + IonCommands.ASK_AGAIN_MS - 100);
        assertEquals(1, sent.size());
        IonCommands.tick(asked + IonCommands.ASK_AGAIN_MS + 100);
        assertEquals(2, sent.size());
        assertSame(future, IonCommands.requestSuggestions("/tp A"));

        // Either request's answer will do, and the other's is then ignored.
        int first = sent.get(0)[1];
        int second = sent.get(1)[1];
        assertTrue(first != second);
        IonCommands.handle(IonCommandsProtocol.encodeSuggestions(new IonCommandsProtocol.Suggestions(second, 4, 1,
                Arrays.asList(new IonCommandsProtocol.Suggestion("Alice", null)))));
        assertEquals(1, future.join().getList().size());
        IonCommands.handle(IonCommandsProtocol.encodeSuggestions(new IonCommandsProtocol.Suggestions(first, 4, 1,
                new ArrayList<IonCommandsProtocol.Suggestion>())));
        assertEquals(1, future.join().getList().size());

        IonCommands.tick(asked + 10 * IonCommands.ASK_AGAIN_MS);
        assertEquals(2, sent.size());
    }

    @Test
    public void aServerThatNeverAnswersIsNotAskedForever() {
        receive(tree());
        IonCommands.requestSuggestions("/tp A");
        long asked = System.currentTimeMillis();
        for (int i = 1; i <= 10; i++) {
            IonCommands.tick(asked + i * (IonCommands.ASK_AGAIN_MS + 100));
        }
        assertEquals(IonCommands.MAX_ASKS, sent.size());
    }

    @Test
    public void chatLengthIsVanillaUntilTheServerSaysOtherwise() {
        IonCommands.reset(sent::add);
        assertEquals(100, IonCommands.maxChatLength());
        IonCommands.handle(IonCommandsProtocol.encodeInfo(256));
        assertEquals(256, IonCommands.maxChatLength());
        IonCommands.reset(null);
        assertEquals(100, IonCommands.maxChatLength());
    }

    @Test
    public void highlightsLikeModernVersions() {
        receive(tree());
        ParseResults<Object> parse = parse(IonCommands.dispatcher(), "/tp Steve 5 x");
        String text = "/tp Steve 5 x";
        assertEquals("\u00a77/tp \u00a7bSteve\u00a77 \u00a7e5\u00a77 \u00a7cx", CommandHighlighter.format(parse, text, 0));
        // The piece after a cursor placed before "eve".
        assertEquals("\u00a7beve\u00a77 \u00a7e5\u00a77 \u00a7cx", CommandHighlighter.format(parse, text.substring(6), 6));
    }

    @Test
    public void shapes() {
        assertEquals("1 2 3", parseShape(IonCommandsProtocol.SHAPE_THREE_WORDS, "1 2 3 rest"));
        assertEquals("~ ~", parseShape(IonCommandsProtocol.SHAPE_TWO_WORDS, "~ ~"));
        assertEquals("{a:\"b c\"}", parseShape(IonCommandsProtocol.SHAPE_WORD, "{a:\"b c\"} next"));
        assertEquals("\"two words\"", parseShape(IonCommandsProtocol.SHAPE_PHRASE, "\"two words\" next"));
        assertEquals("all of it", parseShape(IonCommandsProtocol.SHAPE_GREEDY, "all of it"));
        assertEquals("[unclosed rest", parseShape(IonCommandsProtocol.SHAPE_WORD, "[unclosed rest"));
    }

    private static String parseShape(int shape, String input) {
        try {
            return new ServerArgumentType(shape).parse(new StringReader(input));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    /** The hex helper lives next to the protocol test. */
    static final class IonCommandsProtocolHex {
        static String hex(byte[] bytes) {
            StringBuilder out = new StringBuilder();
            for (byte b : bytes) {
                out.append(String.format("%02x", b & 0xFF));
            }
            return out.toString();
        }
    }
}
