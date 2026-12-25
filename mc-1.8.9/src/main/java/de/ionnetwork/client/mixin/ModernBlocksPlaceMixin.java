package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernItems;
import de.ionnetwork.client.blocks.ModernPlacing;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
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

    /** Buckets of fish and the like stand in as water buckets, but the server does not pour them out. */
    @Redirect(method = "sendUseItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;useItemRightClick(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack ionclient$keepBucket(ItemStack held, World world, EntityPlayer player) {
        return held.getItem() instanceof ItemBucket && ModernItems.nameOf(held) != null ? held : held.useItemRightClick(world, player);
    }
}
