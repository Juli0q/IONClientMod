package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.BlockView;
import de.ionnetwork.client.blocks.ModernBlockState;
import de.ionnetwork.client.blocks.ModernItems;
import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pick block on a modern block gives that block, where the server takes modern items. */
@Mixin(Minecraft.class)
public abstract class ModernBlocksPickMixin {

    @Shadow
    public MovingObjectPosition objectMouseOver;

    @Shadow
    public EntityPlayerSP thePlayer;

    @Shadow
    public WorldClient theWorld;

    @Shadow
    public PlayerControllerMP playerController;

    @Inject(method = "middleClickMouse", at = @At("HEAD"), cancellable = true)
    private void ionclient$pickModernBlock(CallbackInfo ci) {
        if (objectMouseOver == null || objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
                || !thePlayer.capabilities.isCreativeMode || !BlockView.offersItems()) {
            return;
        }
        ModernBlockState shown = ModernOverlay.at(theWorld, objectMouseOver.getBlockPos());
        ItemStack picked = shown == null ? null : ModernItems.ofBlock(shown);
        if (picked == null) {
            return;
        }
        InventoryPlayer inventory = thePlayer.inventory;
        String name = ModernItems.nameOf(picked);
        for (int slot = 0; slot < InventoryPlayer.getHotbarSize(); slot++) {
            if (name.equals(ModernItems.nameOf(inventory.mainInventory[slot]))) {
                inventory.currentItem = slot;
                ci.cancel();
                return;
            }
        }
        if (inventory.mainInventory[inventory.currentItem] != null) {
            for (int slot = 0; slot < InventoryPlayer.getHotbarSize(); slot++) {
                if (inventory.mainInventory[slot] == null) {
                    inventory.currentItem = slot;
                    break;
                }
            }
        }
        inventory.mainInventory[inventory.currentItem] = picked;
        playerController.sendSlotPacket(picked, 36 + inventory.currentItem);
        ci.cancel();
    }
}
