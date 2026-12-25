package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonGame;
import de.ionnetwork.client.game.IonZoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The mouse in the world: while zooming it turns the view slower by the zoom level and the wheel
 * zooms instead of changing the hotbar slot ({@link IonZoom}); clicks count for the CPS widget.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerGameMixin {

    /**
     * The first option {@code turnPlayer} reads is the mouse sensitivity. Not required: if another mod has
     * taken that read for itself, the zoom still works and only turns at the normal speed.
     */
    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;",
            ordinal = 0), require = 0)
    private Object ionclient$zoomSensitivity(OptionInstance<?> option) {
        Object value = option.get();
        return value instanceof Double ? (Object) Double.valueOf(IonZoom.sensitivity((Double) value)) : value;
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void ionclient$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (window == Minecraft.getInstance().getWindow().getWindow() && IonGame.onScroll(vertical)) {
            ci.cancel();
        }
    }

    @Inject(method = "onPress", at = @At("HEAD"))
    private void ionclient$countClick(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (window == Minecraft.getInstance().getWindow().getWindow()) {
            IonGame.onPress(button, action);
        }
    }
}
