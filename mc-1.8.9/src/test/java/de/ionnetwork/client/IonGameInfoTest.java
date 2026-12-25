package de.ionnetwork.client;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class IonGameInfoTest {

    private static final long NOW = 1_000_000;

    @After
    public void forget() {
        IonGameInfo.clear();
    }

    private static void timer(String id, String label, int millisLeft, int interval, boolean paused) {
        IonGameInfo.handle(IonGameProtocol.timer(id, label, millisLeft, interval, paused), NOW);
    }

    private static List<String> at(long now) {
        List<String> shown = new ArrayList<>();
        for (IonGameInfo.Event event : IonGameInfo.events(now)) {
            shown.add(event.label + " " + event.millisLeft);
        }
        return shown;
    }

    @Test
    public void aTimerCountsDownByItself() {
        timer("g", "Gold", 5000, 0, false);
        assertEquals(Collections.singletonList("Gold 5000"), at(NOW));
        assertEquals(Collections.singletonList("Gold 1500"), at(NOW + 3500));
    }

    @Test
    public void aTimerWithoutAnIntervalIsGoneWhenItIsDue() {
        timer("g", "Border", 5000, 0, false);
        assertEquals(Collections.emptyList(), at(NOW + 5000));
    }

    @Test
    public void aRepeatingTimerStartsOver() {
        timer("g", "Gold", 5000, 60000, false);
        assertEquals(Collections.singletonList("Gold 60000"), at(NOW + 5000));
        assertEquals(Collections.singletonList("Gold 59000"), at(NOW + 5000 + 60000 + 1000));
    }

    @Test
    public void aPausedTimerStandsStill() {
        timer("g", "Gold", 5000, 60000, true);
        assertEquals(Collections.singletonList("Gold 5000"), at(NOW + 30000));
    }

    @Test
    public void theNextEventComesFirst() {
        timer("d", "Diamond", 9000, 90000, false);
        timer("g", "Gold", 5000, 60000, false);
        assertEquals(Arrays.asList("Gold 5000", "Diamond 9000"), at(NOW));
        // Gold went off and starts over behind the diamonds.
        assertEquals(Arrays.asList("Diamond 3000", "Gold 59000"), at(NOW + 6000));
    }

    @Test
    public void theSameIdReplacesAndARemovalTakesAway() {
        timer("g", "Gold", 5000, 60000, false);
        timer("g", "Gold", 8000, 60000, false);
        assertEquals(Collections.singletonList("Gold 8000"), at(NOW));
        IonGameInfo.handle(IonGameProtocol.remove("g"), NOW);
        assertEquals(Collections.emptyList(), at(NOW));
    }

    @Test
    public void aNewServerStartsWithNothing() {
        timer("g", "Gold", 5000, 60000, false);
        IonGameInfo.handle(IonGameProtocol.resources(Collections.singletonList("minecraft:brick")), NOW);
        assertEquals(Collections.singletonList("minecraft:brick"), IonGameInfo.resources());
        IonGameInfo.clear();
        assertEquals(Collections.emptyList(), at(NOW));
        assertEquals(Collections.emptyList(), IonGameInfo.resources());
    }

    @Test
    public void kitItemsStayUntilTheServerTakesThemAway() {
        assertNull(IonGameInfo.kit());
        IonGameInfo.handle(IonGameProtocol.kit(3, 8, false), NOW);
        assertEquals("3/8", IonGameInfo.kit().items + "/" + IonGameInfo.kit().most);
        assertFalse(IonGameInfo.kit().full());
        IonGameInfo.handle(IonGameProtocol.kit(8, 8, false), NOW);
        assertTrue(IonGameInfo.kit().full());
        IonGameInfo.handle(IonGameProtocol.kit(0, 0, false), NOW);
        assertNull(IonGameInfo.kit());
    }

    @Test
    public void aPlayerIsFlawlessUntilTheFirstDeathOfARound() {
        assertFalse(IonGameInfo.flawless());
        IonGameInfo.handle(IonGameProtocol.stats(4, 0, 9, 3, 100, 4), NOW);
        assertTrue(IonGameInfo.flawless());
        IonGameInfo.handle(IonGameProtocol.stats(4, 1, 9, 3, 100, 0), NOW);
        assertFalse(IonGameInfo.flawless());
        IonGameInfo.handle(IonGameProtocol.stats(0, 0, 0, 0, 0, 0), NOW);
        IonGameInfo.handle(IonGameProtocol.noStats(), NOW);
        assertNull(IonGameInfo.stats());
        assertFalse(IonGameInfo.flawless());
    }

    @Test
    public void aHitAndDamageAreRememberedWithTheirTime() {
        IonGameInfo.handle(IonGameProtocol.hit(125, true), NOW);
        IonGameInfo.handle(IonGameProtocol.damage(90), NOW + 5);
        assertEquals(12.5, IonGameInfo.hit().distance, 0);
        assertTrue(IonGameInfo.hit().kitItem);
        assertEquals(NOW, IonGameInfo.hit().at);
        assertEquals(90, IonGameInfo.damage().yaw);
        assertEquals(NOW + 5, IonGameInfo.damage().at);
    }

    @Test
    public void aNewServerForgetsThePlayersOwnPartToo() {
        IonGameInfo.handle(IonGameProtocol.kit(3, 8, false), NOW);
        IonGameInfo.handle(IonGameProtocol.stats(4, 0, 9, 3, 100, 4), NOW);
        IonGameInfo.handle(IonGameProtocol.hit(125, true), NOW);
        IonGameInfo.handle(IonGameProtocol.damage(90), NOW);
        IonGameInfo.clear();
        assertNull(IonGameInfo.kit());
        assertNull(IonGameInfo.stats());
        assertNull(IonGameInfo.hit());
        assertNull(IonGameInfo.damage());
    }

    @Test
    public void aBrokenMessageChangesNothing() {
        timer("g", "Gold", 5000, 0, false);
        IonGameInfo.handle(new byte[] {0, 1}, NOW);
        assertEquals(Collections.singletonList("Gold 5000"), at(NOW));
    }
}
