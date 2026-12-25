package de.ionnetwork.client.screenshots;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;

/**
 * The ways into the screenshot viewer on 1.21.1, and what its screens need from the game: the
 * Screenshots key (F9 by default, in Controls under "ION Client"), which works in the world, on
 * the title screen and in the pause menu. The pause menu's button and chat's "Saved screenshot"
 * link are mixins of their own ({@code PauseScreenMixin}, {@code ScreenShotLinkMixin}).
 */
public final class ScreenshotsClient {

    public static final KeyMapping KEY = new KeyMapping(Screenshots.KEY_NAME, GLFW.GLFW_KEY_F9, FeedbackClient.CATEGORY);

    private ScreenshotsClient() {
    }

    /** Called from {@code Options}' constructor before it loads the saved keys: ours joins them. */
    public static KeyMapping[] withKey(KeyMapping[] keys) {
        for (KeyMapping key : keys) {
            if (key == KEY) {
                return keys;
            }
        }
        KeyMapping[] out = Arrays.copyOf(keys, keys.length + 1);
        out[keys.length] = KEY;
        return out;
    }

    /** A key press; answers whether it opened the viewer, so the game does not see it. */
    public static boolean onKey(long window, int key, int scancode, int action) {
        Minecraft mc = Minecraft.getInstance();
        if (window != mc.getWindow().getWindow() || action != GLFW.GLFW_PRESS || KEY.isUnbound() || !KEY.matches(key, scancode)
                || mc.getOverlay() != null) {
            return false;
        }
        Screen screen = mc.screen;
        if (screen == null ? mc.level != null : screen instanceof TitleScreen || screen instanceof PauseScreen) {
            mc.setScreen(new ScreenshotsScreen(screen));
            return true;
        }
        return false;
    }

    public static File folder() {
        return new File(Minecraft.getInstance().gameDirectory, Screenshot.SCREENSHOT_DIR);
    }

    /** Whether {@code file} is a picture in the game's screenshots folder (the one chat's "Saved screenshot" link names). */
    public static boolean isScreenshot(File file) {
        if (!file.isFile() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
            return false;
        }
        try {
            return folder().getCanonicalFile().equals(file.getCanonicalFile().getParentFile());
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Whether the game window is a Wayland-native one (GLFW's X11 backend is the default, also
     * under XWayland). AWT cannot reach every Wayland compositor's clipboard from there (see
     * {@link ScreenshotClipboard}).
     */
    public static boolean waylandWindow() {
        return GLFW.glfwGetPlatform() == GLFW.GLFW_PLATFORM_WAYLAND;
    }

    public static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
