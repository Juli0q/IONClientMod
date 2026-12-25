package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernItems;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Leaves and grasses in the inventory have their own colour, not the stand-in's. */
@Mixin(RenderItem.class)
public abstract class ModernBlocksItemTintMixin {

    @Redirect(method = "renderQuads", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/Item;getColorFromItemStack(Lnet/minecraft/item/ItemStack;I)I"))
    private int ionclient$modernTint(Item item, ItemStack stack, int index) {
        return ModernItems.tintOf(stack, index, item.getColorFromItemStack(stack, index));
    }
}
