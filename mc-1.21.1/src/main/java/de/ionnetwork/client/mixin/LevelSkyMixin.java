package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Weather: Clear ({@link IonVisuals}), for the client's level only; a singleplayer world's server
 * side is never touched.
 *
 * <p>The rain, the sky and the fog all ask the level how hard it rains, so that answer is what
 * changes. {@code isRaining} and {@code isThundering} are what game rules ask (whether a trident's
 * Riptide works, for one); they keep the server's weather.
 */
@Mixin(Level.class)
public abstract class LevelSkyMixin {

    @Shadow
    @Final
    public boolean isClientSide;

    @Shadow
    protected float oRainLevel;

    @Shadow
    protected float rainLevel;

    @Shadow
    protected float oThunderLevel;

    @Shadow
    protected float thunderLevel;

    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void ionclient$noRain(float delta, CallbackInfoReturnable<Float> cir) {
        if (isClientSide && IonVisuals.clearWeather()) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true, require = 0)
    private void ionclient$noThunder(float delta, CallbackInfoReturnable<Float> cir) {
        if (isClientSide && IonVisuals.clearWeather()) {
            cir.setReturnValue(0.0F);
        }
    }

    @Redirect(method = "isRaining", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getRainLevel(F)F"), require = 0)
    private float ionclient$serverRain(Level level, float delta) {
        return ionclient$rain(delta);
    }

    @Redirect(method = "isThundering", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getThunderLevel(F)F"), require = 0)
    private float ionclient$serverThunder(Level level, float delta) {
        return Mth.lerp(delta, oThunderLevel, thunderLevel) * ionclient$rain(delta);
    }

    /** Vanilla's {@code getRainLevel}. */
    @Unique
    private float ionclient$rain(float delta) {
        return Mth.lerp(delta, oRainLevel, rainLevel);
    }
}
