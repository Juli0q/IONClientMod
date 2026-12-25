package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonGame;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: while its key is held the world's field of view is narrowed; the hand keeps its own. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void ionclient$zoom(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        if (useFovSetting) {
            double fov = cir.getReturnValue();
            double zoomed = IonGame.fov(fov);
            if (zoomed != fov) {
                cir.setReturnValue(zoomed);
            }
        }
    }
}
