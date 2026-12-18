package de.ionnetwork.client.mixin;

import de.ionnetwork.client.compat.LinkOpener;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.URI;

/**
 * Links in chat, the screenshot path, realms and server links all end in this one method, which
 * asks AWT to open them. On Linux they go to {@code xdg-open} instead (see {@link LinkOpener});
 * when that cannot be started, vanilla runs as before.
 */
@Mixin(GuiScreen.class)
public class GuiScreenLinkMixin {

    @Inject(method = "openWebLink", at = @At("HEAD"), cancellable = true)
    private void ionclient$openWithXdgOpen(URI uri, CallbackInfo ci) {
        if (uri != null && LinkOpener.open(uri.toString())) {
            ci.cancel();
        }
    }
}
