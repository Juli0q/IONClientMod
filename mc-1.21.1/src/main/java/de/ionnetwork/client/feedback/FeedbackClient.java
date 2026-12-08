package de.ionnetwork.client.feedback;

import de.ionnetwork.client.mixin.KeyMappingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Beta feedback on 1.21.1 (see {@link Feedback}), the twin of 1.8.9's {@code FeedbackForge}:
 * the Feedback key (F7 by default, in Controls under "ION Client"), picking in any screen, the
 * pause menu's "Beta Feedback" button, and the chat lines the feed brings. 1.21.1 shares one
 * source tree across three loaders with no event bus, so the mixins call in here.
 */
public final class FeedbackClient {

    public static final String CATEGORY = "ION Client";
    public static final KeyMapping KEY = new KeyMapping("Beta Feedback", GLFW.GLFW_KEY_F7, CATEGORY);

    private static boolean ready;
    /**
     * Aim mode: in the world the cursor is captured, so the crosshair picks. Each left click adds
     * (or takes out) the block or entity aimed at instead of attacking; the key or Enter writes,
     * Esc cancels. Separate from {@link Feedback#picking()}, which is picking in a screen.
     */
    private static boolean aiming;
    private static int openWorldIn = -1;
    /** Set while the feed's own lines go into chat, so they stay out of the chat log. */
    private static boolean printing;

    private FeedbackClient() {
    }

    /** Called from {@code Options}' constructor before it loads the saved keys: ours joins them. */
    public static KeyMapping[] withKey(KeyMapping[] keys) {
        Map<String, Integer> order = KeyMappingAccessor.ionclient$categoryOrder();
        if (!order.containsKey(CATEGORY)) {
            order.put(CATEGORY, order.isEmpty() ? 1 : Collections.max(order.values()) + 1);
        }
        for (KeyMapping key : keys) {
            if (key == KEY) {
                return keys;
            }
        }
        KeyMapping[] out = Arrays.copyOf(keys, keys.length + 1);
        out[keys.length] = KEY;
        return out;
    }

    private static boolean ours(Screen screen) {
        return screen instanceof FeedbackScreen || screen instanceof FeedbackListScreen;
    }

    /** Controls is waiting for a key to bind: the press belongs to it. */
    private static boolean binding(Screen screen) {
        return screen instanceof KeyBindsScreen keys && keys.selectedKey != null;
    }

    public static boolean aiming() {
        return aiming;
    }

    /** In the world: a new draft (this frame, this moment) unless one is kept, and the crosshair picks. */
    public static void startAiming() {
        if (Feedback.draft() == null) {
            FeedbackGame.begin();
        }
        aiming = true;
    }

    /** Writing now, however the composer was opened: the crosshair stops picking. */
    static void endAiming() {
        aiming = false;
    }

    /** Aiming done: the composer, about what was picked. */
    public static void write() {
        aiming = false;
        Feedback.Draft draft = Feedback.draft() != null ? Feedback.draft() : FeedbackGame.begin();
        Minecraft.getInstance().setScreen(new FeedbackScreen(null, draft));
    }

