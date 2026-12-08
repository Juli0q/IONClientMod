package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the Beta Feedback key to the game's keys before {@code options.txt} is read, so Controls
 * lists it (under "ION Client") and a rebinding is saved and loaded like any vanilla key. This is
 * what Fabric API's key registry would do; the mod does without it.
 */
@Mixin(Options.class)
public abstract class OptionsKeysMixin {

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;load()V"))
    private void ionclient$addFeedbackKey(CallbackInfo ci) {
        Options self = (Options) (Object) this;
        ((OptionsAccessor) self).ionclient$setKeyMappings(FeedbackClient.withKey(self.keyMappings));
    }
}
