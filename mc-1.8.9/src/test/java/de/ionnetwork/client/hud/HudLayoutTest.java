package de.ionnetwork.client.hud;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HudLayoutTest {

    @After
    public void reset() {
        HudLayout.resetPositions();
        for (HudWidget widget : HudWidget.values()) {
            HudLayout.setOn(widget, false);
        }
    }

    @Test
    public void unmovedWidgetsStackWithoutGaps() {
        HudLayout.Placer placer = new HudLayout.Placer(400, 300);
        assertArrayEquals(new int[] {2, 2}, placer.place(HudWidget.FPS, 40, 9));
        // Ping is off and never asked for: CPS takes its place.
        assertArrayEquals(new int[] {2, 13}, placer.place(HudWidget.CPS, 40, 9));
        assertArrayEquals(new int[] {400 - 60 - 2, 2}, placer.place(HudWidget.POTIONS, 60, 18));
        assertArrayEquals(new int[] {400 - 30 - 2, (300 - 80) / 2}, placer.place(HudWidget.ARMOR, 30, 80));
    }

    @Test
    public void aDroppedWidgetKeepsItsEdgeWhenTheScreenChanges() {
        HudLayout.drop(HudWidget.FPS, 350, 280, 40, 9, 400, 300);
        assertArrayEquals(new int[] {350, 280}, new HudLayout.Placer(400, 300).place(HudWidget.FPS, 40, 9));
        // Ten pixels from the right edge and eleven from the bottom, on any screen.
        assertArrayEquals(new int[] {800 - 40 - 10, 600 - 9 - 11}, new HudLayout.Placer(800, 600).place(HudWidget.FPS, 40, 9));
        HudLayout.drop(HudWidget.CPS, 180, 5, 40, 9, 400, 300);
        assertArrayEquals(new int[] {380, 5}, new HudLayout.Placer(800, 600).place(HudWidget.CPS, 40, 9));
    }

    @Test
    public void aGameOwnedPartStaysHomeUntilMoved() {
        assertFalse(HudLayout.placed(HudWidget.SIDEBAR));
        assertArrayEquals(new int[] {300, 100}, new HudLayout.Placer(400, 300).place(HudWidget.SIDEBAR, 90, 60, 300, 100));
        HudLayout.drop(HudWidget.SIDEBAR, 1, 120, 90, 60, 400, 300);
        assertTrue(HudLayout.placed(HudWidget.SIDEBAR));
        assertArrayEquals(new int[] {1, 120}, new HudLayout.Placer(400, 300).place(HudWidget.SIDEBAR, 90, 60, 300, 100));
    }

    @Test
    public void draggingSnapsToEdgesAndStaysOnScreen() {
        assertArrayEquals(new int[] {2, 2}, HudLayout.snap(-20, 5, 40, 9, 400, 300));
        assertArrayEquals(new int[] {400 - 40 - 2, 300 - 9 - 2}, HudLayout.snap(500, 500, 40, 9, 400, 300));
        assertArrayEquals(new int[] {180, 100}, HudLayout.snap(182, 100, 40, 9, 400, 300));
        assertArrayEquals(new int[] {120, 100}, HudLayout.snap(120, 100, 40, 9, 400, 300));
    }

    @Test
    public void sidebarMeasuresLikeVanilla() {
        // Title 40 wide, two lines: "Kills: 3" and "Deaths: 12" with ": " 6 wide.
        SidebarLayout layout = new SidebarLayout(40, new int[] {24, 36}, new int[] {6, 12}, 6);
        assertEquals(36 + 6 + 12 + 4, layout.width);
        assertEquals(2 * 9 + 10, layout.height);
        // Vanilla: the right edge one pixel from the screen's, the bottom at half height plus a third of the lines.
        assertEquals(400 - layout.width - 1, layout.homeX(400));
        assertEquals(150 + 6 - layout.height, layout.homeY(300));
        int x = layout.homeX(400);
        assertEquals(x + 2, layout.nameX(x, 24, false));
        assertEquals(399 - 6, layout.scoreX(x, 6, false));
        assertEquals(399 - 2 - 24, layout.nameX(x, 24, true));
        assertEquals(x + 1, layout.scoreX(x, 6, true));
        // Without numbers it is as narrow as its widest name.
        assertEquals(40 + 4, new SidebarLayout(40, new int[] {24, 36}, new int[] {0, 0}, 6).width);
    }

    @Test
    public void facingFollowsTheYaw() {
        assertEquals("South (+Z)", HudText.facing(0));
        assertEquals("West (-X)", HudText.facing(90));
        assertEquals("North (-Z)", HudText.facing(-180));
        assertEquals("East (+X)", HudText.facing(-90));
        assertEquals("South (+Z)", HudText.facing(350));
    }

    @Test
    public void clicksOlderThanASecondDropOut() {
        CpsCounter counter = new CpsCounter();
        counter.click(1000);
        counter.click(1500);
        counter.click(1900);
        assertEquals(3, counter.count(1950));
        assertEquals(2, counter.count(2100));
        assertEquals(0, counter.count(3000));
    }
}
