package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A chunk sent anew starts without modern blocks; the server names them again right after it. */
@Mixin(Chunk.class)
public abstract class ModernBlocksChunkMixin {

    @Shadow
    @Final
    public int xPosition;

    @Shadow
    @Final
    public int zPosition;

    @Inject(method = "fillChunk", at = @At("HEAD"))
    private void ionclient$forgetModernBlocks(byte[] data, int sections, boolean wholeChunk, CallbackInfo ci) {
        if (wholeChunk) {
            ModernOverlay.forgetChunk(xPosition, zPosition);
        }
    }
}
