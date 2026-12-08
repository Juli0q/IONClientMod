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

    /** In the world: a comment about what the crosshair is on. */
    public static void openInWorld() {
        Feedback.Draft draft = FeedbackGame.begin();
        FeedbackTarget aim = FeedbackGame.crosshair();
        if (aim != null) {
            draft.toggle(aim);
        }
        Minecraft.getInstance().setScreen(new FeedbackScreen(null, draft));
    }

    /**
     * A key press while a screen is open (vanilla only hands keys to bindings in the world): the
     * key starts picking; while picking it (or Enter) opens the composer and Esc cancels. Answers
     * whether the press was used, so the screen does not see it.
     */
    public static boolean onScreenKey(long window, int key, int scancode, int action) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        if (window != mc.getWindow().getWindow() || action != GLFW.GLFW_PRESS || screen == null || ours(screen) || binding(screen)) {
            return false;
        }
        boolean ourKey = !KEY.isUnbound() && KEY.matches(key, scancode);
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

    /** While picking, a left click picks (or un-picks) instead of acting; every button is swallowed. */
    public static boolean onScreenMouse(long window, int button, int action) {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        if (!Feedback.picking() || window != mc.getWindow().getWindow() || screen == null || ours(screen)) {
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

    /** The banner and the picked slots, drawn over the screen being picked in. */
    public static void drawPicking(Screen screen, GuiGraphics graphics) {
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

    /** Every chat message as it arrives, so a comment carries the last forty. */
    public static void onChat(Component message) {
        if (!printing && message != null) {
            Feedback.recordChat(message.getString());
        }
    }

    /** Once per client tick, after the game's own. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!ready) {
            ready = true;
            Feedback.init(FeedbackGame.session());
        }
        Feedback.setInWorld(mc.level != null);
        while (KEY.consumeClick()) {
            if (mc.screen == null && mc.level != null) {
                openInWorld();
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
                openInWorld();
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
