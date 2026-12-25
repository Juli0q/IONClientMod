package de.ionnetwork.client.hud;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ionnetwork.client.IonSettingsMenu;
import org.junit.After;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HudLayoutTest {

    @After
    public void reset() {
        HudLayout.resetPositions();
        HudLayout.resetOptions();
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
    public void oneWidgetGoesHomeWithoutTheOthers() {
        HudLayout.drop(HudWidget.SIDEBAR, 1, 120, 90, 60, 400, 300);
        HudLayout.drop(HudWidget.FPS, 100, 100, 40, 9, 400, 300);
        HudLayout.resetPosition(HudWidget.SIDEBAR);
        assertFalse(HudLayout.placed(HudWidget.SIDEBAR));
        assertTrue(HudLayout.placed(HudWidget.FPS));
        JsonObject saved = new JsonObject();
        HudLayout.write(saved);
        assertFalse(saved.getAsJsonObject("hud").getAsJsonObject("sidebar").has("x"));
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

    // ---- options ----------------------------------------------------------------------------

    private static void set(HudWidget widget, HudOption option, String value) {
        assertTrue(widget.options.contains(option));
        assertTrue(option.values.contains(value));
        HudLayout.setOption(widget, option, option.values.indexOf(value));
    }

    private static String text(HudText.Line line) {
        return line.prefix + line.value + line.suffix;
    }

    @Test
    public void optionsSurviveTheSettingsFile() {
        HudLayout.setOn(HudWidget.ARMOR, true);
        set(HudWidget.ARMOR, HudOption.DURABILITY, "off");
        set(HudWidget.ARMOR, HudOption.DIRECTION, "row");
        JsonObject saved = new JsonObject();
        HudLayout.write(saved);
        HudLayout.resetOptions();
        assertEquals("number", HudLayout.option(HudWidget.ARMOR, HudOption.DURABILITY));

        HudLayout.read(saved);

        assertEquals("off", HudLayout.option(HudWidget.ARMOR, HudOption.DURABILITY));
        assertEquals("row", HudLayout.option(HudWidget.ARMOR, HudOption.DIRECTION));
        assertEquals("bow", HudLayout.option(HudWidget.ARMOR, HudOption.ARROWS));
    }

    private static void assertBox(int x, int y, int width, int height, HudDrag.Box box) {
        assertArrayEquals(new int[] {x, y, width, height}, new int[] {box.x, box.y, box.width, box.height});
    }

    @Test
    public void everyWidgetCanBeResized() {
        for (HudWidget widget : HudWidget.values()) {
            assertEquals(1.0F, HudLayout.scale(widget), 0.0F);
            set(widget, HudOption.SIZE, "50");
            assertEquals(0.5F, HudLayout.scale(widget), 0.0F);
        }
        JsonObject saved = new JsonObject();
        HudLayout.write(saved);
        HudLayout.resetOptions();
        HudLayout.read(saved);
        assertEquals(0.5F, HudLayout.scale(HudWidget.FPS), 0.0F);
    }

    @Test
    public void aResizedWidgetTakesUpItsRealRoom() {
        set(HudWidget.FPS, HudOption.SIZE, "200");
        HudLayout.Placer placer = new HudLayout.Placer(400, 300);
        assertBox(2, 2, 80, 18, placer.box(HudWidget.FPS, 40, 9));
        // The next one in the stack makes way.
        assertBox(2, 22, 40, 9, placer.box(HudWidget.PING, 40, 9));

        // Dropped in the bottom right corner, it grows and shrinks from there.
        HudLayout.drop(HudWidget.FPS, 310, 272, 80, 18, 400, 300);
        set(HudWidget.FPS, HudOption.SIZE, "50");
        assertBox(400 - 10 - 20, 300 - 10 - 5, 20, 5, new HudLayout.Placer(400, 300).box(HudWidget.FPS, 40, 9));
    }

    @Test
    public void aResizedSidebarStaysAtTheRightEdge() {
        SidebarLayout layout = new SidebarLayout(40, new int[] {24, 36}, new int[] {6, 12}, 6);
        set(HudWidget.SIDEBAR, HudOption.SIZE, "200");
        assertBox(400 - 2 * layout.width - 1, 150 + 2 * 6 - 2 * layout.height, 2 * layout.width, 2 * layout.height,
                new HudLayout.Placer(400, 300).box(HudWidget.SIDEBAR, layout.width, layout.height,
                        layout.homeX(400), layout.homeY(300)));
        assertFalse(HudLayout.placed(HudWidget.SIDEBAR));
    }

    @Test
    public void aFileFromBeforeOptionsKeepsItsWidgets() {
        HudLayout.read(new JsonParser().parse("{\"hud\": {\"fps\": {\"on\": true}, \"cps\": {\"on\": true, \"style\": \"nonsense\"}}}")
                .getAsJsonObject());
        assertTrue(HudLayout.on(HudWidget.FPS));
        assertEquals("label", HudLayout.option(HudWidget.FPS, HudOption.STYLE));
        assertEquals("label", HudLayout.option(HudWidget.CPS, HudOption.STYLE));
    }

    @Test
    public void optionKeysDoNotClash() {
        for (HudWidget widget : HudWidget.values()) {
            Set<String> keys = new HashSet<>(Arrays.asList("on", "anchorX", "anchorY", "x", "y"));
            for (HudOption option : widget.options) {
                assertTrue(widget + " " + option, keys.add(option.id));
            }
        }
    }

    @Test
    public void textWidgetsHaveAShortStyle() {
        assertEquals("FPS: 144", text(HudText.fps(144)));
        assertEquals("Ping: 23 ms", text(HudText.ping(23)));
        assertEquals("Ping: ?", text(HudText.ping(-1)));
        assertEquals("CPS: 7 | 2", text(HudText.cps(7, 2)));
        assertEquals(2, HudText.coords(1, 64, -3, 180).size());
        for (HudWidget widget : new HudWidget[] {HudWidget.FPS, HudWidget.PING, HudWidget.CPS, HudWidget.COORDS}) {
            set(widget, HudOption.STYLE, "short");
        }
        set(HudWidget.CPS, HudOption.CPS_BUTTONS, "left");
        assertEquals("144 FPS", text(HudText.fps(144)));
        assertEquals("23 ms", text(HudText.ping(23)));
        assertEquals("7 CPS", text(HudText.cps(7, 2)));
        assertEquals(1, HudText.coords(1, 64, -3, 180).size());
        assertEquals("1 64 -3 N", text(HudText.coords(1, 64, -3, 180).get(0)));
    }

    @Test
    public void armorWithoutDurabilityIsOnlyItsItems() {
        assertEquals("165", ArmorLayout.note(165, 165, 1));
        assertEquals("", ArmorLayout.note(0, 0, 1));
        assertEquals("16", ArmorLayout.note(0, 0, 16));
        set(HudWidget.ARMOR, HudOption.DURABILITY, "percent");
        assertEquals("50%", ArmorLayout.note(80, 160, 1));
        assertEquals("1%", ArmorLayout.note(1, 500, 1));

        set(HudWidget.ARMOR, HudOption.DURABILITY, "off");
        assertEquals("", ArmorLayout.note(80, 160, 1));
        assertTrue(ArmorLayout.slotStyle());
        assertFalse(ArmorLayout.bar());
        ArmorLayout column = new ArmorLayout(HudWidget.ARMOR, new int[4]);
        assertEquals(16, column.width);
        assertEquals(64, column.height);
        set(HudWidget.ARMOR, HudOption.DIRECTION, "row");
        ArmorLayout row = new ArmorLayout(HudWidget.ARMOR, new int[4]);
        assertEquals(4 * 16 + 3 * 2, row.width);
        assertEquals(16, row.height);
        assertEquals(18, row.itemX(1));
    }

    @Test
    public void armorNotesStandUnderTheItemsInARow() {
        set(HudWidget.ARMOR, HudOption.DIRECTION, "row");
        ArmorLayout row = new ArmorLayout(HudWidget.ARMOR, new int[] {24, 0});
        assertEquals(25, row.height);
        assertEquals(24 + 2 + 24, row.width);
        assertEquals(4, row.itemX(0));
        assertEquals(0, row.noteX(0, 24));
        assertEquals(17, row.noteY(0));
    }

    @Test
    public void arrowsShowWhenAsked() {
        assertTrue(ArmorLayout.showsArrows(true, 0));
        assertFalse(ArmorLayout.showsArrows(false, 5));
        set(HudWidget.ARMOR, HudOption.ARROWS, "always");
        assertTrue(ArmorLayout.showsArrows(false, 5));
        assertFalse(ArmorLayout.showsArrows(false, 0));
        set(HudWidget.ARMOR, HudOption.ARROWS, "off");
        assertFalse(ArmorLayout.showsArrows(true, 5));
    }

    @Test
    public void keystrokesShrinkWithoutTheirExtras() {
        assertEquals(70, Keystrokes.height(Keystrokes.boxes()));
        set(HudWidget.KEYSTROKES, HudOption.JUMP, "off");
        assertEquals(58, Keystrokes.height(Keystrokes.boxes()));
        set(HudWidget.KEYSTROKES, HudOption.MOUSE, "off");
        assertEquals(38, Keystrokes.height(Keystrokes.boxes()));
        assertEquals("LMB", Keystrokes.label(Keystrokes.Key.ATTACK, null, 9, 0));
        set(HudWidget.KEYSTROKES, HudOption.MOUSE, "clicks");
        assertEquals("9", Keystrokes.label(Keystrokes.Key.ATTACK, null, 9, 0));
        assertEquals("RMB", Keystrokes.label(Keystrokes.Key.USE, null, 9, 0));
    }

    // ---- the editor -------------------------------------------------------------------------

    @Test
    public void theListHasWhatIsNotOnScreenYet() {
        assertTrue(HudPicker.search("", true).contains(HudWidget.SPRINT));
        assertFalse(HudPicker.search("", false).contains(HudWidget.SPRINT));
        assertFalse(HudPicker.search("", true).contains(HudWidget.SIDEBAR));
        HudLayout.setOn(HudWidget.FPS, true);
        assertFalse(HudPicker.search("", true).contains(HudWidget.FPS));
        assertEquals(Collections.singletonList(HudWidget.ARMOR), HudPicker.search(" Armour ", true));
        assertEquals(Collections.singletonList(HudWidget.CPS), HudPicker.search("clicks second", true));
        assertTrue(HudPicker.search("xyzzy", true).isEmpty());
    }

    @Test
    public void theListScrollsToItsLastRow() {
        HudPicker picker = new HudPicker("", true, 427, 240);
        int max = picker.layout.maxScroll;
        assertTrue(max > 0);
        int last = picker.widgets.size() - 1;
        assertTrue(picker.rowY(last, max) + HudPicker.ROW_HEIGHT <= picker.layout.bandBottom);
        assertEquals(picker.widgets.get(last), picker.at(200, picker.rowY(last, max) + 5, max));
        assertNull(picker.at(200, picker.layout.bandTop - 1, 0));
        assertNull(picker.at(200, picker.layout.bandTop, 0));
    }

    @Test
    public void aPressWithoutMovingIsAClick() {
        List<HudDrag.Box> boxes = Collections.singletonList(new HudDrag.Box(HudWidget.FPS, 100, 100, 40, 9));
        HudDrag drag = new HudDrag();
        assertTrue(drag.press(boxes, 110, 105));
        drag.move(boxes, 111, 104, 400, 300, false);
        assertFalse(drag.dragging());
        assertEquals(HudWidget.FPS, drag.release());
        assertFalse(HudLayout.placed(HudWidget.FPS));

        drag.press(boxes, 110, 105);
        drag.move(boxes, 130, 105, 400, 300, false);
        assertTrue(drag.dragging());
        // Back to where it was: still a drag.
        drag.move(boxes, 110, 105, 400, 300, false);
        assertNull(drag.release());
        assertTrue(HudLayout.placed(HudWidget.FPS));
    }

    @Test
    public void everyPanelFitsTheSmallestScreen() {
        for (HudWidget widget : HudWidget.values()) {
            // Its settings, "Reset Position" and "Remove".
            HudPanel panel = new HudPanel(new HudDrag.Box(widget, 2, 200, 40, 9), IonSettingsMenu.widget(widget).size() + 2, 320, 240);
            assertTrue(widget.id, panel.height <= 240);
        }
    }

    @Test
    public void thePanelStaysOnTheScreen() {
        HudPanel beside = new HudPanel(new HudDrag.Box(HudWidget.FPS, 2, 2, 40, 9), 3, 427, 240);
        assertEquals(48, beside.x);
        HudPanel atTheEdge = new HudPanel(new HudDrag.Box(HudWidget.ARMOR, 409, 220, 16, 20), 5, 427, 240);
        assertTrue(atTheEdge.x + atTheEdge.width < 409);
        assertEquals(240, atTheEdge.y + atTheEdge.height);
        assertTrue(atTheEdge.buttonY(4) + 20 < 240);
    }

    private static int[] snapFps(int x, int y, HudDrag.Box... others) {
        return HudLayout.snap(HudWidget.FPS, x, y, 40, 9, 400, 300, Arrays.asList(others));
    }

    @Test
    public void aWidgetSnapsToItsNeighbourAsItsNextLine() {
        HudDrag.Box ping = new HudDrag.Box(HudWidget.PING, 100, 100, 60, 9);
        // Ten pixels a line, as within a widget, and the left edges in line.
        assertArrayEquals(new int[] {100, 110}, snapFps(102, 113, ping));
        assertArrayEquals(new int[] {100, 90}, snapFps(98, 88, ping));
        // The right edges in line.
        assertArrayEquals(new int[] {120, 110}, snapFps(121, 109, ping));
        // Beside it.
        assertArrayEquals(new int[] {161, 100}, snapFps(163, 101, ping));
        // Too far away to matter, and never to itself.
        assertArrayEquals(new int[] {102, 170}, snapFps(102, 170, ping));
        assertArrayEquals(new int[] {102, 113}, snapFps(102, 113, new HudDrag.Box(HudWidget.FPS, 100, 100, 60, 9)));
    }

    @Test
    public void backgroundsSnapIntoOneBox() {
        HudDrag.Box ping = new HudDrag.Box(HudWidget.PING, 100, 100, 60, 14);
        set(HudWidget.FPS, HudOption.BACKGROUND, "on");
        assertArrayEquals(new int[] {100, 115}, snapFps(101, 116, ping));
        set(HudWidget.PING, HudOption.BACKGROUND, "on");
        assertArrayEquals(new int[] {100, 114}, snapFps(101, 116, ping));
    }

    @Test
    public void shiftPlacesAWidgetFreely() {
        List<HudDrag.Box> boxes = Arrays.asList(new HudDrag.Box(HudWidget.FPS, 200, 200, 40, 9),
                new HudDrag.Box(HudWidget.PING, 100, 100, 60, 9));
        HudDrag drag = new HudDrag();
        drag.press(boxes, 200, 200);
        drag.move(boxes, 102, 113, 400, 300, true);
        assertArrayEquals(new int[] {102, 113}, new HudLayout.Placer(400, 300).place(HudWidget.FPS, 40, 9));
        drag.move(boxes, 102, 113, 400, 300, false);
        assertArrayEquals(new int[] {100, 110}, new HudLayout.Placer(400, 300).place(HudWidget.FPS, 40, 9));
    }
}
