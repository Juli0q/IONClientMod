package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** The feedback picker reads a screen's buttons and the pause menu gets its Feedback button. */
@Mixin(GuiScreen.class)
public interface GuiScreenAccessor {

    @Accessor("buttonList")
    List<GuiButton> ionclient$buttons();
}
