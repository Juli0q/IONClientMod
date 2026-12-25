package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackClient;
import de.ionnetwork.client.game.IonGame;
import de.ionnetwork.client.screenshots.ScreenshotsClient;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the Beta Feedback key, the Screenshots key and the gameplay keys (Zoom, Fullbright, Edit HUD
 * Layout) to the game's keys before {@code options.txt} is read, so Controls lists them (under
 * "ION Client") and a rebinding is saved and loaded like any vanilla key. This is
 * what Fabric API's key registry would do; the mod does without it.
 */
@Mixin(Options.class)
public abstract class OptionsKeysMixin {

    @Inject(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;load()V"))
    private void ionclient$addKeys(CallbackInfo ci) {
        Options self = (Options) (Object) this;
        ((OptionsAccessor) self).ionclient$setKeyMappings(IonGame.withKeys(ScreenshotsClient.withKey(FeedbackClient.withKey(self.keyMappings))));
    }
}
