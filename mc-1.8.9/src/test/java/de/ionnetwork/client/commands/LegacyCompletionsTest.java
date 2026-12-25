package de.ionnetwork.client.commands;

import de.ionnetwork.client.lib.brigadier.suggestion.Suggestion;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestions;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LegacyCompletionsTest {

    private final List<String> sent = new ArrayList<String>();
    private long now = 1000;
    private final LegacyCompletions completions = new LegacyCompletions(sent::add, () -> now);

    private static List<String> texts(CompletableFuture<Suggestions> future) {
        assertTrue("not answered yet", future.isDone());
        List<String> texts = new ArrayList<String>();
        for (Suggestion suggestion : future.join().getList()) {
            texts.add(suggestion.getText());
        }
        return texts;
    }

    @Test
    public void anAnswerGoesToTheTextThatWaits() {
        CompletableFuture<Suggestions> future = completions.ask("/server lo");
        assertEquals(Collections.singletonList("/server lo"), sent);
        assertFalse(future.isDone());

        assertNull(completions.answered(new String[]{"lobby", "\u00a7alobby2"}));
        assertEquals(Arrays.asList("lobby", "lobby2"), texts(future));
        assertEquals(8, future.join().getRange().getStart());
        assertEquals(10, future.join().getRange().getEnd());
    }

    @Test
    public void textTypedWhileWaitingIsAskedWhenTheAnswerComes() {
        CompletableFuture<Suggestions> first = completions.ask("/msg a");
        CompletableFuture<Suggestions> second = completions.ask("/msg ab");
        assertEquals(Collections.singletonList("/msg a"), sent);
        assertTrue("nobody waits for the first text any more", texts(first).isEmpty());

        completions.answered(new String[]{"abc", "axe"});
        assertEquals(Arrays.asList("/msg a", "/msg ab"), sent);
        assertFalse(second.isDone());

        completions.answered(new String[]{"abc"});
        assertEquals(Collections.singletonList("abc"), texts(second));
    }

    /** The proxy says nothing about the name of one of its own commands: "/party" must not hold up "/party ". */
    @Test
    public void anUnansweredRequestDoesNotHoldUpTheNext() {
        completions.ask("/party");
        CompletableFuture<Suggestions> arguments = completions.ask("/party ");
        assertEquals(Collections.singletonList("/party"), sent);

        now += LegacyCompletions.NO_ANSWER_MS - 1;
        completions.tick();
        assertEquals(Collections.singletonList("/party"), sent);

        now += 1;
        completions.tick();
        assertEquals(Arrays.asList("/party", "/party "), sent);

        completions.answered(new String[]{"invite", "accept"});
        assertEquals(Arrays.asList("accept", "invite"), texts(arguments));
        assertEquals(7, arguments.join().getRange().getStart());
    }

    @Test
    public void noAnswerMeansNothingToSuggest() {
        CompletableFuture<Suggestions> future = completions.ask("/msg Steve hello");
        now += LegacyCompletions.NO_ANSWER_MS;
        completions.tick();
        assertTrue(texts(future).isEmpty());
        assertEquals(1, sent.size());
    }

    @Test
    public void anAnswerThatComesAfterAllReplacesTheEmptyOne() {
        completions.ask("/server ");
        now += LegacyCompletions.NO_ANSWER_MS;
        completions.tick();

        assertEquals("/server ", completions.answered(new String[]{"lobby"}));
        assertEquals(Collections.singletonList("lobby"), texts(completions.ask("/server ")));
        assertEquals(1, sent.size());
    }

    /** A slow answer is taken for the next request's; that request's own answer then puts it right. */
    @Test
    public void aSlowAnswerIsPutRightByTheNext() {
        completions.ask("/msg a");
        completions.ask("/msg ab");
        now += LegacyCompletions.NO_ANSWER_MS;
        completions.tick();
        assertEquals(Arrays.asList("/msg a", "/msg ab"), sent);

        assertNull(completions.answered(new String[]{"abc", "axe"}));
        assertEquals(Arrays.asList("abc", "axe"), texts(completions.ask("/msg ab")));

        assertEquals("/msg ab", completions.answered(new String[]{"abc"}));
        assertEquals(Collections.singletonList("abc"), texts(completions.ask("/msg ab")));
    }

    @Test
    public void commandNamesAreAskedForOnce() {
        completions.ask("/");
        completions.answered(new String[]{"/party", "/gamemode", "Give", "/server"});

        assertEquals(Arrays.asList("gamemode", "Give"), texts(completions.ask("/g")));
        assertEquals(Collections.singletonList("party"), texts(completions.ask("/PART")));
        assertTrue(texts(completions.ask("/x")).isEmpty());
        assertEquals(Collections.singletonList("/"), sent);

        // Arguments are the server's to complete, and nothing is in their way.
        completions.ask("/party ");
        assertEquals(Arrays.asList("/", "/party "), sent);
    }

    @Test
    public void namesTypedBeforeTheListCameAreNarrowedFromIt() {
        completions.ask("/");
        CompletableFuture<Suggestions> future = completions.ask("/ga");
        completions.answered(new String[]{"/party", "/gamemode", "/give"});
        assertEquals(Collections.singletonList("gamemode"), texts(future));
        assertEquals(1, future.join().getRange().getStart());
        assertEquals(Collections.singletonList("/"), sent);
    }

    /** A server that completes names only from the first letter on (Spigot's tab-complete setting). */
    @Test
    public void anEmptyNameListIsNotKept() {
        completions.ask("/");
        completions.answered(new String[0]);
        completions.ask("/g");
        assertEquals(Arrays.asList("/", "/g"), sent);

        completions.answered(new String[]{"/gamemode", "/give"});
        assertEquals(Collections.singletonList("give"), texts(completions.ask("/gi")));
        assertEquals(2, sent.size());
    }
}
