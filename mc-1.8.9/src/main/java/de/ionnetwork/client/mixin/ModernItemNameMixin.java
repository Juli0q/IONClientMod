package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernItems;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "Cherry Planks" instead of ViaVersion's "1.19.4 Cherry Planks". */
@Mixin(ItemStack.class)
public abstract class ModernItemNameMixin {

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void ionclient$vanillaName(CallbackInfoReturnable<String> cir) {
        String name = ModernItems.vanillaName((ItemStack) (Object) this, cir.getReturnValue());
        if (name != null) {
            cir.setReturnValue(name);
        }
    }
}
