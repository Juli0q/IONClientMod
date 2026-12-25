package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low Fire: the flames over the screen of a burning player are drawn further down. */
@Mixin(ItemRenderer.class)
public abstract class ItemRendererMixin {

    @Unique
    private boolean ionclient$fireLowered;

    @Inject(method = "renderFireInFirstPerson", at = @At("HEAD"))
    private void ionclient$lowerFire(float partialTicks, CallbackInfo ci) {
        ionclient$fireLowered = IonVisuals.lowFire();
        if (ionclient$fireLowered) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, -IonVisuals.LOW_FIRE_DROP, 0.0F);
        }
    }

    @Inject(method = "renderFireInFirstPerson", at = @At("RETURN"))
    private void ionclient$endLowFire(float partialTicks, CallbackInfo ci) {
        if (ionclient$fireLowered) {
            ionclient$fireLowered = false;
            GlStateManager.popMatrix();
        }
    }
}
