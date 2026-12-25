package de.ionnetwork.client.game;

import com.mojang.blaze3d.platform.InputConstants;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.feedback.FeedbackClient;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.hud.IonHud;
import de.ionnetwork.client.macros.MacroGame;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.Arrays;

/**
 * The gameplay keys on 1.21.1, the twin of 1.8.9's {@code GameForge}: Zoom (C), Fullbright and
 * Edit HUD Layout (both unbound), in Controls under "ION Client". The mixins call in here, as
 * they do for beta feedback.
 */
public final class IonGame {

    public static final KeyMapping ZOOM = new KeyMapping("Zoom", GLFW.GLFW_KEY_C, FeedbackClient.CATEGORY);
    public static final KeyMapping FULLBRIGHT = new KeyMapping("Fullbright", GLFW.GLFW_KEY_UNKNOWN, FeedbackClient.CATEGORY);
    public static final KeyMapping EDITOR = new KeyMapping("Edit HUD Layout", GLFW.GLFW_KEY_UNKNOWN, FeedbackClient.CATEGORY);

    private IonGame() {
    }

    /** Called from {@code Options}' constructor before it loads the saved keys, after the feedback key joined them. */
    public static KeyMapping[] withKeys(KeyMapping[] keys) {
        KeyMapping[] ours = {ZOOM, FULLBRIGHT, EDITOR};
        if (Arrays.asList(keys).contains(ZOOM)) {
            return keys;
        }
        KeyMapping[] out = Arrays.copyOf(keys, keys.length + ours.length);
        System.arraycopy(ours, 0, out, keys.length, ours.length);
        return out;
    }

    /** The world's field of view: asked every frame, so the zoom follows its key without a tick's delay. */
    public static double fov(double fov) {
        Minecraft mc = Minecraft.getInstance();
        IonZoom.hold(ZOOM.isDown() && mc.screen == null && mc.player != null);
        return IonZoom.fov(fov);
    }

    /** A turn of the wheel in the world; answers whether the zoom took it. */
    public static boolean onScroll(double amount) {
        Minecraft mc = Minecraft.getInstance();
        return mc.screen == null && mc.getOverlay() == null && mc.player != null && IonZoom.scroll(amount);
    }

    /** A mouse button going down in the world counts for the CPS widget, and can be a macro's key. */
    public static void onPress(int button, int action) {
        Minecraft mc = Minecraft.getInstance();
        if (action != GLFW.GLFW_PRESS || mc.screen != null || mc.player == null || FeedbackClient.aiming()) {
            return;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            IonHud.LEFT_CLICKS.click(System.currentTimeMillis());
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            IonHud.RIGHT_CLICKS.click(System.currentTimeMillis());
        }
        MacroGame.press(InputConstants.Type.MOUSE.getOrCreate(button));
    }

    /** Once per client tick: the keys that act on a press, and the macros. */
    public static void tick() {
        MacroGame.tick();
        Minecraft mc = Minecraft.getInstance();
        boolean inWorld = mc.screen == null && mc.player != null;
        while (FULLBRIGHT.consumeClick()) {
            if (inWorld) {
                IonSettings.setFullbright(!IonSettings.fullbright());
                mc.gui.setOverlayMessage(Component.literal("Fullbright: " + (IonSettings.fullbright() ? "ON" : "OFF")), false);
                save();
            }
        }
        while (EDITOR.consumeClick()) {
            if (inWorld) {
                mc.setScreen(new HudEditorScreen(null));
                inWorld = false;
            }
        }
    }

    private static void save() {
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the ION Client settings", e);
        }
    }
}