    /**
     * A key press. In the world the key starts aiming, and while aiming it (or Enter) writes and
     * Esc cancels (instead of opening the pause menu). In a screen (vanilla only hands keys to
     * bindings in the world) the key starts picking; while picking it (or Enter) opens the
     * composer and Esc cancels. Answers whether the press was used, so the game does not see it.
     */
    public static boolean onKey(long window, int key, int scancode, int action) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        if (window != mc.getWindow().getWindow() || action != GLFW.GLFW_PRESS) {
            return false;
        }
        boolean ourKey = !KEY.isUnbound() && KEY.matches(key, scancode);
        if (screen == null) {
            if (mc.level == null) {
                return false;
            }
            if (aiming) {
                if (ourKey || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                    write();
                    return true;
                }
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    aiming = false;
                    Feedback.discard();
                    return true;
                }
                return false;
            }
            if (ourKey) {
                // On something that already has feedback: open it (reply, mark done); else start aiming.
                List<FeedbackMarkers.Marker> marked = FeedbackMarks.underCrosshair();
                if (!marked.isEmpty()) {
                    mc.setScreen(new FeedbackListScreen(null, marked.get(0).id));
                } else {
                    startAiming();
                }
                return true;
            }
            return false;
        }
        if (ours(screen) || binding(screen)) {
            return false;
        }
        if (Feedback.picking()) {
            if (ourKey || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                Feedback.stopPicking();
                Feedback.Draft draft = Feedback.draft() != null ? Feedback.draft() : FeedbackGame.begin();
                mc.setScreen(new FeedbackScreen(screen, draft));
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                Feedback.discard();
                return true;
            }
            return false;
        }
        if (ourKey) {
            // A draft from "Pick more" keeps its picks; otherwise a new one with this frame.
            if (Feedback.draft() == null) {
                FeedbackGame.begin();
            }
            Feedback.startPicking();
            return true;
        }
        return false;
    }

    /**
     * While aiming (no screen), a left click picks what the crosshair is on: no attacking, no
     * using (presses are swallowed). While picking in a screen, a left click picks what is under
     * the mouse instead of acting, and every button is swallowed.
     */
    public static boolean onMouse(long window, int button, int action) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        if (window != mc.getWindow().getWindow()) {
            return false;
        }
        if (screen == null && aiming) {
            Feedback.Draft draft = Feedback.draft();
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && action == GLFW.GLFW_PRESS && draft != null) {
                FeedbackTarget target = FeedbackGame.crosshair();
                if (target != null) {
                    draft.toggle(target);
                }
            }
            // Releases go through, so a button held when aiming began is not left held down.
            return action == GLFW.GLFW_PRESS;
        }
        if (!Feedback.picking() || screen == null || ours(screen)) {
            return false;
        }
        Feedback.Draft draft = Feedback.draft();
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && action == GLFW.GLFW_PRESS && draft != null) {
            double x = mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
            double y = mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
            draft.toggle(FeedbackGame.underMouse(screen, x, y));
        }
        return true;
    }

    /** The marks on commented slots and buttons, then (while picking) the banner and the picked slots. */
    public static void drawScreen(Screen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!ours(screen)) {
            FeedbackMarks.drawScreen(screen, graphics, mouseX, mouseY);
        }
        drawPicking(screen, graphics);
    }

    private static void drawPicking(Screen screen, GuiGraphics graphics) {
        Feedback.Draft draft = Feedback.draft();
        if (!Feedback.picking() || ours(screen) || draft == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        graphics.pose().pushPose();
        // Above items and tooltips.
        graphics.pose().translate(0.0F, 0.0F, 500.0F);
        int n = 0;
        for (FeedbackTarget target : draft.targets) {
            n++;
            int[] box = FeedbackGame.slotBox(screen, target);
            if (box != null) {
                graphics.fill(box[0], box[1], box[0] + 16, box[1] + 16, 0x80F5A623);
                graphics.drawString(font, String.valueOf(n), box[0] + 1, box[1] + 1, 0xFFFFFF, true);
            }
        }
        String banner = "§lFeedback§r: click to pick (" + draft.targets.size() + ")  ·  "
                + KEY.getTranslatedKeyMessage().getString() + "/Enter: write  ·  Esc: cancel";
        int w = font.width(banner) + 12;
        int left = (screen.width - w) / 2;
        graphics.fill(left, 2, left + w, 16, 0xE0F5A623);
        graphics.drawString(font, banner, left + 6, 5, 0x000000, false);
        int y = 20;
        for (FeedbackTarget target : draft.targets) {
            if (y > 20 + 5 * 10) {
                break;
            }
            String line = font.plainSubstrByWidth(target.label, 200);
            graphics.fill(left, y - 1, left + font.width(line) + 4, y + 9, 0xB0000000);
            graphics.drawString(font, line, left + 2, y, 0xF5C542, false);
            y += 10;
        }
        graphics.pose().popPose();
    }

    /**
     * Over the HUD: while aiming, the banner, the picks and what the crosshair is on; otherwise
     * the comments on what the crosshair rests on, if any.
     */
    public static void drawHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        Feedback.Draft draft = Feedback.draft();
        if (mc.screen != null) {
            return;
        }
        graphics.pose().pushPose();
        // The HUD draws in layers, each 200 deeper than the last (the chat sits far up): above all of them.
        graphics.pose().translate(0.0F, 0.0F, 9000.0F);
        if (!aiming && !mc.options.hideGui) {
            FeedbackMarks.drawCrosshairNote(graphics, KEY.getTranslatedKeyMessage().getString());
        }
        if (!aiming || draft == null) {
            graphics.pose().popPose();
            return;
        }
        Font font = mc.font;
        int width = graphics.guiWidth();
        String banner = "§lFeedback§r: aim and click to pick (" + draft.targets.size() + ")  ·  "
                + KEY.getTranslatedKeyMessage().getString() + "/Enter: write  ·  Esc: cancel";
        int w = font.width(banner) + 12;
        int left = (width - w) / 2;
        graphics.fill(left, 2, left + w, 16, 0xE0F5A623);
        graphics.drawString(font, banner, left + 6, 5, 0x000000, false);
        int y = 20;
        for (FeedbackTarget target : draft.targets) {
            if (y > 20 + 5 * 10) {
                break;
            }
            String line = font.plainSubstrByWidth(target.label, 200);
            graphics.fill(left, y - 1, left + font.width(line) + 4, y + 9, 0xB0000000);
            graphics.drawString(font, line, left + 2, y, 0xF5C542, false);
            y += 10;
        }
        FeedbackTarget aim = FeedbackGame.crosshair();
        if (aim != null) {
            String hint = "§7Aiming at: §f" + aim.label;
            int hx = (width - font.width(hint)) / 2;
            int hy = graphics.guiHeight() / 2 + 12;
            // Backed like the picks: fresh chat lines often run right under the crosshair.
            graphics.fill(hx - 2, hy - 1, hx + font.width(hint) + 2, hy + 9, 0xE8000000);
            graphics.drawString(font, hint, hx, hy, 0xFFFFFF, true);
        }
        graphics.pose().popPose();
    }

    /**
     * Every chat message as it arrives: kept for the chat log a comment carries (the last forty),
     * and answered with the pen " ✎#id" appended when it has feedback.
     */
    public static Component onChat(Component message) {
        if (message == null) {
            return null;
        }
        if (!printing) {
            Feedback.recordChat(message.getString());
        }
        return FeedbackMarks.markChat(message);
    }

    /** Once per client tick, after the game's own. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ready) {
            ready = true;
            Feedback.init(FeedbackGame.session());
        }
        Feedback.setInWorld(mc.level != null);
        // The key is handled where it is pressed (onKey); a click left from a press it let through is dropped.
        while (KEY.consumeClick()) {
            continue;
        }
        if (mc.level == null && aiming) {
            aiming = false;
            Feedback.discard();
        }
        // "Pick more" from the world's composer: back to aiming.
        if (FeedbackScreen.aimRequested && mc.screen == null) {
            FeedbackScreen.aimRequested = false;
            if (mc.level != null) {
                aiming = true;
            }
        }
        // The screen being picked in was closed (E, or the server closed it): its picks go with it.
        if (Feedback.picking() && mc.screen == null) {
            Feedback.discard();
        }
        // "New feedback" in the list closed the menus; a couple of rendered frames later the shot is clean.
        if (FeedbackListScreen.newRequested && mc.screen == null) {
            FeedbackListScreen.newRequested = false;
            openWorldIn = 2;
        }
        if (openWorldIn > 0 && --openWorldIn == 0) {
            openWorldIn = -1;
            if (mc.screen == null && mc.level != null) {
                startAiming();
            }
        }
        if (mc.player != null) {
            String notice;
            while ((notice = Feedback.nextNotice()) != null) {
                printing = true;
                try {
                    mc.gui.getChat().addMessage(Component.literal(notice));
                } finally {
                    printing = false;
                }
            }
        }
    }
}
