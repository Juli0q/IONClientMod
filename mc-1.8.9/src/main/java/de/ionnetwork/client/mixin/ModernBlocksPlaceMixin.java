package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernPlacing;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A block the player places is the modern one at once; see {@link ModernPlacing}. */
@Mixin(PlayerControllerMP.class)
public abstract class ModernBlocksPlaceMixin {

    @Inject(method = "onPlayerRightClick", at = @At("HEAD"))
    private void ionclient$beforeClick(EntityPlayerSP player, WorldClient world, ItemStack held, BlockPos pos, EnumFacing side,
                                       Vec3 hit, CallbackInfoReturnable<Boolean> cir) {
        ModernPlacing.beforeClick(world, held, pos);
    }

    @Inject(method = "onPlayerRightClick", at = @At("RETURN"))
    private void ionclient$afterClick(EntityPlayerSP player, WorldClient world, ItemStack held, BlockPos pos, EnumFacing side,
                                      Vec3 hit, CallbackInfoReturnable<Boolean> cir) {
        ModernPlacing.afterClick(player, world, held, side);
    }
}
