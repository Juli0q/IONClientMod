package de.ionnetwork.client.forge;

import de.ionnetwork.client.game.IonGame;
import de.ionnetwork.client.game.IonZoom;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.hud.IonHud;
import de.ionnetwork.client.hud.IonRoundHud;
import de.ionnetwork.client.macros.MacroGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * The HUD widgets, the macros' keys and the gameplay keys on 1.8.9: Zoom (C), Fullbright and Edit HUD Layout (both
 * unbound), in Controls under "ION Client". The zoom key is left out beside OptiFine, which has
 * its own on the same key.
 */
public final class GameForge {

    private static final String CATEGORY = "ION Client";

    private final KeyBinding zoom;
    private final KeyBinding fullbright = new KeyBinding("Fullbright", Keyboard.KEY_NONE, CATEGORY);
    private final KeyBinding editor = new KeyBinding("Edit HUD Layout", Keyboard.KEY_NONE, CATEGORY);

    public GameForge() {
        zoom = FMLClientHandler.instance().hasOptifine() ? null : new KeyBinding("Zoom", Keyboard.KEY_C, CATEGORY);
        if (zoom != null) {
            ClientRegistry.registerKeyBinding(zoom);
        }
        ClientRegistry.registerKeyBinding(fullbright);
        ClientRegistry.registerKeyBinding(editor);
        IonGame.setZoomAvailable(zoom != null);
    }

    /** What is held right now: the zoom key, and the keys Toggle Sprint and Toggle Sneak hold. */
    private void held() {
        IonZoom.hold(zoom != null && zoom.isKeyDown() && Minecraft.getMinecraft().currentScreen == null);
        IonGame.holdToggles();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            IonRoundHud.restore();
            held();
        } else {
            MacroGame.tick();
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        held();
        Minecraft mc = Minecraft.getMinecraft();
        boolean inWorld = mc.currentScreen == null && mc.thePlayer != null;
        if (fullbright.isPressed() && inWorld) {
            IonGame.flipFullbright();
        }
        if (editor.isPressed() && inWorld) {
            mc.displayGuiScreen(new HudEditorScreen(null));
        }
        MacroGame.onKeyEvent();
    }

    @SubscribeEvent
    public void onMouseKey(InputEvent.MouseInputEvent event) {
        held();
        if (Mouse.getEventButton() >= 0 && Mouse.getEventButtonState()) {
            MacroGame.press(Mouse.getEventButton() - 100);
        }
    }

    /** In the world: clicks count for the CPS widget, and the wheel zooms while the zoom key is held. */
    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (Minecraft.getMinecraft().currentScreen != null) {
            return;
        }
        if (event.dwheel != 0 && IonZoom.scroll(event.dwheel)) {
            event.setCanceled(true);
            return;
        }
        if (event.buttonstate) {
            if (event.button == 0) {
                IonHud.LEFT_CLICKS.click(System.currentTimeMillis());
            } else if (event.button == 1) {
                IonHud.RIGHT_CLICKS.click(System.currentTimeMillis());
            }
        }
    }

    /** Last of all mods, so that none of them can still keep the game from drawing the part. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHudPart(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.EXPERIENCE) {
            IonRoundHud.beforeExperience();
        } else if (event.type == RenderGameOverlayEvent.ElementType.HEALTH) {
            IonRoundHud.beforeHearts();
        }
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.EXPERIENCE) {
            IonRoundHud.afterExperience(event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
        } else if (event.type == RenderGameOverlayEvent.ElementType.HEALTH) {
            IonRoundHud.restore();
        } else if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            IonRoundHud.drawCrosshair(event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
            IonHud.drawInGame(event.resolution.getScaledWidth(), event.resolution.getScaledHeight());
        }
    }
}
