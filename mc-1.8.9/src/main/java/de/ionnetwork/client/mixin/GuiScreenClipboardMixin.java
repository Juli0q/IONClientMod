package de.ionnetwork.client.mixin;

import de.ionnetwork.client.compat.ClipboardBridge;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Copy and paste through the game window instead of AWT, which does not reach the clipboard of a
 * Wayland session (see {@code ClipboardCompat} in the LWJGL3 runtime). When that is not available
 * or reports that it could not do the job, vanilla's AWT code runs as before.
 */
@Mixin(GuiScreen.class)
public class GuiScreenClipboardMixin {

    @Inject(method = "getClipboardString", at = @At("HEAD"), cancellable = true)
    private static void ionclient$getClipboard(CallbackInfoReturnable<String> cir) {
        String text = ClipboardBridge.get();
        if (text != null) {
            cir.setReturnValue(text);
        }
    }

    @Inject(method = "setClipboardString", at = @At("HEAD"), cancellable = true)
    private static void ionclient$setClipboard(String copyText, CallbackInfo ci) {
        if (ClipboardBridge.set(copyText)) {
            ci.cancel();
        }
    }
}
