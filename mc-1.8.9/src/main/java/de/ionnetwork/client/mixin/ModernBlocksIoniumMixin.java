package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.block.state.IBlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same as {@link ModernBlocksRenderCacheMixin} for Ionium, which copies the world its own way. */
@Pseudo
@Mixin(targets = "org.taumc.celeritas.impl.world.WorldSlice", remap = false)
public abstract class ModernBlocksIoniumMixin {

    @Inject(method = "getBlockState(III)Lnet/minecraft/block/state/IBlockState;", at = @At("RETURN"), cancellable = true, remap = false)
    private void ionclient$modernBlock(int x, int y, int z, CallbackInfoReturnable<IBlockState> cir) {
        IBlockState raw = cir.getReturnValue();
        IBlockState shown = ModernOverlay.swap(raw, x, y, z);
        if (shown != raw) {
            cir.setReturnValue(shown);
        }
    }
}
