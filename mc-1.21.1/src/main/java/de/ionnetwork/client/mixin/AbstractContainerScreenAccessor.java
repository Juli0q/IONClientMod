package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The slot under the mouse and where the container is drawn, for picking and marking slots. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

    @Accessor("hoveredSlot")
    Slot ionclient$hoveredSlot();

    @Accessor("leftPos")
    int ionclient$left();

    @Accessor("topPos")
    int ionclient$top();
}
