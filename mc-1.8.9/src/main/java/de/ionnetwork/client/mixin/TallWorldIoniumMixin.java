package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.TallWorld;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives Ionium the sections outside 1.8's height to draw; its {@code ExtraSections} is there for this. */
@Pseudo
@Mixin(targets = "org.taumc.celeritas.api.ExtraSections", remap = false)
public abstract class TallWorldIoniumMixin {

    @Inject(method = "isProvided", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ionclient$provide(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Inject(method = "minSection", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ionclient$minSection(World world, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(TallWorld.minSection());
    }

    @Inject(method = "maxSection", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ionclient$maxSection(World world, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(TallWorld.maxSection());
    }

    @Inject(method = "outside", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ionclient$outside(Chunk chunk, int y, CallbackInfoReturnable<ExtendedBlockStorage> cir) {
        cir.setReturnValue(TallWorld.section(chunk, y));
    }
}
