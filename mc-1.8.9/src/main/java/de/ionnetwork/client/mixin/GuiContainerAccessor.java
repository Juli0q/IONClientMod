package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The feedback picker reads the hovered slot and where the container is drawn. */
@Mixin(GuiContainer.class)
public interface GuiContainerAccessor {

    @Accessor("theSlot")
    Slot ionclient$hoveredSlot();

    @Accessor("guiLeft")
    int ionclient$left();

    @Accessor("guiTop")
    int ionclient$top();
}
