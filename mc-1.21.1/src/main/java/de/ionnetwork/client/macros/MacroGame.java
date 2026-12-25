package de.ionnetwork.client.macros;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.StringUtil;
import org.apache.commons.lang3.StringUtils;
import org.lwjgl.glfw.GLFW;

/**
 * Macros in the game on 1.21.1: the keys that set them off and the chat they go to. A macro's key is
 * stored under the name {@code options.txt} uses ({@code key.keyboard.g}).
 */
public final class MacroGame {

    private static final MacroRunner RUNNER = new MacroRunner();

    private static final MacroRunner.Chat CHAT = new MacroRunner.Chat() {
        /** What the chat box does with a finished message. */
        @Override
        public void send(String message) {
            Minecraft mc = Minecraft.getInstance();
            String text = StringUtil.trimChatMessage(StringUtils.normalizeSpace(message));
            if (text.startsWith("/")) {
                mc.player.connection.sendCommand(text.substring(1));
            } else if (!text.isEmpty()) {
                mc.player.connection.sendChat(text);
            }
        }

        @Override
        public void open(String message) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null) {
                mc.setScreen(new ChatScreen(message));
            }
        }
    };

    private MacroGame() {
    }

    static String keyName(IonMacro macro) {
        try {
            return macro.keyLabel(macro.key.isEmpty() ? "" : InputConstants.getKey(macro.key).getDisplayName().getString());
        } catch (IllegalArgumentException e) {
            return macro.key; // a hand-edited file
        }
    }

    /** A keyboard event, from the game window's own handler. */
    public static void onKey(long window, int key, int scancode, int action) {
        // With F3 held a key is one of the debug shortcuts.
        if (window == Minecraft.getInstance().getWindow().getWindow() && action == GLFW.GLFW_PRESS
                && !InputConstants.isKeyDown(window, GLFW.GLFW_KEY_F3)) {
            press(InputConstants.getKey(key, scancode));
        }
    }

    /** A key or mouse button going down in the world. What it sets off starts with the next tick. */
    public static void press(InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null || mc.player == null || IonMacros.all().isEmpty()) {
            return;
        }
        ServerData server = mc.isLocalServer() ? null : mc.getCurrentServer();
        for (IonMacro macro : IonMacros.pressed(key.getName(), Screen.hasControlDown(), Screen.hasShiftDown(), Screen.hasAltDown(),
                server == null ? null : server.ip)) {
            RUNNER.press(macro);
        }
    }

    /** Once per client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            RUNNER.clear();
        } else {
            RUNNER.tick(CHAT);
        }
    }
}
