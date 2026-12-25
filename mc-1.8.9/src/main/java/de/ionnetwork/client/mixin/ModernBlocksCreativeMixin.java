package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonBlocks;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the server which modern block an item from the creative inventory stands for. */
@Mixin(PlayerControllerMP.class)
public abstract class ModernBlocksCreativeMixin {

    @Shadow
    private WorldSettings.GameType currentGameType;

    @Inject(method = "sendSlotPacket", at = @At("HEAD"))
    private void ionclient$nameItem(ItemStack stack, int slot, CallbackInfo ci) {
        if (currentGameType.isCreative()) {
            IonBlocks.announceItem(stack, slot);
        }
    }

    @Inject(method = "sendPacketDropItem", at = @At("HEAD"))
    private void ionclient$nameDroppedItem(ItemStack stack, CallbackInfo ci) {
        if (currentGameType.isCreative()) {
            IonBlocks.announceItem(stack, -1);
        }
    }
}
