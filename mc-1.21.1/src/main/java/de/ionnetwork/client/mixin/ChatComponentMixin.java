package de.ionnetwork.client.mixin;

import de.ionnetwork.client.chat.IonChat;
import de.ionnetwork.client.feedback.FeedbackClient;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Every chat message on its way in: kept for the chat log a feedback comment carries, and given
 * a " ✎#id" when it has open feedback (hovering the mark shows the comments). Then the chat
 * additions that are on ({@link IonChat}): the time in front, the player's name in yellow, and a
 * repeated message shown once with a count.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {

    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true)
    private Component ionclient$feedback(Component message) {
        return IonChat.incoming((ChatComponent) (Object) this, FeedbackClient.onChat(message));
    }
}
