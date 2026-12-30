package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlockState;
import de.ionnetwork.client.blocks.ModernOverlay;
import de.ionnetwork.client.blocks.ModernPlacing;
import de.ionnetwork.client.blocks.ModernSounds;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** An unloaded chunk takes its modern blocks with it. */
@Mixin(WorldClient.class)
public abstract class ModernBlocksWorldMixin {

    @Inject(method = "invalidateRegionAndSetBlock", at = @At("HEAD"))
    private void ionclient$rememberReplacedBlock(BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        ModernSounds.replacing((WorldClient) (Object) this, pos, state);
    }

    @Inject(method = "invalidateRegionAndSetBlock", at = @At("RETURN"))
    private void ionclient$keepPlacedBlock(BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        ModernPlacing.serverSet((World) (Object) this, pos, state);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void ionclient$tickPlacedBlocks(CallbackInfo ci) {
        ModernPlacing.tick((World) (Object) this);
        ModernSounds.tick((WorldClient) (Object) this);
    }

    @Inject(method = "doPreChunk", at = @At("HEAD"))
    private void ionclient$forgetModernBlocks(int chunkX, int chunkZ, boolean load, CallbackInfo ci) {
        if (!load) {
            ModernOverlay.forgetChunk(chunkX, chunkZ);
        }
    }

    /** Torches keep their flame; anything else a stand-in gives off is not the modern block's. */
    @Redirect(method = "doVoidFogParticles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/Block;randomDisplayTick(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V"))
    private void ionclient$ownParticles(Block block, World world, BlockPos pos, IBlockState state, Random random) {
        ModernBlockState shown = ModernOverlay.at(world, pos);
        if (shown == null || shown.blockName().endsWith("torch")) {
            block.randomDisplayTick(world, pos, state, random);
        }
    }
}
