package de.ionnetwork.client.game;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/**
 * The gameplay additions' state on 1.8.9: whether the zoom key exists, and Toggle Sprint and
 * Toggle Sneak, which later versions have in vanilla's Controls.
 */
public final class IonGame {

    private static final Toggle SPRINT = new Toggle();
    private static final Toggle SNEAK = new Toggle();
    private static boolean zoomAvailable;

    private IonGame() {
    }

    /** Whether this mod registered its zoom key; it leaves zooming to OptiFine where that is installed. */
    public static boolean zoomAvailable() {
        return zoomAvailable;
    }

    public static void setZoomAvailable(boolean available) {
        zoomAvailable = available;
    }

    public static boolean sprintToggled() {
        return SPRINT.on;
    }

    public static boolean sneakToggled() {
        return SNEAK.on;
    }

    /**
     * Keeps the toggled keys held. Called at the start of every tick and again after every key and
     * mouse event, since the release of the very press that toggled a key would otherwise let it
     * go for a tick: a sneaking player would stand up for a moment.
     */
    public static void holdToggles() {
        Minecraft mc = Minecraft.getMinecraft();
        boolean inGame = mc.thePlayer != null && mc.currentScreen == null;
        SPRINT.update(mc.gameSettings.keyBindSprint, IonSettings.toggleSprint(), inGame);
        SNEAK.update(mc.gameSettings.keyBindSneak, IonSettings.toggleSneak(), inGame);
    }

    /** Switches Fullbright from its key, and remembers it like a change in the settings screen. */
    public static void flipFullbright() {
        IonSettings.setFullbright(!IonSettings.fullbright());
        Minecraft.getMinecraft().ingameGUI.setRecordPlaying("Fullbright: " + (IonSettings.fullbright() ? "ON" : "OFF"), false);
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the ION Client settings", e);
        }
    }

    private static final class Toggle {
        boolean on;
        private boolean wasDown;
        private boolean holding;

        void update(KeyBinding key, boolean enabled, boolean inGame) {
            int code = key.getKeyCode();
            boolean down = physicallyDown(code);
            if (!enabled) {
                on = false;
            } else if (inGame && down && !wasDown) {
                on = !on;
            }
            wasDown = down;
            if (on && inGame) {
                KeyBinding.setKeyBindState(code, true);
                holding = true;
            } else if (holding) {
                // Hand the key back as the player really holds it.
                holding = false;
                KeyBinding.setKeyBindState(code, down && inGame);
            }
        }

        private static boolean physicallyDown(int code) {
            if (code == Keyboard.KEY_NONE) {
                return false;
            }
            if (code < 0) {
                return Mouse.isButtonDown(code + 100);
            }
            return code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
        }
    }
}
