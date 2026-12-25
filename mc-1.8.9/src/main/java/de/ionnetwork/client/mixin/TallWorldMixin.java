package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.TallWorld;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the client's world go on below y 0 and above y 255 where the server's does; see {@link TallWorld}. */
@Mixin(World.class)
public abstract class TallWorldMixin implements TallWorld.WorldHook {

    @Shadow
    @Final
    public boolean isRemote;

    @Shadow
    private int skylightSubtracted;

    @Shadow
    public abstract Chunk getChunkFromBlockCoords(BlockPos pos);

    @Shadow
    public abstract boolean isBlockLoaded(BlockPos pos);

    @Unique
    private boolean ionclient$tall(BlockPos pos) {
        return isRemote && TallWorld.contains(pos.getY());
    }

    @Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallIsValid(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (ionclient$tall(pos)) {
            cir.setReturnValue(pos.getX() >= -30000000 && pos.getZ() >= -30000000 && pos.getX() < 30000000 && pos.getZ() < 30000000);
        }
    }

    /** The heights are only checked for touching the world, so moving them into it is enough. */
    @ModifyVariable(method = "isAreaLoaded(IIIIIIZ)Z", at = @At("HEAD"), ordinal = 4, argsOnly = true)
    private int ionclient$tallAreaTop(int yEnd) {
        return isRemote && TallWorld.contains(yEnd) ? Math.max(yEnd, 0) : yEnd;
    }

    @ModifyVariable(method = "isAreaLoaded(IIIIIIZ)Z", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private int ionclient$tallAreaBottom(int yStart) {
        return isRemote && TallWorld.contains(yStart) ? Math.min(yStart, 255) : yStart;
    }

    @Inject(method = "getLightFor", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallLight(EnumSkyBlock type, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (ionclient$tall(pos)) {
            cir.setReturnValue(ionclient$lightAt(type, pos));
        }
    }

    @Inject(method = "getLightFromNeighborsFor", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallLightAround(EnumSkyBlock type, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (!ionclient$tall(pos)) {
            return;
        }
        int light = ionclient$lightAt(type, pos);
        World world = (World) (Object) this;
        if (isBlockLoaded(pos) && world.getBlockState(pos).getBlock().getUseNeighborBrightness()) {
            light = 0;
            for (EnumFacing side : EnumFacing.values()) {
                if (side != EnumFacing.DOWN) {
                    light = Math.max(light, world.getLightFor(type, pos.offset(side)));
                }
            }
        }
        cir.setReturnValue(light);
    }

    @Unique
    private int ionclient$lightAt(EnumSkyBlock type, BlockPos pos) {
        return isBlockLoaded(pos) ? getChunkFromBlockCoords(pos).getLightFor(type, pos) : type.defaultLightValue;
    }

    @Inject(method = "getLight(Lnet/minecraft/util/BlockPos;)I", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallBrightness(BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (ionclient$tall(pos)) {
            cir.setReturnValue(getChunkFromBlockCoords(pos).getLightSubtracted(pos, 0));
        }
    }

    @Inject(method = "getLight(Lnet/minecraft/util/BlockPos;Z)I", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallBrightnessAround(BlockPos pos, boolean checkNeighbors, CallbackInfoReturnable<Integer> cir) {
        if (ionclient$tall(pos)) {
            cir.setReturnValue(getChunkFromBlockCoords(pos).getLightSubtracted(pos, skylightSubtracted));
        }
    }

    /** The server's light stands. */
    @Inject(method = "checkLightFor", at = @At("HEAD"), cancellable = true)
    private void ionclient$keepTallLight(EnumSkyBlock type, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (ionclient$tall(pos)) {
            cir.setReturnValue(false);
        }
    }

    /**
     * Below this 1.8 paints the lower half of the sky black. At HEAD, since vanilla's own answer is never
     * below 0: at RETURN of a method that returns a double, Mixin 0.7 writes code Java refuses to load.
     */
    @Inject(method = "getHorizon", at = @At("HEAD"), cancellable = true)
    private void ionclient$tallHorizon(CallbackInfoReturnable<Double> cir) {
        if (isRemote && TallWorld.minSection() < 0) {
            cir.setReturnValue((double) (TallWorld.minSection() << 4));
        }
    }
}
