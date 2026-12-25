package de.ionnetwork.client.mixin;

import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** The feedback picker finds the chat line under the mouse the way vanilla finds a click event. */
@Mixin(GuiNewChat.class)
public interface GuiNewChatAccessor {

    @Accessor("drawnChatLines")
    List<ChatLine> ionclient$drawnLines();

    /** The messages themselves, unwrapped, newest first: what a right click copies. */
    @Accessor("chatLines")
    List<ChatLine> ionclient$messages();

    @Accessor("scrollPos")
    int ionclient$scrollPos();
}
