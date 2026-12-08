package de.ionnetwork.client.mixin;

import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** The chat's drawn lines and its own hit test, to find the message under the mouse when picking. */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {

    @Accessor("allMessages")
    List<GuiMessage> ionclient$allMessages();

    @Accessor("trimmedMessages")
    List<GuiMessage.Line> ionclient$trimmedMessages();

    @Invoker("screenToChatX")
    double ionclient$screenToChatX(double x);

    @Invoker("screenToChatY")
    double ionclient$screenToChatY(double y);

    @Invoker("getMessageLineIndexAt")
    int ionclient$lineIndexAt(double chatX, double chatY);
}
