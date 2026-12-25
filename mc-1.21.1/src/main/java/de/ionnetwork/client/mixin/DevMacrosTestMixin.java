package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.gui.IonSettingsScreen;
import de.ionnetwork.client.macros.IonMacro;
import de.ionnetwork.client.macros.IonMacros;
import de.ionnetwork.client.macros.MacroListScreen;
import de.ionnetwork.client.macros.MacroScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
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
 * list empty and filled, the editor, the editor after a key was bound in it, the chat after a macro ran
 * and the chat box an auto text opened. The keys go through the game's own key handler. The player's own
 * macros are put back at the end.
 */
@Mixin(Minecraft.class)
public abstract class DevMacrosTestMixin {

    @Shadow
    public Screen screen;

    @Shadow
    public File gameDirectory;

    @Shadow
    public LocalPlayer player;

    @Shadow
    @Final
    public Options options;

    @Shadow
    public abstract void setScreen(Screen screen);

    @Shadow
    public abstract RenderTarget getMainRenderTarget();

    @Shadow
    public abstract void stop();

    @Unique
    private static final boolean ionclient$MACROS_TEST = "macros".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$macrosStep;

    @Unique
    private int ionclient$macrosTicks;

    @Unique
    private List<IonMacro> ionclient$ownMacros;

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$macrosTest(CallbackInfo ci) {
        if (!ionclient$MACROS_TEST) {
            return;
        }
        Minecraft mc = (Minecraft) (Object) this;
        options.pauseOnLostFocus = false;
        if (ionclient$macrosStep >= 1 && screen instanceof PauseScreen) {
            setScreen(null);
        }
        if (++ionclient$macrosTicks < (ionclient$macrosStep == 0 ? 80 : ionclient$macrosStep == 7 ? 60 : 15)) {
            return;
        }
        List<IonMacro> macros = IonMacros.all();
        switch (ionclient$macrosStep) {
            case 0 -> {
                if (!(screen instanceof TitleScreen)) {
                    return;
                }
                LevelSettings settings = new LevelSettings("ionclient-macros", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("ionclient-macros-" + System.currentTimeMillis(), settings,
                        new WorldOptions(0L, false, false), registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), screen);
            }
            case 1 -> {
                if (player == null || screen != null) {
                    return;
                }
                ionclient$ownMacros = new ArrayList<>(macros);
                macros.clear();
                setScreen(new IonSettingsScreen(null));
            }
            case 2 -> {
                ionclient$shootMacros("settings");
                setScreen(new MacroListScreen(null));
            }
            case 3 -> {
                ionclient$shootMacros("empty");
                IonMacro round = new IonMacro();
                round.name = "Round Start";
                round.messages.get(0).text = "Good luck!";
                round.messages.add(new IonMacro.Message("/time set 6000", 0));
                round.messages.add(new IonMacro.Message("Have fun!", 20));
                macros.add(round);
                IonMacro text = new IonMacro();
                text.bind("key.keyboard.h", false, false, false);
                text.openChat = true;
                text.messages.get(0).text = "/msg ";
                macros.add(text);
                IonMacro off = new IonMacro();
                off.name = "Only on ION, switched off";
                off.bind("key.mouse.4", true, false, false);
                off.enabled = false;
                off.servers = "ion-network.de";
                off.messages.get(0).text = "/lobby";
                macros.add(off);
                setScreen(new MacroListScreen(null));
            }
            case 4 -> {
                ionclient$shootMacros("list");
                setScreen(new MacroScreen(new MacroListScreen(null), macros.get(0)));
            }
            case 5 -> {
                ionclient$shootMacros("editor");
                // The key button, clicked as with the mouse, then G.
                screen.mouseClicked(screen.width / 2.0 - 80, 85, 0);
                ionclient$key(GLFW.GLFW_KEY_G);
            }
            case 6 -> {
                ionclient$shootMacros("bound");
                IonClient.LOGGER.info("[autotest] the round macro is bound to {}", macros.get(0).key);
                setScreen(null);
                ionclient$key(GLFW.GLFW_KEY_G);
            }
            case 7 -> {
                ionclient$shootMacros("sent");
                ionclient$key(GLFW.GLFW_KEY_H);
            }
            case 8 -> {
                ionclient$shootMacros("open-chat");
                macros.clear();
                macros.addAll(ionclient$ownMacros);
                setScreen(new MacroListScreen(null));
            }
            default -> stop();
        }
        ionclient$macrosStep++;
        ionclient$macrosTicks = 0;
    }

    @Unique
    private void ionclient$key(int key) {
        Minecraft mc = (Minecraft) (Object) this;
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, GLFW.glfwGetKeyScancode(key), GLFW.GLFW_PRESS, 0);
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), key, GLFW.glfwGetKeyScancode(key), GLFW.GLFW_RELEASE, 0);
    }

    @Unique
    private void ionclient$shootMacros(String name) {
        Screenshot.grab(gameDirectory, "ionclient-macros-" + name + ".png", getMainRenderTarget(),
                message -> IonClient.LOGGER.info("[autotest] {}", message.getString()));
    }
}
