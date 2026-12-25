package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonRgbText;
import net.minecraft.util.EnumChatFormatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Text stripped of its formatting codes loses its RGB codes whole, not just their six digits. */
@Mixin(EnumChatFormatting.class)
public abstract class EnumChatFormattingMixin {

    @Inject(method = "getTextWithoutFormattingCodes", at = @At("RETURN"), cancellable = true)
    private static void ionclient$stripRgb(String text, CallbackInfoReturnable<String> cir) {
        String stripped = cir.getReturnValue();
        if (stripped != null && stripped.indexOf('\u00a7') >= 0) {
            cir.setReturnValue(IonRgbText.stripMarkers(stripped));
        }
    }
}
