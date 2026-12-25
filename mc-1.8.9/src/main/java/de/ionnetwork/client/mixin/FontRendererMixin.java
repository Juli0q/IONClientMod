package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonFeatures;
import de.ionnetwork.client.IonRgbText;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws 1.16's RGB colours (see {@link IonRgbText}). The font reads a string code by code; a string
 * with an RGB code is drawn as the pieces between its RGB codes, each by the game's own loop, with
 * the colour set in between. Strings without one are not touched.
 */
@Mixin(FontRenderer.class)
public abstract class FontRendererMixin {

    @Shadow
    private float alpha;
    @Shadow
    private int textColor;
    @Shadow
    private boolean randomStyle;
    @Shadow
    private boolean boldStyle;
    @Shadow
    private boolean italicStyle;
    @Shadow
    private boolean underlineStyle;
    @Shadow
    private boolean strikethroughStyle;

    @Shadow
    private void renderStringAtPos(String text, boolean shadow) {
    }

    @Inject(method = "renderStringAtPos", at = @At("HEAD"), cancellable = true)
    private void ionclient$rgb(String text, boolean shadow, CallbackInfo ci) {
        IonFeatures.fontDrawsRgb();
        int code = IonRgbText.next(text, 0);
        if (code < 0) {
            return;
        }
        int from = 0;
        while (code >= 0) {
            if (code > from) {
                renderStringAtPos(text.substring(from, code), shadow);
            }
            int rgb = IonRgbText.colorAt(text, code);
            if (shadow) {
                rgb = IonRgbText.shadow(rgb);
            }
            // A colour ends the styles before it, as the sixteen do.
            randomStyle = false;
            boldStyle = false;
            italicStyle = false;
            underlineStyle = false;
            strikethroughStyle = false;
            textColor = rgb;
            GlStateManager.color((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, alpha);
            from = code + IonRgbText.CODE_LENGTH;
            code = IonRgbText.next(text, from);
        }
        if (from < text.length()) {
            renderStringAtPos(text.substring(from), shadow);
        }
        ci.cancel();
    }

    /** Wrapped text opens its next line with the colour in force; an RGB code is carried whole. */
    @Inject(method = "getFormatFromString", at = @At("HEAD"), cancellable = true)
    private static void ionclient$carryRgb(String text, CallbackInfoReturnable<String> cir) {
        if (IonRgbText.next(text, 0) >= 0) {
            cir.setReturnValue(IonRgbText.formatAtEnd(text));
        }
    }
}
