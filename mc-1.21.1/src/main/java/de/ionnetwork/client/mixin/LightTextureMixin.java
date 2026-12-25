package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fullbright: the light map is built with a brightness far past the slider's end, which lifts
 * every light level to full; the Brightness setting itself is left alone. The light map reads two
 * options as floats, the darkness effect's scale and then the brightness. Not required: beside a
 * mod that builds the light map its own way, only Fullbright is missing.
 */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {

    @Unique
    private static final float ionclient$FULL_GAMMA = 15.0F;

    @Redirect(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 1), require = 0)
    private float ionclient$fullbright(Double gamma) {
        return IonSettings.fullbright() ? ionclient$FULL_GAMMA : gamma.floatValue();
    }
}
