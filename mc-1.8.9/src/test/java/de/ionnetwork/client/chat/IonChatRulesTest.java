package de.ionnetwork.client.chat;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class IonChatRulesTest {

    @Test
    public void timestampIsBracketedHoursAndMinutes() {
        assertTrue(IonChatRules.timestamp(0L).matches("\\[\\d{2}:\\d{2}\\] "));
    }

    @Test
    public void undecorateTakesOffWhatTheModAdded() {
        assertEquals("<Alex> hi", IonChatRules.undecorate("[14:05] <Alex> hi [x3]"));
        assertEquals("<Alex> hi", IonChatRules.undecorate("<Alex> hi"));
        // Brackets that are not a timestamp or a count belong to the message.
        assertEquals("[Team] go [x]", IonChatRules.undecorate("[Team] go [x]"));
    }

    @Test
    public void repeatsCountOnlyMessagesInARow() {
        IonChatRules.Repeats repeats = new IonChatRules.Repeats();
        assertEquals(1, repeats.next("a"));
        assertEquals(2, repeats.next("a"));
        assertEquals(3, repeats.next("a"));
        assertEquals(1, repeats.next("b"));
        assertEquals(1, repeats.next("a"));
    }

    @Test
    public void mentionsNeedTheWholeName() {
        List<int[]> found = IonChatRules.mentions("hey alex, Alex_2 and ALEX!", "Alex");
        assertEquals(2, found.size());
        assertEquals(4, found.get(0)[0]);
        assertEquals(8, found.get(0)[1]);
        assertEquals(21, found.get(1)[0]);
        assertTrue(IonChatRules.mentions("xAlex Alex9 _Alex", "Alex").isEmpty());
    }

    @Test
    public void legacyMarkColoursTheNameAndRestoresWhatWasSet() {
        assertEquals("\u00a7a<Bob> hi \u00a7eAlex\u00a7r\u00a7a!", IonChatRules.markLegacy("\u00a7a<Bob> hi Alex!", "Alex", ""));
        // A colour code right before the name is not part of a longer name.
        assertEquals("\u00a7c\u00a7eAlex\u00a7r\u00a7c won", IonChatRules.markLegacy("\u00a7cAlex won", "Alex", ""));
        // The component's own style comes back first, then the codes of the text itself.
        assertEquals("\u00a7lhi \u00a7eAlex\u00a7r\u00a77\u00a7l.", IonChatRules.markLegacy("\u00a7lhi Alex.", "Alex", "\u00a77"));
        // An RGB colour comes back whole, not as its last digit's colour.
        String orange = "\u00a7x\u00a7f\u00a7f\u00a7a\u00a7a\u00a70\u00a70";
        assertEquals(orange + "\u00a7lhi \u00a7eAlex\u00a7r" + orange + "\u00a7l!",
                IonChatRules.markLegacy(orange + "\u00a7lhi Alex!", "Alex", ""));
        String untouched = "\u00a7anobody here";
        assertSame(untouched, IonChatRules.markLegacy(untouched, "Alex", ""));
    }

    @Test
    public void ownEchoIsUsedUpOnce() {
        IonChatRules.Echo echo = new IonChatRules.Echo();
        echo.sent("hi Alex", 1000);
        assertTrue(echo.own("<Alex> hi Alex", 2000));
        assertFalse(echo.own("<Alex> hi Alex", 2100));
        echo.sent("/msg Bob Alex", 3000);
        assertFalse(echo.own("/msg Bob Alex", 3100));
        echo.sent("late", 4000);
        assertFalse(echo.own("<Alex> late", 10000));
    }

    @Test
    public void pingIsColouredByVanillasSteps() {
        assertEquals("?", IonChatRules.pingText(-1));
        assertEquals("42", IonChatRules.pingText(42));
        assertEquals(0xFF55FF55, IonChatRules.pingColor(149));
        assertEquals(0xFFFFFF55, IonChatRules.pingColor(150));
        assertEquals(0xFFFFAA00, IonChatRules.pingColor(300));
        assertEquals(0xFFFF5555, IonChatRules.pingColor(600));
    }
}
