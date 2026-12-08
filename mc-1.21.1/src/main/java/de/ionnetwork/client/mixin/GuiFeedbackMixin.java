package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the aiming banner over the HUD while feedback picks with the crosshair. */
@Mixin(Gui.class)
public abstract class GuiFeedbackMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void ionclient$drawAiming(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        FeedbackClient.drawAiming(graphics);
    }
}
