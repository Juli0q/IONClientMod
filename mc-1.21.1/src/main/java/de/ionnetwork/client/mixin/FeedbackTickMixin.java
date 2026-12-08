package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Beta feedback's per-tick work: the key in the world, the feed's chat lines, "New feedback". */
@Mixin(Minecraft.class)
public abstract class FeedbackTickMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$feedbackTick(CallbackInfo ci) {
        FeedbackClient.tick();
    }
}
