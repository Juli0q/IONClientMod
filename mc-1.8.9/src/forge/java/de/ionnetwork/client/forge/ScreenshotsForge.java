package de.ionnetwork.client.forge;

import de.ionnetwork.client.mixin.GuiScreenAccessor;
import de.ionnetwork.client.screenshots.Screenshots;
import de.ionnetwork.client.screenshots.ScreenshotsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

/**
 * The ways into the screenshot viewer on 1.8.9: the Screenshots key (F9 by default, in Controls
 * under "ION Client"), which works in the world, the main menu and the pause menu, and the pause
 * menu's "Screenshots" button (bottom right, across from "Beta Feedback").
 */
public final class ScreenshotsForge {

    private static final int PAUSE_BUTTON = 0x10FC;

    private final KeyBinding key = new KeyBinding(Screenshots.KEY_NAME, Keyboard.KEY_F9, "ION Client");

    public ScreenshotsForge() {
        ClientRegistry.registerKeyBinding(key);
    }

    /** In the world. */
    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (key.isPressed() && mc.currentScreen == null) {
            mc.displayGuiScreen(new ScreenshotsScreen(null));
        }
    }

    /** In the two menus, where the game hands keys to the screen instead of the bindings. */
    @SubscribeEvent
    public void onScreenKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        GuiScreen gui = event.gui;
        if (!(gui instanceof GuiMainMenu || gui instanceof GuiIngameMenu) || !Keyboard.getEventKeyState()) {
            return;
        }
        int code = Keyboard.getEventKey();
        if (code != Keyboard.KEY_NONE && code == key.getKeyCode()) {
            Minecraft.getMinecraft().displayGuiScreen(new ScreenshotsScreen(gui));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onInitScreen(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiIngameMenu) {
            ((GuiScreenAccessor) event.gui).ionclient$buttons().add(
                    new GuiButton(PAUSE_BUTTON, event.gui.width - 94, event.gui.height - 24, 90, 20, Screenshots.KEY_NAME));
        }
    }

    @SubscribeEvent
    public void onScreenButton(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.gui instanceof GuiIngameMenu && event.button.id == PAUSE_BUTTON) {
            Minecraft.getMinecraft().displayGuiScreen(new ScreenshotsScreen(event.gui));
            event.setCanceled(true);
        }
    }
}
