package de.ionnetwork.client.mixin;

import de.ionnetwork.client.chat.IonChat;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes what the player sends to chat, so the server's echo of it does not count as a name mention. */
@Mixin(EntityPlayerSP.class)
public abstract class EntityPlayerSPMixin {

    @Inject(method = "sendChatMessage", at = @At("HEAD"))
    private void ionclient$noteSent(String message, CallbackInfo ci) {
        IonChat.sent(message);
    }
}
