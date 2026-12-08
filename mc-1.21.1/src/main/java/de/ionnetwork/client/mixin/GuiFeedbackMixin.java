package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws over the HUD: the aiming banner, or the comments on what the crosshair rests on. */
@Mixin(Gui.class)
public abstract class GuiFeedbackMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void ionclient$drawFeedback(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        FeedbackClient.drawHud(graphics);
    }
}
