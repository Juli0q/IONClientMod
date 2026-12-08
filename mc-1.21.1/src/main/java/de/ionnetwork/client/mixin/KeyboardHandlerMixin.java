package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Feedback key inside screens, where vanilla hands keys to the screen and not to bindings. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void ionclient$feedbackKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (FeedbackClient.onScreenKey(window, key, scancode, action)) {
            ci.cancel();
        }
    }
}
