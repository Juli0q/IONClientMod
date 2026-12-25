package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import de.ionnetwork.client.macros.MacroGame;
import de.ionnetwork.client.screenshots.ScreenshotsClient;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Feedback key, Enter and Esc while aiming in the world, and the key inside screens (where
 * vanilla hands keys to the screen); then the Screenshots key; then the macros' keys.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void ionclient$feedbackKey(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (FeedbackClient.onKey(window, key, scancode, action) || ScreenshotsClient.onKey(window, key, scancode, action)) {
            ci.cancel();
            return;
        }
        MacroGame.onKey(window, key, scancode, action);
    }
}
