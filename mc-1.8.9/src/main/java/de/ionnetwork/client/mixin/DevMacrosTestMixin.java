package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.gui.IonSettingsScreen;
import de.ionnetwork.client.macros.IonMacro;
import de.ionnetwork.client.macros.IonMacros;
import de.ionnetwork.client.macros.MacroGame;
import de.ionnetwork.client.macros.MacroListScreen;
import de.ionnetwork.client.macros.MacroScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Development self-test for the macros, inert unless {@code IONCLIENT_AUTOTEST=macros} is in the
 * environment. In a flat world it saves {@code screenshots/ionclient-macros-*.png}: the settings, the
 * list empty and filled, the editor for both kinds, the chat after a macro ran and the chat
 * box an auto text opened. LWJGL takes no made-up key events, so the presses start at
 * {@link MacroGame#press}. The player's own macros are put back at the end.
 */
@Mixin(Minecraft.class)
public abstract class DevMacrosTestMixin {

    @Shadow
    public GuiScreen currentScreen;

    @Shadow
    public int displayWidth;

    @Shadow
    public int displayHeight;

    @Shadow
    public File mcDataDir;

    @Shadow
    public GameSettings gameSettings;

    @Shadow
    public EntityPlayerSP thePlayer;

    @Shadow
    public abstract void displayGuiScreen(GuiScreen screen);

    @Shadow
    public abstract Framebuffer getFramebuffer();

    @Shadow
    public abstract void shutdown();

    @Shadow
    public abstract void launchIntegratedServer(String folderName, String worldName, WorldSettings settings);

    @Unique
    private static final boolean ionclient$MACROS_TEST = "macros".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$macrosStep;

    @Unique
    private int ionclient$macrosTicks;

    @Unique
    private List<IonMacro> ionclient$ownMacros;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$macrosTest(CallbackInfo ci) {
        if (!ionclient$MACROS_TEST) {
            return;
        }
        gameSettings.pauseOnLostFocus = false;
        if (++ionclient$macrosTicks < (ionclient$macrosStep == 0 ? 80 : ionclient$macrosStep == 7 ? 60 : 15)) {
            return;
        }
        List<IonMacro> macros = IonMacros.all();
        switch (ionclient$macrosStep) {
            case 0:
                if (!(currentScreen instanceof GuiMainMenu)) {
                    return;
                }
                launchIntegratedServer("ionclient-macrostest", "ionclient-macrostest",
                        new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                break;
            case 1:
                if (thePlayer == null || currentScreen != null) {
                    return;
                }
                ionclient$ownMacros = new ArrayList<>(macros);
                macros.clear();
                displayGuiScreen(new IonSettingsScreen(null));
                break;
            case 2:
                ionclient$shootMacros("settings");
                displayGuiScreen(new MacroListScreen(null));
                break;
            case 3:
                ionclient$shootMacros("empty");
                IonMacro round = new IonMacro();
                round.name = "Round Start";
                round.bind(String.valueOf(Keyboard.KEY_G), false, false, false);
                round.messages.get(0).text = "Good luck!";
                round.messages.add(new IonMacro.Message("/time set 6000", 0));
                round.messages.add(new IonMacro.Message("Have fun!", 20));
                macros.add(round);
                IonMacro text = new IonMacro();
                text.bind(String.valueOf(Keyboard.KEY_H), false, false, false);
                text.openChat = true;
                text.messages.get(0).text = "/msg ";
                macros.add(text);
                IonMacro off = new IonMacro();
                off.name = "Only on ION, switched off";
                off.bind("-97", true, false, false);
                off.enabled = false;
                off.servers = "ion-network.de";
                off.messages.get(0).text = "/lobby";
                macros.add(off);
                displayGuiScreen(new MacroListScreen(null));
                break;
            case 4:
                ionclient$shootMacros("list");
                displayGuiScreen(new MacroScreen(new MacroListScreen(null), macros.get(0)));
                break;
            case 5:
                ionclient$shootMacros("editor");
                displayGuiScreen(new MacroScreen(new MacroListScreen(null), macros.get(1)));
                break;
            case 6:
                ionclient$shootMacros("editor-open-chat");
                displayGuiScreen(null);
                MacroGame.press(Keyboard.KEY_G);
                break;
            case 7:
                ionclient$shootMacros("sent");
                MacroGame.press(Keyboard.KEY_H);
                break;
            case 8:
                ionclient$shootMacros("open-chat");
                macros.clear();
                macros.addAll(ionclient$ownMacros);
                displayGuiScreen(new MacroListScreen(null));
                break;
            default:
                shutdown();
                break;
        }
        ionclient$macrosStep++;
        ionclient$macrosTicks = 0;
    }

    @Unique
    private void ionclient$shootMacros(String name) {
        IonClient.LOGGER.info("[autotest] {}", ScreenShotHelper.saveScreenshot(mcDataDir, "ionclient-macros-" + name + ".png",
                displayWidth, displayHeight, getFramebuffer()).getUnformattedText());
    }
}
