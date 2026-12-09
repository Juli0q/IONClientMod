package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSteamKeyboard;
import de.ionnetwork.client.commands.IonTextField;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Opens Steam's on-screen keyboard when the player clicks into a text field (see {@link IonSteamKeyboard}),
 * and lets the chat box colour its text (see {@link IonTextField}).
 */
@Mixin(GuiTextField.class)
public abstract class GuiTextFieldMixin implements IonTextField {

    @Shadow
    public int xPosition;
    @Shadow
    public int yPosition;
    @Shadow
    @Final
    private int width;
    @Shadow
    @Final
    private int height;
    @Shadow
    private boolean isFocused;
    @Shadow
    private boolean isEnabled;
    @Shadow
    private boolean visible;
    @Shadow
    private int lineScrollOffset;
    @Shadow
    private int cursorPosition;

    @Unique
    private IonTextField.Formatter ionclient$formatter;

    @Override
    public void ionclient$setFormatter(IonTextField.Formatter formatter) {
        ionclient$formatter = formatter;
    }

    @Override
    public int ionclient$scrollOffset() {
        return lineScrollOffset;
    }

    /** The text before the cursor, or all of it when the cursor is out of view: it starts at the scroll offset. */
    @ModifyArg(method = "drawTextBox", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"), index = 0)
    private String ionclient$formatBeforeCursor(String piece) {
        return ionclient$formatter == null ? piece : ionclient$formatter.format(piece, lineScrollOffset);
    }

    /** The text after the cursor. */
    @ModifyArg(method = "drawTextBox", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"), index = 0)
    private String ionclient$formatAfterCursor(String piece) {
        return ionclient$formatter == null ? piece : ionclient$formatter.format(piece, cursorPosition);
    }

    @Inject(method = "mouseClicked", at = @At("TAIL"))
    private void ionclient$openSteamKeyboard(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        boolean inside = mouseX >= xPosition && mouseX < xPosition + width && mouseY >= yPosition && mouseY < yPosition + height;
        if (inside && isFocused && isEnabled && visible) {
            IonSteamKeyboard.open();
        }
    }
}
