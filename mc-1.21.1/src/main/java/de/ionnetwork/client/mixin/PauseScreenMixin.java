package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackListScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pause menu's "Beta Feedback" button (bottom left), which lists everyone's feedback. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    protected PauseScreenMixin() {
        super(null);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void ionclient$addFeedbackButton(CallbackInfo ci) {
        if (((PauseScreen) (Object) this).showsPauseMenu()) {
            addRenderableWidget(Button.builder(Component.literal("Beta Feedback"), b -> minecraft.setScreen(new FeedbackListScreen(this)))
                    .bounds(4, height - 24, 90, 20).build());
        }
    }
}
