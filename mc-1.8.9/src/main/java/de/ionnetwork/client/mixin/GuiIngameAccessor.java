package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.GuiIngame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What the HUD shows right now (action bar, title, subtitle), for a feedback comment's HUD picks. */
@Mixin(GuiIngame.class)
public interface GuiIngameAccessor {

    @Accessor("recordPlaying")
    String ionclient$actionBar();

    @Accessor("recordPlayingUpFor")
    int ionclient$actionBarTicks();

    @Accessor("displayedTitle")
    String ionclient$title();

    @Accessor("displayedSubTitle")
    String ionclient$subtitle();

    @Accessor("titlesTimer")
    int ionclient$titleTicks();
}
