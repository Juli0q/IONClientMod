package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Minimal Bobbing ({@link IonVisuals}): View Bobbing no longer sways the world. The hand is set
 * up in {@code renderItemInHand} and keeps its sway.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererVisualsMixin {

    @Shadow
    private void bobView(PoseStack poseStack, float partialTicks) {
    }

    @Redirect(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), require = 0)
    private void ionclient$minimalBobbing(GameRenderer self, PoseStack poseStack, float partialTicks) {
        if (!IonVisuals.minimalBobbing()) {
            bobView(poseStack, partialTicks);
        }
    }
}
