package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackListScreen;
import de.ionnetwork.client.screenshots.Screenshots;
import de.ionnetwork.client.screenshots.ScreenshotsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The pause menu's "Beta Feedback" button (bottom left), which lists everyone's feedback, and its
 * "Screenshots" button (bottom right), which opens the screenshot viewer.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    protected PauseScreenMixin() {
        super(null);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void ionclient$addButtons(CallbackInfo ci) {
        if (((PauseScreen) (Object) this).showsPauseMenu()) {
            addRenderableWidget(Button.builder(Component.literal("Beta Feedback"), b -> minecraft.setScreen(new FeedbackListScreen(this)))
                    .bounds(4, height - 24, 90, 20).build());
            addRenderableWidget(Button.builder(Component.literal(Screenshots.KEY_NAME), b -> minecraft.setScreen(new ScreenshotsScreen(this)))
                    .bounds(width - 94, height - 24, 90, 20).build());
        }
    }
}
