package de.ionnetwork.client.forge;

import de.ionnetwork.client.feedback.Feedback;
import de.ionnetwork.client.feedback.FeedbackGame;
import de.ionnetwork.client.feedback.FeedbackListScreen;
import de.ionnetwork.client.feedback.FeedbackScreen;
import de.ionnetwork.client.feedback.FeedbackTarget;
import de.ionnetwork.client.mixin.GuiScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import de.ionnetwork.client.feedback.FeedbackMarkers;
import de.ionnetwork.client.feedback.FeedbackMarks;
import java.util.List;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Beta feedback on 1.8.9 (see {@link Feedback}): the Feedback key (F7 by default, in Controls
 * under "ION Client"), picking in any screen, the pause menu's "Feedback" button, and the chat
 * lines the feed brings.
 */
public final class FeedbackForge {

    private static final int PAUSE_BUTTON = 0x10FB;

    private final KeyBinding key = new KeyBinding("Beta Feedback", Keyboard.KEY_F7, "ION Client");
    private int openWorldIn = -1;
    /**
     * Aim mode: in the world the cursor is captured, so the crosshair picks. Each left click adds
     * (or takes out) the block or entity aimed at instead of attacking; the key or Enter writes,
     * Esc cancels.
     */
    private boolean aiming;
    private boolean closePauseMenu;

    public FeedbackForge() {
        ClientRegistry.registerKeyBinding(key);
        Feedback.init(FeedbackGame.session());
    }

    private static boolean ours(GuiScreen screen) {
        return screen instanceof FeedbackScreen || screen instanceof FeedbackListScreen;
    }

