package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * OptiFine builds chunks from a plain chunk cache; Minecraft's own renderer has a subclass that
 * looks blocks up itself ({@link ModernBlocksRenderCacheMixin}). A singleplayer server uses this
 * class too, for its own world, which is left alone.
 */
@Mixin(ChunkCache.class)
public abstract class ModernBlocksChunkCacheMixin {

    @Shadow
    protected World worldObj;

    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void ionclient$modernBlock(BlockPos pos, CallbackInfoReturnable<IBlockState> cir) {
        if (worldObj == Minecraft.getMinecraft().theWorld) {
            IBlockState raw = cir.getReturnValue();
            IBlockState shown = ModernOverlay.swap(raw, pos.getX(), pos.getY(), pos.getZ());
            if (shown != raw) {
                cir.setReturnValue(shown);
            }
        }
    }
}
