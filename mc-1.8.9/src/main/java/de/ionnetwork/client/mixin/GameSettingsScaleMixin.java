package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.compat.OptiFine;
import de.ionnetwork.client.gui.IonDisplayScale;
import de.ionnetwork.client.gui.IonGuiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets the GUI Scale button go past Large, to 4x and on for as long as the window has room (see
 * {@link IonGuiScale}). The game itself takes any number, in options.txt too; only the button stopped at
 * 3. OptiFine has more steps of its own, so with it installed the button is left alone.
 */
@Mixin(GameSettings.class)
public abstract class GameSettingsScaleMixin {

    @Shadow
    public int guiScale;

    @Shadow
    protected Minecraft mc;

    @Shadow
    public abstract void saveOptions();

    @Inject(method = "setOptionValue", at = @At("HEAD"), cancellable = true)
    private void ionclient$stepGuiScale(GameSettings.Options option, int value, CallbackInfo ci) {
        if (option != GameSettings.Options.GUI_SCALE || OptiFine.INSTALLED) return;
        double desktop = IonSettings.matchDesktopScale() ? IonDisplayScale.get() : 1.0;
        guiScale = IonGuiScale.step(guiScale, value, IonGuiScale.lastSetting(mc.displayWidth, mc.displayHeight, desktop));
        saveOptions();
        ci.cancel();
    }

    /** Vanilla calls everything past Large "Auto". */
    @Inject(method = "getKeyBinding", at = @At("HEAD"), cancellable = true)
    private void ionclient$nameGuiScale(GameSettings.Options option, CallbackInfoReturnable<String> cir) {
        if (option != GameSettings.Options.GUI_SCALE || guiScale <= IonGuiScale.LARGE || OptiFine.INSTALLED) return;
        cir.setReturnValue(I18n.format(option.getEnumString()) + ": " + guiScale + "x");
    }
}
