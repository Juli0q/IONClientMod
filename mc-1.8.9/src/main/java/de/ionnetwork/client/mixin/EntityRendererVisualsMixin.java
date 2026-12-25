package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonMenuBlur;
import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The camera's part of the Visuals page ({@link IonVisuals}): Minimal Bobbing, Dynamic FOV and
 * Damage Tilt. It also tells {@link IonMenuBlur} when a frame begins.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererVisualsMixin {

    @Shadow
    private Minecraft mc;

    @Shadow
    private void setupViewBobbing(float partialTicks) {
    }

    @Inject(method = "updateCameraAndRender", at = @At("HEAD"))
    private void ionclient$newFrame(float partialTicks, long nanoTime, CallbackInfo ci) {
        IonMenuBlur.newFrame();
    }

    /** The world's camera only: the hand is set up in {@code renderHand} and keeps its sway. */
    @Redirect(method = "setupCameraTransform",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/EntityRenderer;setupViewBobbing(F)V"))
    private void ionclient$minimalBobbing(EntityRenderer self, float partialTicks) {
        if (!IonVisuals.minimalBobbing()) {
            setupViewBobbing(partialTicks);
        }
    }

    /** The same method rolls the camera over when the player dies; that stays. */
    @Inject(method = "hurtCameraEffect", at = @At("HEAD"), cancellable = true)
    private void ionclient$damageTilt(float partialTicks, CallbackInfo ci) {
        if (IonVisuals.damageTilt()) {
            return;
        }
        Entity view = mc.getRenderViewEntity();
        if (!(view instanceof EntityLivingBase) || ((EntityLivingBase) view).getHealth() > 0.0F) {
            ci.cancel();
        }
    }

    /**
     * With Dynamic FOV off, speed, sprinting and flying no longer widen the view. The bow still
     * narrows it as it is drawn, by vanilla's own curve.
     */
    @Redirect(method = "updateFovModifierHand",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getFovModifier()F"))
    private float ionclient$dynamicFov(AbstractClientPlayer player) {
        if (IonVisuals.dynamicFov()) {
            return player.getFovModifier();
        }
        if (player.isUsingItem() && player.getItemInUse() != null && player.getItemInUse().getItem() == Items.bow) {
            float drawn = Math.min(player.getItemInUseDuration() / 20.0F, 1.0F);
            return 1.0F - drawn * drawn * 0.15F;
        }
        return 1.0F;
    }
}
