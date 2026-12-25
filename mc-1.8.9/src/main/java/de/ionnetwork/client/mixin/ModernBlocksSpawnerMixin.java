package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copper grates have the mob spawner for a stand-in, whose flames would show through them. */
@Mixin(TileEntityMobSpawner.class)
public abstract class ModernBlocksSpawnerMixin extends TileEntity {

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void ionclient$noFlames(CallbackInfo ci) {
        if (ModernOverlay.at(worldObj, pos) != null) {
            ci.cancel();
        }
    }
}
