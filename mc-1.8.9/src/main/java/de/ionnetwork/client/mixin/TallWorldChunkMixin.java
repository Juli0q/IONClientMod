package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.TallChunk;
import de.ionnetwork.client.blocks.TallWorld;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Answers for the heights the section array of a chunk does not cover; see {@link TallWorld}. */
@Mixin(Chunk.class)
public abstract class TallWorldChunkMixin implements TallChunk {

    @Unique
    private ExtendedBlockStorage[] ionclient$tall;

    @Override
    public ExtendedBlockStorage[] ionclient$tallSections() {
        return ionclient$tall;
    }

    @Override
    public void ionclient$tallSections(ExtendedBlockStorage[] sections) {
        ionclient$tall = sections;
    }

    /** The server sends them again right after the chunk. */
    @Inject(method = "fillChunk", at = @At("HEAD"))
    private void ionclient$forgetTallSections(byte[] data, int sections, boolean wholeChunk, CallbackInfo ci) {
        if (wholeChunk) {
            ionclient$tall = null;
        }
    }

    @Inject(method = "getBlock0", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallBlock(int x, int y, int z, CallbackInfoReturnable<Block> cir) {
        if (ionclient$tall != null && TallWorld.outsideVanilla(y)) {
            cir.setReturnValue(TallWorld.state((Chunk) (Object) this, x, y, z).getBlock());
        }
    }

    @Inject(method = "getBlockState(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallState(BlockPos pos, CallbackInfoReturnable<IBlockState> cir) {
        if (ionclient$tall != null && TallWorld.outsideVanilla(pos.getY())) {
            cir.setReturnValue(TallWorld.state((Chunk) (Object) this, pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    @Inject(method = "getBlockMetadata(III)I", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallMetadata(int x, int y, int z, CallbackInfoReturnable<Integer> cir) {
        if (TallWorld.outsideVanilla(y)) {
            IBlockState state = TallWorld.state((Chunk) (Object) this, x, y, z);
            cir.setReturnValue(state.getBlock().getMetaFromState(state));
        }
    }

    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void ionclient$setTallState(BlockPos pos, IBlockState state, CallbackInfoReturnable<IBlockState> cir) {
        if (TallWorld.outsideVanilla(pos.getY())) {
            cir.setReturnValue(TallWorld.set((Chunk) (Object) this, pos, state));
        }
    }

    @Inject(method = "getLightFor", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallLight(EnumSkyBlock type, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (TallWorld.outsideVanilla(pos.getY())) {
            cir.setReturnValue(TallWorld.light((Chunk) (Object) this, type, pos));
        }
    }

    /** Light the game spreads over y 0 or 255 stops there: the other side is the server's. */
    @Inject(method = "setLightFor", at = @At("HEAD"), cancellable = true)
    private void ionclient$keepTallLight(EnumSkyBlock type, BlockPos pos, int value, CallbackInfo ci) {
        if (TallWorld.outsideVanilla(pos.getY())) {
            ci.cancel();
        }
    }

    @Inject(method = "getLightSubtracted", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallBrightness(BlockPos pos, int amount, CallbackInfoReturnable<Integer> cir) {
        if (TallWorld.outsideVanilla(pos.getY())) {
            Chunk chunk = (Chunk) (Object) this;
            cir.setReturnValue(Math.max(TallWorld.light(chunk, EnumSkyBlock.SKY, pos) - amount, TallWorld.light(chunk, EnumSkyBlock.BLOCK, pos)));
        }
    }
}
