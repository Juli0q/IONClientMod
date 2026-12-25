package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.chat.IonChat;
import de.ionnetwork.client.chat.IonChatRules;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A right click on a chat message copies its text; the action bar says so. */
@Mixin(GuiChat.class)
public abstract class GuiChatCopyMixin extends GuiScreen {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ionclient$copyMessage(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (mouseButton != 1 || !IonSettings.chatCopy()) {
            return;
        }
        String text = IonChat.messageUnderMouse(height);
        if (text != null && !text.isEmpty()) {
            setClipboardString(text);
            mc.ingameGUI.setRecordPlaying(IonChatRules.COPIED, false);
            ci.cancel();
        }
    }
}
