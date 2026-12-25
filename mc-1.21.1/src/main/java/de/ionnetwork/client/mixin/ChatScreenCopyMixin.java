package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.chat.IonChat;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A right click on a chat message copies its text; the action bar says so. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenCopyMixin {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ionclient$copyMessage(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button == 1 && IonSettings.chatCopy() && IonChat.copyUnderMouse((Screen) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
