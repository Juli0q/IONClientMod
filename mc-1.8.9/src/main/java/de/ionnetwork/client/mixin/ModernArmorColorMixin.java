package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernItems;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The turtle shell stands in as a leather cap, which would be dyed brown and get leather's seams. */
@Mixin(ItemArmor.class)
public abstract class ModernArmorColorMixin {

    @Inject(method = "getColor", at = @At("HEAD"), cancellable = true)
    private void ionclient$notDyed(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (ModernItems.armorTexture(stack) != null) {
            cir.setReturnValue(-1);
        }
    }
}
