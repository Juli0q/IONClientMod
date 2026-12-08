package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The tab list's header and footer go into a feedback comment's telemetry. */
@Mixin(GuiPlayerTabOverlay.class)
public interface GuiPlayerTabOverlayAccessor {

    @Accessor("header")
    IChatComponent ionclient$header();

    @Accessor("footer")
    IChatComponent ionclient$footer();
}
