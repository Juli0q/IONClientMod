package de.ionnetwork.client;

import de.ionnetwork.client.capes.IonCapeSource;
import de.ionnetwork.client.capes.IonCapes;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IonSettingsMenuTest {

    /** 1.8.9's screen: both Display options. */
    private static List<IonSettingsMenu.Section> sections() {
        return IonSettingsMenu.sections(1.5, true);
    }

    /** The options of the Capes page, as either version shows it. */
    private static List<IonSettingsMenu.Item> capes() {
        List<IonSettingsMenu.Item> items = new ArrayList<>();
        for (IonSettingsMenu.Section section : IonSettingsMenu.page(IonSettingsMenu.PAGE_CAPES, true, true)) {
            items.addAll(section.items);
        }
        return items;
    }

    private static IonSettingsMenu.Choice cape(String label) {
        for (IonSettingsMenu.Item item : capes()) {
            if (item.label.equals(label)) {
                return (IonSettingsMenu.Choice) item;
            }
        }
        throw new AssertionError("no cape option " + label);
    }

    @After
    public void restore() {
        IonSettings.setOptifineCapes(true);
        IonSettings.setLabyModCapes(true);
        IonSettings.setMinecraftCapes(true);
        IonCapes.setShownByGame(IonCapeSource.OPTIFINE, false);
    }

    // ---- capes ------------------------------------------------------------------------------

    @Test
    public void theMainScreenOpensTheCapesPage() {
        List<String> pages = new ArrayList<>();
        for (IonSettingsMenu.Section section : sections()) {
            for (IonSettingsMenu.Item item : section.items) {
                if (item instanceof IonSettingsMenu.Page) {
                    pages.add(((IonSettingsMenu.Page) item).id);
                }
            }
        }

        assertTrue(pages.contains(IonSettingsMenu.PAGE_CAPES));
        assertEquals("Capes", IonSettingsMenu.pageTitle(IonSettingsMenu.PAGE_CAPES));
    }

    @Test
    public void everyCapeSourceHasItsOwnSwitch() {
        List<String> labels = new ArrayList<>();
        for (IonSettingsMenu.Item item : capes()) {
            labels.add(item.label);
        }

        assertEquals(Arrays.asList("OptiFine", "LabyMod", "MinecraftCapes"), labels);
    }

    @Test
    public void capeSwitchesStartOn() {
        assertEquals("LabyMod: ON", cape("LabyMod").message());
    }

    @Test
    public void aCapeSwitchTurnsItsSourceOff() {
        cape("LabyMod").cycle(false);

        assertFalse(IonSettings.labyModCapes());
        assertTrue(IonSettings.optifineCapes());
        assertTrue(IonSettings.minecraftCapes());
        assertFalse(IonCapeSource.LABYMOD.enabled());
    }

    @Test
    public void optifineSwitchIsLockedWhileOptifineDrawsItsOwnCapes() {
        assertTrue(cape("OptiFine").enabled());

        IonCapes.setShownByGame(IonCapeSource.OPTIFINE, true);

        assertFalse(cape("OptiFine").enabled());
        assertFalse(IonCapeSource.OPTIFINE.enabled());
    }

    // ---- scrolling --------------------------------------------------------------------------

    private static IonSettingsMenu.Layout layout(int width, int height) {
        return IonSettingsMenu.layout(sections(), width, height);
    }

    private static int bottomOfLastRow(IonSettingsMenu.Layout layout) {
        int bottom = 0;
        for (IonSettingsMenu.Slot slot : layout.slots) {
            bottom = Math.max(bottom, slot.y + IonSettingsMenu.BUTTON_HEIGHT);
        }
        return bottom;
    }

    @Test
    public void aScreenThatFitsWithoutHeadingsDoesNotScroll() {
        // 1.21.1's shorter main screen at the default window: too tall with headings, not without.
        IonSettingsMenu.Layout layout = IonSettingsMenu.layout(IonSettingsMenu.sections(0, false), 427, 240);

        assertEquals(0, layout.maxScroll);
        assertTrue(layout.headings.isEmpty());
        assertTrue(bottomOfLastRow(layout) <= layout.bandBottom);
    }

    @Test
    public void aScreenThatScrollsKeepsItsHeadings() {
        assertFalse(layout(427, 240).headings.isEmpty());
    }

    @Test
    public void aTallScreenDoesNotScroll() {
        IonSettingsMenu.Layout layout = layout(960, 540);

        assertEquals(0, layout.maxScroll);
        assertTrue(bottomOfLastRow(layout) <= layout.bandBottom);
    }

    @Test
    public void aShortScreenScrollsDownToItsLastRow() {
        // The default 854x480 window at GUI scale 2.
        IonSettingsMenu.Layout layout = layout(427, 240);

        assertTrue("the options are taller than the band", bottomOfLastRow(layout) > layout.bandBottom);
        assertEquals(bottomOfLastRow(layout) + IonSettingsMenu.SECTION_GAP - layout.bandBottom, layout.maxScroll);
    }

    @Test
    public void aScrollingScreenStartsAtTheTopOfTheBand() {
        IonSettingsMenu.Layout layout = layout(427, 240);

        assertEquals(IonSettingsMenu.HEADER_HEIGHT, layout.bandTop);
        assertEquals(240 - IonSettingsMenu.FOOTER_HEIGHT, layout.bandBottom);
        assertEquals(layout.bandTop + IonSettingsMenu.SECTION_GAP, layout.headings.get(0).y);
    }

    @Test
    public void scrollingStopsAtBothEnds() {
        IonSettingsMenu.Layout layout = layout(427, 240);

        assertEquals(0, layout.clamp(-10));
        assertEquals(40, layout.clamp(40));
        assertEquals(layout.maxScroll, layout.clamp(layout.maxScroll + 10));
    }

    @Test
    public void scrollbarThumbTravelsTheWholeBand() {
        IonSettingsMenu.Layout layout = layout(427, 240);

        assertEquals(layout.bandTop, layout.thumbY(0));
        assertEquals(layout.bandBottom, layout.thumbY(layout.maxScroll) + layout.thumbHeight());
        assertTrue(layout.thumbHeight() < layout.bandBottom - layout.bandTop);
    }

    @Test
    public void draggingTheThumbScrolls() {
        IonSettingsMenu.Layout layout = layout(427, 240);

        assertEquals(0, layout.scrollAt(layout.thumbY(0)));
        assertEquals(layout.maxScroll, layout.scrollAt(layout.thumbY(layout.maxScroll)));
        assertEquals("above the band", 0, layout.scrollAt(-50));
        assertEquals("below the band", layout.maxScroll, layout.scrollAt(1000));
    }

    @Test
    public void scrollbarSitsRightOfTheButtons() {
        IonSettingsMenu.Layout layout = layout(427, 240);
        int right = 0;
        for (IonSettingsMenu.Slot slot : layout.slots) {
            right = Math.max(right, slot.x + slot.width);
        }

        assertTrue(layout.scrollbarX >= right);
        assertTrue(layout.scrollbarX + IonSettingsMenu.SCROLLBAR_WIDTH <= 427);
    }
}
