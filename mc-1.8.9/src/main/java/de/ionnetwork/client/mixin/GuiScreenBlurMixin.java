package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonMenuBlur;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Menu Blur: the frame is blurred right before a screen draws its dark in-world background over it. */
@Mixin(GuiScreen.class)
public abstract class GuiScreenBlurMixin {

    @Inject(method = "drawWorldBackground", at = @At("HEAD"))
    private void ionclient$blur(int tint, CallbackInfo ci) {
        IonMenuBlur.draw();
    }
}
