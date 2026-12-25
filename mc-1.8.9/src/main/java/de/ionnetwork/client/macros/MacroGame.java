package de.ionnetwork.client.macros;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.settings.GameSettings;
import org.lwjgl.input.Keyboard;

/**
 * Macros in the game on 1.8.9: the keys that set them off and the chat they go to. A macro's key is
 * stored as {@code options.txt} stores one, as its number: LWJGL's key code, the mouse button minus
 * 100, or a character plus 256 for a key LWJGL has no code for.
 */
public final class MacroGame {

    private static final MacroRunner RUNNER = new MacroRunner();
    private static final Sender SENDER = new Sender();

    private MacroGame() {
    }

    /** The key of the keyboard event being handled. */
    static int eventKey() {
        return Keyboard.getEventKey() == Keyboard.KEY_NONE ? Keyboard.getEventCharacter() + 256 : Keyboard.getEventKey();
    }

    static String keyName(IonMacro macro) {
        try {
            return macro.keyLabel(macro.key.isEmpty() ? "" : GameSettings.getKeyDisplayString(Integer.parseInt(macro.key)));
        } catch (RuntimeException e) {
            return macro.key; // a hand-edited file
        }
    }

    /** A keyboard event in the world. */
    public static void onKeyEvent() {
        // With F3 held a key is one of the debug shortcuts.
        if (Keyboard.getEventKeyState() && !Keyboard.isRepeatEvent() && !Keyboard.isKeyDown(Keyboard.KEY_F3)) {
            press(eventKey());
        }
    }

    /** A key or a mouse button (minus 100) going down in the world. */
    public static void press(int code) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.thePlayer == null || IonMacros.all().isEmpty()) {
            return;
        }
        ServerData server = mc.isSingleplayer() ? null : mc.getCurrentServerData();
        for (IonMacro macro : IonMacros.pressed(String.valueOf(code), GuiScreen.isCtrlKeyDown(), GuiScreen.isShiftKeyDown(),
                GuiScreen.isAltKeyDown(), server == null ? null : server.serverIP)) {
            RUNNER.press(macro);
        }
    }

    /** Once per client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) {
            RUNNER.clear();
        } else {
            RUNNER.tick(SENDER);
        }
    }

    /** A screen that is never shown: {@code GuiScreen}'s way of sending also runs the commands client mods add. */
    private static final class Sender extends GuiScreen implements MacroRunner.Chat {

        @Override
        public void send(String message) {
            mc = Minecraft.getMinecraft();
            sendChatMessage(message, false);
        }

        @Override
        public void open(String message) {
            Minecraft game = Minecraft.getMinecraft();
            if (game.currentScreen == null) {
                game.displayGuiScreen(new GuiChat(message));
            }
        }
    }
}
