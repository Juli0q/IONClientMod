package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low Fire: the flames over the screen of a burning player are drawn further down. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {

    @Unique
    private static boolean ionclient$fireLowered;

    @Inject(method = "renderFire", at = @At("HEAD"), require = 0)
    private static void ionclient$lowerFire(Minecraft minecraft, PoseStack poseStack, CallbackInfo ci) {
        ionclient$fireLowered = IonVisuals.lowFire();
        if (ionclient$fireLowered) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -IonVisuals.LOW_FIRE_DROP, 0.0F);
        }
    }

    @Inject(method = "renderFire", at = @At("RETURN"), require = 0)
    private static void ionclient$endLowFire(Minecraft minecraft, PoseStack poseStack, CallbackInfo ci) {
        if (ionclient$fireLowered) {
            ionclient$fireLowered = false;
            poseStack.popPose();
        }
    }
}
