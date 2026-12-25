package de.ionnetwork.client.mixin;

import de.ionnetwork.client.screenshots.ScreenshotsClient;
import de.ionnetwork.client.screenshots.ScreenshotsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;

/**
 * A click on the file name in chat's "Saved screenshot as ..." opens that screenshot in the
 * viewer instead of the desktop's image program (which the viewer's "Open File" still reaches).
 * Any other file link is left to vanilla.
 */
@Mixin(Screen.class)
public abstract class ScreenShotLinkMixin {

    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void ionclient$viewScreenshot(Style style, CallbackInfoReturnable<Boolean> cir) {
        // Shift-click is vanilla's "insert into the chat line".
        if (style == null || Screen.hasShiftDown()) {
            return;
        }
        ClickEvent click = style.getClickEvent();
        if (click == null || click.getAction() != ClickEvent.Action.OPEN_FILE) {
            return;
        }
        File file = new File(click.getValue());
        if (ScreenshotsClient.isScreenshot(file)) {
            Minecraft.getInstance().setScreen(new ScreenshotsScreen(null, file));
            cir.setReturnValue(true);
        }
    }
}
