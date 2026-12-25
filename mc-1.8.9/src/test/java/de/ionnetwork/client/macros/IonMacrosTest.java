package de.ionnetwork.client.macros;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ionnetwork.client.IonSettingsMenu;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IonMacrosTest {

    private final MacroRunner runner = new MacroRunner();
    private final List<String> chat = new ArrayList<>();
    private final MacroRunner.Chat log = new MacroRunner.Chat() {
        @Override
        public void send(String message) {
            chat.add(message);
        }

        @Override
        public void open(String message) {
            chat.add("open:" + message);
        }
    };

    @Before
    public void empty() {
        IonMacros.all().clear();
    }

    private static IonMacro macro(String key, String... messages) {
        IonMacro macro = new IonMacro();
        macro.key = key;
        macro.messages.clear();
        for (String message : messages) {
            macro.messages.add(new IonMacro.Message(message, 0));
        }
        IonMacros.all().add(macro);
        return macro;
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            runner.tick(log);
        }
    }

    // ---- which macro a key sets off ---------------------------------------------------------

    @Test
    public void aKeySetsOffItsMacro() {
        IonMacro g = macro("g", "hello");
        macro("h", "other");

        assertEquals(Collections.singletonList(g), IonMacros.pressed("g", false, false, false, null));
    }

    @Test
    public void unboundAndSwitchedOffMacrosStaySilent() {
        macro("", "unbound");
        macro("g", "off").enabled = false;

        assertTrue(IonMacros.pressed("g", false, false, false, null).isEmpty());
        assertTrue(IonMacros.pressed("", false, false, false, null).isEmpty());
    }

    @Test
    public void sprintingDoesNotKeepAPlainKeyFromWorking() {
        IonMacro g = macro("g", "hello");

        assertEquals(Collections.singletonList(g), IonMacros.pressed("g", true, true, false, null));
    }

    @Test
    public void aCombinationWinsOverThePlainKey() {
        IonMacro plain = macro("g", "plain");
        IonMacro combined = macro("g", "combined");
        combined.ctrl = true;

        assertEquals(Collections.singletonList(combined), IonMacros.pressed("g", true, false, false, null));
        assertEquals(Collections.singletonList(plain), IonMacros.pressed("g", false, false, false, null));
    }

    @Test
    public void aMacroCanBeKeptToServers() {
        IonMacro macro = macro("g", "hello");
        assertTrue(macro.worksOn(null));

        macro.servers = "example.org, ion-network.de";
        assertTrue(macro.worksOn("play.example.org:25566"));
        assertTrue("the network's other domains count too", macro.worksOn("ionnetwork.de"));
        assertFalse(macro.worksOn("notexample.org"));
        assertFalse(macro.worksOn(null));
    }

    // ---- playing it -------------------------------------------------------------------------

    @Test
    public void messagesGoOutInOrderAfterTheirWaits() {
        IonMacro macro = macro("g", "/one", "two", "three");
        macro.messages.get(2).waitTicks = 20;

        runner.press(macro);
        ticks(1);
        assertEquals(Arrays.asList("/one", "two"), chat);
        ticks(19);
        assertEquals(2, chat.size());
        ticks(1);
        assertEquals(Arrays.asList("/one", "two", "three"), chat);
        assertFalse(runner.running());
    }

    @Test
    public void anEmptyLineOnlyWaits() {
        IonMacro macro = macro("g", "one", "  ", "two");
        macro.messages.get(1).waitTicks = 10;
        macro.messages.get(2).waitTicks = 5;

        runner.press(macro);
        ticks(15);
        assertEquals(Collections.singletonList("one"), chat);
        ticks(1);
        assertEquals(Arrays.asList("one", "two"), chat);
    }

    @Test
    public void aSecondPressStopsARunningMacro() {
        IonMacro macro = macro("g", "one", "two");
        macro.messages.get(1).waitTicks = 20;

        runner.press(macro);
        ticks(5);
        runner.press(macro);
        ticks(100);

        assertEquals(Collections.singletonList("one"), chat);
    }

    @Test
    public void openChatOnlyWritesTheFirstMessage() {
        IonMacro macro = macro("g", "/msg ", "second");
        macro.openChat = true;

        runner.press(macro);
        ticks(5);

        assertEquals(Collections.singletonList("open:/msg "), chat);
        assertFalse(runner.running());
    }

    @Test
    public void aLongMacroStaysUnderTheServersSpamLimit() {
        String[] messages = new String[IonMacro.MAX_MESSAGES];
        Arrays.fill(messages, "x");
        IonMacro macro = macro("g", messages);
        runner.press(macro);

        int server = 0;
        for (int tick = 0; tick < 1000; tick++) {
            int before = chat.size();
            ticks(1);
            server = Math.max(0, server - 1) + 20 * (chat.size() - before);
            assertTrue("kicked at tick " + tick, server <= 160);
        }
        assertEquals(messages.length, chat.size());
    }

    @Test
    public void whatAServerWouldKickForIsLeftOut() {
        runner.press(macro("g", " \u00a7chi\n "));
        ticks(1);

        assertEquals(Collections.singletonList("chi"), chat);
    }

    // ---- the settings file ------------------------------------------------------------------

    @Test
    public void macrosSurviveARestart() {
        IonMacro macro = macro("34", "one", "two");
        macro.name = "Greeting";
        macro.shift = true;
        macro.enabled = false;
        macro.openChat = true;
        macro.servers = "example.org";
        macro.messages.get(1).waitTicks = 40;
        IonMacros.all().add(new IonMacro());
        JsonObject json = new JsonObject();
        IonMacros.write(json);
        IonMacros.all().clear();

        IonMacros.read(json);

        assertEquals("the untouched one is not kept", 1, IonMacros.all().size());
        IonMacro read = IonMacros.all().get(0);
        assertEquals("Greeting", read.name);
        assertEquals("SHIFT + G", read.keyLabel("G"));
        assertFalse(read.enabled);
        assertTrue(read.openChat);
        assertEquals("example.org", read.servers);
        assertEquals("two", read.messages.get(1).text);
        assertEquals(40, read.messages.get(1).waitTicks);
    }

    @Test
    public void aBrokenFileStillGivesAMacroToEdit() {
        IonMacros.read(new JsonParser().parse("{\"macros\": [3, {\"name\": null, \"messages\": [\"x\"]}]}").getAsJsonObject());

        assertEquals(1, IonMacros.all().size());
        assertEquals(1, IonMacros.all().get(0).messages.size());
    }

    // ---- the screens ------------------------------------------------------------------------

    @Test
    public void theEditorScrollsOnlyWhenItHasTo() {
        IonMacro macro = macro("g", "one");
        assertEquals(0, MacroMenu.editor(macro, 427, 240).maxScroll);

        for (int i = 0; i < 9; i++) {
            macro.messages.add(new IonMacro.Message("", 0));
        }
        IonSettingsMenu.Layout layout = MacroMenu.editor(macro, 427, 240);
        // Scrolled to the end, "+ Add Message" is inside the band.
        assertTrue(MacroMenu.lineY(10) + IonSettingsMenu.BUTTON_HEIGHT - layout.maxScroll <= layout.bandBottom);

        macro.openChat = true;
        assertEquals("an auto text has one line", 0, MacroMenu.editor(macro, 427, 240).maxScroll);
    }

    @Test
    public void aClickFindsItsRow() {
        IonSettingsMenu.Layout layout = MacroMenu.list(20, 427, 240);
        int x = MacroMenu.left(427) + 5;

        assertEquals(0, MacroMenu.rowAt(layout, 20, x, MacroMenu.rowY(0), 0, 427));
        assertEquals(2, MacroMenu.rowAt(layout, 20, x, MacroMenu.rowY(0), 2 * MacroMenu.ROW_HEIGHT, 427));
        assertEquals(-1, MacroMenu.rowAt(layout, 20, x, 10, 0, 427));
        assertEquals(-1, MacroMenu.rowAt(layout, 0, x, MacroMenu.rowY(0), 0, 427));
    }

    @Test
    public void waitsCycleThroughTheirSteps() {
        IonMacro.Message message = new IonMacro.Message("", 0);
        IonSettingsMenu.Choice wait = MacroMenu.wait(message);
        wait.cycle(false);
        assertEquals("Wait: 0.25s", wait.message());

        message.waitTicks = 25;
        assertEquals("Wait: 1s", wait.message());
    }
}
