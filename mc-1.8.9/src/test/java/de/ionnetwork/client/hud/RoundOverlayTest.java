package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonGameInfo;
import de.ionnetwork.client.IonGameProtocol;
import de.ionnetwork.client.game.IonGameModes;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** On a screen of 400 x 300: the crosshair is at 200, 150. */
public class RoundOverlayTest {

    private static final long NOW = 1_000_000;

    /** Remembers what was drawn; a letter is six wide, as most of the game's are. */
    private static final class Drawn implements RoundOverlay.Painter {
        final List<int[]> fills = new ArrayList<>();
        final List<String> texts = new ArrayList<>();

        @Override
        public void fill(int left, int top, int right, int bottom, int color) {
            assertTrue("an empty box", right > left && bottom > top);
            fills.add(new int[] {left, top, right, bottom, color});
        }

        @Override
        public void text(String text, int x, int y, int color, boolean shadow) {
            texts.add(text);
        }

        @Override
        public int textWidth(String text) {
            return text.length() * 6;
        }

        /** The middle of everything filled, from the crosshair. */
        double[] middle() {
            double x = 0;
            double y = 0;
            double area = 0;
            for (int[] fill : fills) {
                double size = (fill[2] - fill[0]) * (fill[3] - fill[1]);
                x += (fill[0] + fill[2]) / 2.0 * size;
                y += (fill[1] + fill[3]) / 2.0 * size;
                area += size;
            }
            return new double[] {x / area - 200, y / area - 150};
        }
    }

    private static Drawn crosshair(float playerYaw, long now) {
        Drawn drawn = new Drawn();
        RoundOverlay.drawCrosshair(drawn, 400, 300, playerYaw, now);
        return drawn;
    }

    private static Drawn bar(long now) {
        Drawn drawn = new Drawn();
        RoundOverlay.drawExperience(drawn, 400, 300, now);
        return drawn;
    }

    @After
    public void reset() {
        IonGameInfo.clear();
        IonGameModes.setHitMarker(true);
        IonGameModes.setDamageDirection(true);
        IonGameModes.setKitBar(true);
        IonGameModes.setFlawlessHearts(true);
    }

    @Test
    public void nothingIsDrawnOutsideARound() {
        assertTrue(crosshair(0, NOW).fills.isEmpty());
        assertTrue(bar(NOW).fills.isEmpty());
        assertNull(RoundOverlay.level());
        assertFalse(RoundOverlay.flawlessHearts());
    }

    @Test
    public void aHitIsMarkedForASecondWithItsDistance() {
        IonGameInfo.handle(IonGameProtocol.hit(125, false), NOW);
        Drawn drawn = crosshair(0, NOW + 100);
        assertEquals("12.5m", drawn.texts.get(0));
        // Evenly around the crosshair.
        assertEquals(0, drawn.middle()[0], 0.01);
        assertEquals(0, drawn.middle()[1], 0.01);
        assertTrue(crosshair(0, NOW + 1000).fills.isEmpty());
        assertTrue(crosshair(0, NOW + 1000).texts.isEmpty());
    }

    @Test
    public void aKitItemsHitLooksDifferent() {
        IonGameInfo.handle(IonGameProtocol.hit(125, false), NOW);
        int plain = crosshair(0, NOW).fills.get(0)[4];
        IonGameInfo.handle(IonGameProtocol.hit(125, true), NOW);
        assertFalse(plain == crosshair(0, NOW).fills.get(0)[4]);
    }

    /** The font takes an alpha under 4 for "none given" and draws it solid. */
    @Test
    public void theDistanceNeverFlashesUpAsItFades() {
        IonGameInfo.handle(IonGameProtocol.hit(125, false), NOW);
        assertTrue(crosshair(0, NOW + 995).texts.isEmpty());
    }

    /** Yaw 0 is south, 90 west, 180 north, 270 east. */
    @Test
    public void damageIsShownWhereItCameFrom() {
        IonGameInfo.handle(IonGameProtocol.damage(90), NOW);
        assertDirection(crosshair(90, NOW), 0, -1);
        // Looking south, west is to the right.
        assertDirection(crosshair(0, NOW), 1, 0);
        assertDirection(crosshair(180, NOW), -1, 0);
        assertDirection(crosshair(-90, NOW), 0, 1);
        // The game lets yaw run on past a full turn.
        assertDirection(crosshair(90 + 720, NOW), 0, -1);
        assertTrue(crosshair(0, NOW + 800).fills.isEmpty());
    }

    private static void assertDirection(Drawn drawn, int x, int y) {
        double[] middle = drawn.middle();
        double length = Math.hypot(middle[0], middle[1]);
        assertTrue("away from the crosshair", length > 40);
        assertEquals(x, middle[0] / length, 0.05);
        assertEquals(y, middle[1] / length, 0.05);
    }

    @Test
    public void theBarOnlyShinesWhenFullAndPulsesWhenNoMoreCome() {
        IonGameInfo.handle(IonGameProtocol.kit(3, 8, false), NOW);
        assertTrue(bar(NOW).fills.isEmpty());
        assertEquals("3/8", RoundOverlay.level());

        IonGameInfo.handle(IonGameProtocol.kit(8, 8, false), NOW);
        IonGameInfo.handle(IonGameProtocol.kit(8, 8, true), NOW);
        assertInsideTheBar(true);
        IonGameInfo.handle(IonGameProtocol.kit(3, 8, true), NOW);
        assertInsideTheBar(false);
    }

    private static void assertInsideTheBar(boolean moves) {
        boolean seen = false;
        for (long now = NOW; now < NOW + 4000; now += 50) {
            for (int[] fill : bar(now).fills) {
                seen = true;
                assertTrue(fill[0] >= 200 - 91 && fill[2] <= 200 + 91);
                assertEquals(300 - 29, fill[1]);
                assertEquals(300 - 24, fill[3]);
                assertEquals(moves, fill[2] - fill[0] == 1);
            }
        }
        assertTrue(seen);
    }

    @Test
    public void theLevelIsDrawnWhereTheGameDrawsItsOwn() {
        IonGameInfo.handle(IonGameProtocol.kit(3, 8, false), NOW);
        Drawn drawn = new Drawn();
        RoundOverlay.drawLevel(drawn, 400, 300);
        // Four times for the outline, once on top.
        assertEquals(5, drawn.texts.size());
        assertEquals("3/8", drawn.texts.get(4));
    }

    @Test
    public void everyPartHasItsOwnSwitch() {
        IonGameInfo.handle(IonGameProtocol.hit(125, false), NOW);
        IonGameModes.setHitMarker(false);
        assertTrue(crosshair(0, NOW).fills.isEmpty());

        IonGameInfo.handle(IonGameProtocol.damage(90), NOW);
        assertFalse(crosshair(0, NOW).fills.isEmpty());
        IonGameModes.setDamageDirection(false);
        assertTrue(crosshair(0, NOW).fills.isEmpty());

        IonGameInfo.handle(IonGameProtocol.kit(8, 8, false), NOW);
        IonGameModes.setKitBar(false);
        assertNull(RoundOverlay.level());
        assertTrue(bar(NOW + 1000).fills.isEmpty());

        IonGameInfo.handle(IonGameProtocol.stats(0, 0, 0, 0, 0, 0), NOW);
        assertTrue(RoundOverlay.flawlessHearts());
        IonGameModes.setFlawlessHearts(false);
        assertFalse(RoundOverlay.flawlessHearts());
    }
}
