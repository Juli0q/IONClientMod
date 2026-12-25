package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlockModels;
import de.ionnetwork.client.blocks.ModernBlockState;
import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The chests, spawners and so on that stand in for modern blocks are not drawn; signs still have their text to write. */
@Mixin(TileEntityRendererDispatcher.class)
public abstract class ModernBlocksTileEntityMixin {

    @Inject(method = "renderTileEntityAt(Lnet/minecraft/tileentity/TileEntity;DDDFI)V", at = @At("HEAD"), cancellable = true)
    private void ionclient$hideStandIn(TileEntity tile, double x, double y, double z, float partialTicks, int damage, CallbackInfo ci) {
        ModernBlockState shown = tile.hasWorldObj() ? ModernOverlay.at(tile.getWorld(), tile.getPos()) : null;
        if (shown != null && !ModernBlockModels.isSign(shown)) {
            ci.cancel();
        }
    }
}
