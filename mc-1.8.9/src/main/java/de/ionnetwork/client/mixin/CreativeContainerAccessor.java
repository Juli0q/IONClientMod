package de.ionnetwork.client.mixin;

import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** What the creative inventory lists, and which part of it; its container class is not visible from outside. */
@Mixin(targets = "net.minecraft.client.gui.inventory.GuiContainerCreative$ContainerCreative")
public interface CreativeContainerAccessor {

    @Accessor("itemList")
    List<ItemStack> ionclient$items();

    @Invoker("scrollTo")
    void ionclient$scrollTo(float scroll);
}
