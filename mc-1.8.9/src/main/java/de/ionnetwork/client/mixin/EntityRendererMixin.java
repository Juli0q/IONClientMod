package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.game.IonZoom;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zoom and Fullbright. While the zoom key is held the world's field of view is narrowed (the hand
 * keeps its own) and the mouse turns the view slower by as much (see {@link IonZoom}). Fullbright
 * hands the light map a brightness far past the slider's end, which lifts every light level to
 * full; the Brightness setting itself is left alone.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    /** Far past the slider's 1.0: the light map's curve ends at white for every light level. */
    @Unique
    private static final float ionclient$FULL_GAMMA = 100.0F;

    @Inject(method = "getFOVModifier", at = @At("RETURN"), cancellable = true)
    private void ionclient$zoom(float partialTicks, boolean useFOVSetting, CallbackInfoReturnable<Float> cir) {
        if (useFOVSetting && IonZoom.active()) {
            cir.setReturnValue((float) IonZoom.fov(cir.getReturnValue()));
        }
    }

    @Redirect(method = {"updateCameraAndRender", "updateRenderer"},
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/settings/GameSettings;mouseSensitivity:F"))
    private float ionclient$zoomSensitivity(GameSettings settings) {
        return (float) IonZoom.sensitivity(settings.mouseSensitivity);
    }

    @Redirect(method = "updateLightmap",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/settings/GameSettings;gammaSetting:F"))
    private float ionclient$fullbright(GameSettings settings) {
        return IonSettings.fullbright() ? ionclient$FULL_GAMMA : settings.gammaSetting;
    }
}
