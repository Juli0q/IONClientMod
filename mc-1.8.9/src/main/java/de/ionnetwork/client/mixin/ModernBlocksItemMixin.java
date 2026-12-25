package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernItems;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Items that stand for a modern block look like it. */
@Mixin(ItemModelMesher.class)
public abstract class ModernBlocksItemMixin {

    @Inject(method = "getItemModel(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/client/resources/model/IBakedModel;",
            at = @At("HEAD"), cancellable = true)
    private void ionclient$modernItem(ItemStack stack, CallbackInfoReturnable<IBakedModel> cir) {
        IBakedModel model = ModernItems.modelOf(stack);
        if (model != null) {
            cir.setReturnValue(model);
        }
    }
}
