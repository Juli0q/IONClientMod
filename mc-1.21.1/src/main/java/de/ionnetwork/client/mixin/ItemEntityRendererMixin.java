package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.ionnetwork.client.game.ItemPhysicsGame;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: dropped items lie on the ground in piles instead of floating and spinning. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin extends EntityRenderer<ItemEntity> {

    @Shadow
    @Final
    private ItemRenderer itemRenderer;

    protected ItemEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void ionclient$rest(ItemEntity item, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                                int light, CallbackInfo ci) {
        if (!ItemPhysicsGame.applies(item)) {
            return;
        }
        ItemStack stack = item.getItem();
        BakedModel model = ItemPhysicsGame.groundModel(stack, itemRenderer.getModel(stack, item.level(), null, item.getId()));
        boolean flat = ItemPhysicsGame.flat(stack, model);
        ItemPhysicsGame.advance(item, flat, partialTick);
        int count = ionclient$copies(stack.getCount());
        for (int i = 0; i < count; i++) {
            poseStack.pushPose();
            ItemPhysicsGame.place(poseStack, item, model, flat, count, i);
            itemRenderer.render(stack, ItemDisplayContext.GROUND, false, poseStack, buffers, light, OverlayTexture.NO_OVERLAY, model);
            poseStack.popPose();
        }
        // The name tag.
        super.render(item, yaw, partialTick, poseStack, buffers, light);
        ci.cancel();
    }

    /** As many as the game draws. */
    @Unique
    private static int ionclient$copies(int count) {
        return count <= 1 ? 1 : Math.min(5, (count - 1) / 16 + 2);
    }
}
