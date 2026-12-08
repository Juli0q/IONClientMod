package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While aiming or picking feedback targets, clicks pick instead of attacking or reaching the screen (the wheel still scrolls). */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void ionclient$pick(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (FeedbackClient.onMouse(window, button, action)) {
            ci.cancel();
        }
    }
}
