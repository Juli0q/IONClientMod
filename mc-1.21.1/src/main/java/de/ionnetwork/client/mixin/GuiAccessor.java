package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The action bar and the title as the HUD shows them, which a feedback comment can be about. */
@Mixin(Gui.class)
public interface GuiAccessor {

    @Accessor("overlayMessageString")
    Component ionclient$actionBar();

    @Accessor("overlayMessageTime")
    int ionclient$actionBarTicks();

    @Accessor("title")
    Component ionclient$title();

    @Accessor("subtitle")
    Component ionclient$subtitle();

    @Accessor("titleTime")
    int ionclient$titleTicks();
}
