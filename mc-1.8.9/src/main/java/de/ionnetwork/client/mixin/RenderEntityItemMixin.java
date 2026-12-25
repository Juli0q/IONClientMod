package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.ItemPhysicsGame;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item Physics: dropped items lie on the ground in piles instead of floating and spinning. */
@Mixin(RenderEntityItem.class)
public abstract class RenderEntityItemMixin {

    /** The item being drawn our way, or null. */
    @Unique
    private EntityItem ionclient$item;

    @Unique
    private int ionclient$count;

    @Unique
    private int ionclient$copy;

    /** How many copies are drawn for a stack. */
    @Shadow
    protected abstract int func_177078_a(ItemStack stack);

    @Inject(method = "func_177077_a", at = @At("HEAD"), cancellable = true)
    private void ionclient$rest(EntityItem item, double x, double y, double z, float partialTicks, IBakedModel model,
                                CallbackInfoReturnable<Integer> cir) {
        ionclient$item = null;
        ItemStack stack = item.getEntityItem();
        if (stack.getItem() == null || !ItemPhysicsGame.applies(item)) {
            return;
        }
        ItemPhysicsGame.advance(item, model, partialTicks);
        ionclient$item = item;
        ionclient$count = func_177078_a(stack);
        ionclient$copy = 0;
        GlStateManager.translate((float) x, (float) y, (float) z);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        cir.setReturnValue(ionclient$count);
    }

    /** The game's own scattering of a stack's copies, which the pile replaces. */
    @Redirect(method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"))
    private void ionclient$noScatter(float x, float y, float z) {
        if (ionclient$item == null) {
            GlStateManager.translate(x, y, z);
        }
    }

    /** Asked once for every copy, right before it is scaled and drawn. */
    @Redirect(method = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/model/IBakedModel;isGui3d()Z"))
    private boolean ionclient$place(IBakedModel model) {
        if (ionclient$item != null) {
            ItemPhysicsGame.place(ionclient$item, model, ionclient$count, ionclient$copy++);
        }
        return model.isGui3d();
    }
}
