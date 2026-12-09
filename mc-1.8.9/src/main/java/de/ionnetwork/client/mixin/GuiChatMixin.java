package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSteamKeyboard;
import de.ionnetwork.client.commands.ChatSuggestions;
import de.ionnetwork.client.commands.IonCommands;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;

/**
 * The chat screen's additions:
 * <ul>
 * <li>The 1.13+ command line ({@link ChatSuggestions}), which takes over Tab from 1.8's player-name
 *     cycling and gets 1.8's tab completion answers.</li>
 * <li>The longer chat messages the server accepts ({@link IonCommands#maxChatLength()}); 100
 *     characters, as in vanilla, unless the current server said otherwise.</li>
 * <li>Keeping the input above Steam's docked on-screen keyboard: while it covers the bottom of the
 *     screen (see {@link IonSteamKeyboard#chatLift}), the chat screen is drawn that much higher and the
 *     mouse is moved down by the same amount, so hovering and clicking still hit what is drawn under
 *     the pointer. The messages above it are drawn by the HUD and moved in {@code IonClientForge}.</li>
 * </ul>
 */
@Mixin(GuiChat.class)
public abstract class GuiChatMixin extends GuiScreen {

    @Shadow
    protected GuiTextField inputField;

    @Unique
    private ChatSuggestions ionclient$suggestions;

    /** Also applies to text the screen opens with, which a chat click can make longer than 100. */
    @ModifyConstant(method = "initGui", constant = @Constant(intValue = 100))
    private int ionclient$chatLength(int vanilla) {
        return IonCommands.maxChatLength();
    }

    @Inject(method = "initGui", at = @At("TAIL"))
    private void ionclient$bindSuggestions(CallbackInfo ci) {
        if (ionclient$suggestions == null) {
            ionclient$suggestions = new ChatSuggestions(mc, this);
        }
        ionclient$suggestions.bind(inputField);
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void ionclient$liftAboveKeyboard(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, -IonSteamKeyboard.chatLift(height), 0.0F);
    }

    @ModifyVariable(method = {"drawScreen", "mouseClicked"}, at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int ionclient$liftMouse(int mouseY) {
        return mouseY + IonSteamKeyboard.chatLift(height);
    }

    /** Before the input is drawn, so its colours match what is in it. */
    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void ionclient$pollSuggestions(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (ionclient$suggestions != null) {
            ionclient$suggestions.poll();
        }
    }

    @Inject(method = "drawScreen", at = @At("RETURN"))
    private void ionclient$endLift(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (ionclient$suggestions != null) {
            String tooltip = ionclient$suggestions.render(mouseX, mouseY);
            if (tooltip != null) {
                drawHoveringText(Collections.singletonList(tooltip), mouseX, mouseY);
            }
        }
        GlStateManager.popMatrix();
    }

    /** The message under the pointer is looked up from the raw mouse position, in window pixels from the bottom. */
    @ModifyArg(method = {"drawScreen", "mouseClicked"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiNewChat;getChatComponent(II)Lnet/minecraft/util/IChatComponent;"), index = 1)
    private int ionclient$liftRawMouse(int rawY) {
        return rawY - IonSteamKeyboard.chatLift(height) * new ScaledResolution(mc).getScaleFactor();
    }

    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void ionclient$suggestionKeys(char typedChar, int keyCode, CallbackInfo ci) {
        if (ionclient$suggestions != null && ionclient$suggestions.keyPressed(keyCode)) {
            ci.cancel();
        }
    }

    @Inject(method = "keyTyped", at = @At("TAIL"))
    private void ionclient$afterKey(char typedChar, int keyCode, CallbackInfo ci) {
        if (ionclient$suggestions != null && mc.currentScreen == (Object) this) {
            ionclient$suggestions.poll();
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void ionclient$clickSuggestion(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (mouseButton == 0 && ionclient$suggestions != null && ionclient$suggestions.mouseClicked(mouseX, mouseY)) {
            ci.cancel();
        }
    }

    @Inject(method = "handleMouseInput", at = @At("HEAD"), cancellable = true)
    private void ionclient$scrollSuggestions(CallbackInfo ci) {
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || ionclient$suggestions == null) {
            return;
        }
        int x = Mouse.getEventX() * width / mc.displayWidth;
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1 + IonSteamKeyboard.chatLift(height);
        if (ionclient$suggestions.mouseScrolled(x, y, wheel)) {
            ci.cancel();
        }
    }

    /** 1.8's tab completion answers go to the suggestion list. */
    @Inject(method = "onAutocompleteResponse", at = @At("HEAD"), cancellable = true)
    private void ionclient$legacyCompletion(String[] matches, CallbackInfo ci) {
        if (ionclient$suggestions != null) {
            ionclient$suggestions.onLegacyResponse(matches);
            ci.cancel();
        }
    }
}
