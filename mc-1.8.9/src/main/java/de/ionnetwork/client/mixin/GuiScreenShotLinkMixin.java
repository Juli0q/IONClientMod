package de.ionnetwork.client.mixin;

import de.ionnetwork.client.screenshots.ScreenshotsGame;
import de.ionnetwork.client.screenshots.ScreenshotsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.IChatComponent;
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
@Mixin(GuiScreen.class)
public class GuiScreenShotLinkMixin {

    @Inject(method = "handleComponentClick", at = @At("HEAD"), cancellable = true)
    private void ionclient$viewScreenshot(IChatComponent component, CallbackInfoReturnable<Boolean> cir) {
        // Shift-click is vanilla's "insert into the chat line".
        if (component == null || GuiScreen.isShiftKeyDown()) {
            return;
        }
        ClickEvent click = component.getChatStyle().getChatClickEvent();
        if (click == null || click.getAction() != ClickEvent.Action.OPEN_FILE) {
            return;
        }
        File file = new File(click.getValue());
        if (ScreenshotsGame.isScreenshot(file)) {
            Minecraft.getMinecraft().displayGuiScreen(new ScreenshotsScreen(null, file));
            cir.setReturnValue(true);
        }
    }
}