    /** In the world: the key starts aiming; while aiming it (or Enter) opens the composer. */
    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean pressed = key.isPressed();
        if (mc.currentScreen != null || mc.theWorld == null) {
            return;
        }
        boolean enter = Keyboard.getEventKeyState() && Keyboard.getEventKey() == Keyboard.KEY_RETURN;
        if (aiming && (pressed || enter)) {
            write();
        } else if (pressed) {
            // On something that already has feedback: open it (reply, mark done); else start aiming.
            List<FeedbackMarkers.Marker> marked = FeedbackMarks.underCrosshair();
            if (!marked.isEmpty()) {
                mc.displayGuiScreen(new FeedbackListScreen(null, marked.get(0).id));
            } else {
                startAiming();
            }
        }
    }

    private void startAiming() {
        if (Feedback.draft() == null) {
            FeedbackGame.begin();
        }
        aiming = true;
    }

    private void write() {
        aiming = false;
        Feedback.Draft draft = Feedback.draft() != null ? Feedback.draft() : FeedbackGame.begin();
        Minecraft.getMinecraft().displayGuiScreen(new FeedbackScreen(null, draft));
    }

    /** While aiming, a left click picks what the crosshair is on; no attacking, no using. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onWorldMouse(MouseEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!aiming || mc.currentScreen != null || event.button < 0) {
            return;
        }
        event.setCanceled(true);
        if (event.button == 0 && event.buttonstate && Feedback.draft() != null) {
            FeedbackTarget target = FeedbackGame.crosshair();
            if (target != null) {
                Feedback.draft().toggle(target);
            }
        }
    }

    /** Tags over commented blocks and entities. */
    @SubscribeEvent
    public void onWorldDrawn(RenderWorldLastEvent event) {
        FeedbackMarks.drawWorld(event.partialTicks);
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        if (!aiming && Minecraft.getMinecraft().currentScreen == null) {
            FeedbackMarks.drawCrosshairNote(event.resolution.getScaledWidth(), event.resolution.getScaledHeight(), Keyboard.getKeyName(key.getKeyCode()));
        }
        if (!aiming || Feedback.draft() == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        int width = event.resolution.getScaledWidth();
        FeedbackTarget aim = FeedbackGame.crosshair();
        String banner = "§lFeedback§r: aim and click to pick (" + Feedback.draft().targets.size() + ")  ·  "
                + Keyboard.getKeyName(key.getKeyCode()) + "/Enter: write  ·  Esc: cancel";
        int w = mc.fontRendererObj.getStringWidth(banner) + 12;
        int left = (width - w) / 2;
        Gui.drawRect(left, 2, left + w, 16, 0xE0F5A623);
        mc.fontRendererObj.drawString(banner, left + 6, 5, 0x000000);
        int y = 20;
        for (FeedbackTarget target : Feedback.draft().targets) {
            if (y > 20 + 5 * 10) {
                break;
            }
            String line = mc.fontRendererObj.trimStringToWidth(target.label, 200);
            Gui.drawRect(left, y - 1, left + mc.fontRendererObj.getStringWidth(line) + 4, y + 9, 0xB0000000);
            mc.fontRendererObj.drawString(line, left + 2, y, 0xF5C542);
            y += 10;
        }
        if (aim != null) {
            String hint = "§7Aiming at: §f" + aim.label;
            int hw = mc.fontRendererObj.getStringWidth(hint);
            int hy = event.resolution.getScaledHeight() / 2 + 12;
            Gui.drawRect((width - hw) / 2 - 3, hy - 1, (width + hw) / 2 + 3, hy + 9, 0xB0000000);
            mc.fontRendererObj.drawStringWithShadow(hint, (width - hw) / 2, hy, 0xFFFFFF);
        }
    }

    /** In a screen: the key starts picking; while picking it (or Enter) opens the composer. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onScreenKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!Keyboard.getEventKeyState() || ours(event.gui)) {
            return;
        }
        int code = Keyboard.getEventKey();
        Minecraft mc = Minecraft.getMinecraft();
        if (Feedback.picking()) {
            if (code == key.getKeyCode() || code == Keyboard.KEY_RETURN) {
                Feedback.stopPicking();
                mc.displayGuiScreen(new FeedbackScreen(event.gui, Feedback.draft()));
                event.setCanceled(true);
            } else if (code == Keyboard.KEY_ESCAPE) {
                Feedback.discard();
                event.setCanceled(true);
            }
            return;
        }
        if (code == key.getKeyCode() && code != Keyboard.KEY_NONE) {
            // A draft from "Pick more" keeps its picks; otherwise a new one with this frame.
            if (Feedback.draft() == null) {
                FeedbackGame.begin();
            }
            Feedback.startPicking();
            event.setCanceled(true);
        }
    }

    /** While picking, a left click picks (or un-picks) instead of acting. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onScreenMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (!Feedback.picking() || ours(event.gui) || Mouse.getEventButton() < 0) {
            return;
        }
        event.setCanceled(true);
        if (Mouse.getEventButton() != 0 || !Mouse.getEventButtonState() || Feedback.draft() == null) {
            return;
        }
        GuiScreen gui = event.gui;
        int x = Mouse.getEventX() * gui.width / Minecraft.getMinecraft().displayWidth;
        int y = gui.height - Mouse.getEventY() * gui.height / Minecraft.getMinecraft().displayHeight - 1;
        Feedback.draft().toggle(FeedbackGame.underMouse(gui, x, y));
    }

    @SubscribeEvent
    public void onScreenDrawn(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (!ours(event.gui)) {
            FeedbackMarks.drawScreen(event.gui, event.mouseX, event.mouseY);
        }
        if (!Feedback.picking() || ours(event.gui) || Feedback.draft() == null) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        GuiScreen gui = event.gui;
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        int n = 0;
        for (FeedbackTarget target : Feedback.draft().targets) {
            n++;
            int[] box = FeedbackGame.slotBox(gui, target);
            if (box != null) {
                Gui.drawRect(box[0], box[1], box[0] + 16, box[1] + 16, 0x80F5A623);
                mc.fontRendererObj.drawStringWithShadow(String.valueOf(n), box[0] + 1, box[1] + 1, 0xFFFFFF);
            }
        }
        String banner = "§lFeedback§r: click to pick (" + Feedback.draft().targets.size() + ")  ·  "
                + Keyboard.getKeyName(key.getKeyCode()) + "/Enter: write  ·  Esc: cancel";
        int w = mc.fontRendererObj.getStringWidth(banner) + 12;
        int left = (gui.width - w) / 2;
        Gui.drawRect(left, 2, left + w, 16, 0xE0F5A623);
        mc.fontRendererObj.drawString(banner, left + 6, 5, 0x000000);
        int y = 20;
        for (FeedbackTarget target : Feedback.draft().targets) {
            if (y > 20 + 5 * 10) {
                break;
            }
            String line = mc.fontRendererObj.trimStringToWidth(target.label, 200);
            Gui.drawRect(left, y - 1, left + mc.fontRendererObj.getStringWidth(line) + 4, y + 9, 0xB0000000);
            mc.fontRendererObj.drawString(line, left + 2, y, 0xF5C542);
            y += 10;
        }
        GlStateManager.enableDepth();
    }

    @SubscribeEvent
    public void onInitScreen(GuiScreenEvent.InitGuiEvent.Post event) {
        // Esc while aiming opens the pause menu: that is the cancel; the menu goes again next tick.
        if (event.gui instanceof FeedbackScreen) {
            aiming = false; // writing now, however the composer was opened
        }
        if (aiming && event.gui instanceof GuiIngameMenu) {
            aiming = false;
            Feedback.discard();
            closePauseMenu = true;
            return;
        }
        if (event.gui instanceof GuiIngameMenu) {
            ((GuiScreenAccessor) event.gui).ionclient$buttons().add(new GuiButton(PAUSE_BUTTON, 4, event.gui.height - 24, 90, 20, "Beta Feedback"));
        }
    }

    @SubscribeEvent
    public void onScreenButton(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.gui instanceof GuiIngameMenu && event.button.id == PAUSE_BUTTON) {
            Minecraft.getMinecraft().displayGuiScreen(new FeedbackListScreen(event.gui));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.type != 2 && event.message != null) {
            Feedback.recordChat(event.message.getUnformattedText());
            event.message = FeedbackMarks.markChat(event.message);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        Feedback.setInWorld(mc.theWorld != null);
        if (closePauseMenu) {
            closePauseMenu = false;
            if (mc.currentScreen instanceof GuiIngameMenu) {
                mc.displayGuiScreen(null);
            }
        }
        if (mc.theWorld == null && aiming) {
            aiming = false;
            Feedback.discard();
        }
        // "Pick more" from the world's composer: back to aiming.
        if (FeedbackScreen.aimRequested && mc.currentScreen == null) {
            FeedbackScreen.aimRequested = false;
            aiming = true;
        }
        // The screen being picked in was closed (E, or the server closed it): its picks go with it.
        if (Feedback.picking() && mc.currentScreen == null) {
            Feedback.discard();
        }
        // "New feedback" in the list closed the menus; one rendered frame later the shot is clean.
        if (FeedbackListScreen.newRequested && mc.currentScreen == null) {
            FeedbackListScreen.newRequested = false;
            openWorldIn = 2;
        }
        if (openWorldIn > 0 && --openWorldIn == 0 && mc.currentScreen == null && mc.theWorld != null) {
            openWorldIn = -1;
            startAiming();
        }
        if (mc.thePlayer != null) {
            String notice;
            while ((notice = Feedback.nextNotice()) != null) {
                mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText(notice));
            }
        }
    }
}
