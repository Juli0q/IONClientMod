package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonRgbText;
import de.ionnetwork.client.text.IonRgbStyle;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives a chat style an RGB colour (see {@link IonRgbStyle}). The game turns a component into the
 * string its font draws by writing each style's codes before its text; a style whose colour is RGB
 * writes {@link IonRgbText}'s code there instead of the nearest of the sixteen.
 */
@Mixin(ChatStyle.class)
public abstract class ChatStyleMixin implements IonRgbStyle {

    @Shadow
    private ChatStyle parentStyle;
    @Shadow
    private EnumChatFormatting color;

    @Shadow
    public abstract boolean isEmpty();

    @Unique
    private Integer ionclient$rgb;

    @Override
    public Integer ionclient$ownRgb() {
        return ionclient$rgb;
    }

    @Override
    public void ionclient$rgb(Integer rgb) {
        ionclient$rgb = rgb;
    }

    @Override
    public Integer ionclient$rgbInForce() {
        if (color != null) {
            return ionclient$rgb;
        }
        return parentStyle instanceof IonRgbStyle ? ((IonRgbStyle) parentStyle).ionclient$rgbInForce() : null;
    }

    /** Whoever sets one of the sixteen means that colour. */
    @Inject(method = "setColor", at = @At("HEAD"))
    private void ionclient$forgetRgb(EnumChatFormatting color, CallbackInfoReturnable<ChatStyle> cir) {
        ionclient$rgb = null;
    }

    @Inject(method = "getFormattingCode", at = @At("RETURN"), cancellable = true)
    private void ionclient$rgbCode(CallbackInfoReturnable<String> cir) {
        if (isEmpty()) {
            return; // the parent's codes, which the parent has already seen to
        }
        Integer rgb = ionclient$rgbInForce();
        String codes = cir.getReturnValue();
        if (rgb == null || codes == null || codes.length() < 2) {
            return;
        }
        // With a colour in force the codes open with its two characters.
        cir.setReturnValue(IonRgbText.code(rgb) + codes.substring(2));
    }

    @Inject(method = "createShallowCopy", at = @At("RETURN"))
    private void ionclient$copyRgb(CallbackInfoReturnable<ChatStyle> cir) {
        if (ionclient$rgb != null && cir.getReturnValue() instanceof IonRgbStyle) {
            ((IonRgbStyle) cir.getReturnValue()).ionclient$rgb(ionclient$rgb);
        }
    }

    /** A deep copy stands on its own, so it takes the colour in force with it. */
    @Inject(method = "createDeepCopy", at = @At("RETURN"))
    private void ionclient$deepCopyRgb(CallbackInfoReturnable<ChatStyle> cir) {
        Integer rgb = ionclient$rgbInForce();
        if (rgb != null && cir.getReturnValue() instanceof IonRgbStyle) {
            ((IonRgbStyle) cir.getReturnValue()).ionclient$rgb(rgb);
        }
    }
}
