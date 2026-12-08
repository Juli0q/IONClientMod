package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the picking banner and the picked slots over whatever screen is being picked in. */
@Mixin(Screen.class)
public abstract class ScreenFeedbackMixin {

    @Inject(method = "renderWithTooltip", at = @At("TAIL"))
    private void ionclient$drawPicking(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        FeedbackClient.drawPicking((Screen) (Object) this, graphics);
    }
}
