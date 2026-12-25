package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.RegionRenderCache;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The chunk renderer sees the modern blocks where the world holds their 1.8 stand-ins. */
@Mixin(RegionRenderCache.class)
public abstract class ModernBlocksRenderCacheMixin {

    @Inject(method = "getBlockStateRaw", at = @At("RETURN"), cancellable = true)
    private void ionclient$modernBlock(BlockPos pos, CallbackInfoReturnable<IBlockState> cir) {
        IBlockState raw = cir.getReturnValue();
        IBlockState shown = ModernOverlay.swap(raw, pos.getX(), pos.getY(), pos.getZ());
        if (shown != raw) {
            cir.setReturnValue(shown);
        }
    }
}
