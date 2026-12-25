package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlockState;
import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Breaking a modern block throws bits of that block. */
@Mixin(EffectRenderer.class)
public abstract class ModernBlocksParticlesMixin {

    @Shadow
    protected World worldObj;

    @Inject(method = "addBlockDestroyEffects", at = @At("HEAD"), cancellable = true)
    private void ionclient$modernBreak(BlockPos pos, IBlockState state, CallbackInfo ci) {
        ModernBlockState shown = state instanceof ModernBlockState ? null : ModernOverlay.at(worldObj, pos);
        if (shown != null && shown.standIn.getBlock() == state.getBlock()) {
            addBlockDestroyEffects(pos, shown);
            ci.cancel();
        }
    }

    @Redirect(method = "addBlockHitEffects(Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/EnumFacing;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState ionclient$modernHit(World world, BlockPos pos) {
        ModernBlockState shown = ModernOverlay.at(world, pos);
        return shown != null ? shown : world.getBlockState(pos);
    }

    @Shadow
    public abstract void addBlockDestroyEffects(BlockPos pos, IBlockState state);
}
