package de.ionnetwork.client.mixin;

import de.ionnetwork.client.chat.IonChat;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.IChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every message on its way into the chat gets the chat additions that are on ({@link IonChat}):
 * the time in front, the player's name in yellow, and for a message repeated in a row the id of
 * its earlier copy, so vanilla's own line replacement shows it once, with a count.
 */
@Mixin(GuiNewChat.class)
public abstract class GuiNewChatMixin {

    @Shadow
    public abstract void printChatMessageWithOptionalDeletion(IChatComponent chatComponent, int chatLineId);

    @Inject(method = "printChatMessage", at = @At("HEAD"), cancellable = true)
    private void ionclient$chatAdditions(IChatComponent chatComponent, CallbackInfo ci) {
        IonChat.Line line = IonChat.incoming(chatComponent);
        if (line != null) {
            printChatMessageWithOptionalDeletion(line.message, line.id);
            ci.cancel();
        }
    }
}
