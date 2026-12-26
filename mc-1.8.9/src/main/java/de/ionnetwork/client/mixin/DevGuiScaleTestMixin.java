package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ScreenShotHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;

/**
 * Development self-test for the GUI Scale button, inert unless {@code IONCLIENT_AUTOTEST=guiscale} is in
 * the environment. It draws the game at 2560x1440 whatever the window's size, goes through every step of
 * the button in Video Settings, logs the label and the scale it gave, and saves
 * {@code screenshots/ionclient-guiscale-*.png}. The player's own scale is put back at the end.
 */
@Mixin(Minecraft.class)
public abstract class DevGuiScaleTestMixin {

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
    public abstract void displayGuiScreen(GuiScreen screen);

    @Shadow
    public abstract Framebuffer getFramebuffer();

    @Shadow
    public abstract void shutdown();

    @Shadow
    private void resize(int width, int height) {
    }

    @Unique
    private static final boolean ionclient$SCALE_TEST = "guiscale".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$scaleTicks;

    @Unique
    private int ionclient$scaleStep = -1;

    @Unique
    private int ionclient$ownScale;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$guiScaleTest(CallbackInfo ci) {
        if (!ionclient$SCALE_TEST || ++ionclient$scaleTicks < (ionclient$scaleStep < 0 ? 80 : 10)) {
            return;
        }
        ionclient$scaleTicks = 0;
        if (ionclient$scaleStep < 0) {
            if (!(currentScreen instanceof GuiMainMenu)) {
                return;
            }
            ionclient$ownScale = gameSettings.guiScale;
            gameSettings.guiScale = 0;
            resize(2560, 1440);
        } else {
            IonClient.LOGGER.info("[autotest] {} -> {} at {}x{}", gameSettings.getKeyBinding(GameSettings.Options.GUI_SCALE),
                    new ScaledResolution((Minecraft) (Object) this).getScaleFactor(), displayWidth, displayHeight);
            IonClient.LOGGER.info("[autotest] {}", ScreenShotHelper.saveScreenshot(mcDataDir,
                    "ionclient-guiscale-" + gameSettings.guiScale + ".png", displayWidth, displayHeight,
                    getFramebuffer()).getUnformattedText());
            gameSettings.setOptionValue(GameSettings.Options.GUI_SCALE, 1);
            if (gameSettings.guiScale == 0 || ionclient$scaleStep > 12) {
                gameSettings.guiScale = ionclient$ownScale;
                gameSettings.saveOptions();
                shutdown();
                return;
            }
        }
        ionclient$scaleStep++;
        displayGuiScreen(new GuiVideoSettings(null, gameSettings));
    }
}
