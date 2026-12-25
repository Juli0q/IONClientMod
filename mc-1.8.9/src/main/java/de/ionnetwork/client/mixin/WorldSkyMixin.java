package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Time of Day and Weather of the Visuals page ({@link IonVisuals}), for the client's world only; a
 * singleplayer world's server side is never touched.
 *
 * <p>The sky, the light and the fog all ask the world for the sun's angle and for how hard it
 * rains, so those two answers are what changes. {@code isRaining} and {@code isThundering} are what
 * game rules ask (whether an entity is wet, for one); they keep the server's weather.
 */
@Mixin(World.class)
public abstract class WorldSkyMixin {

    @Shadow
    @Final
    public boolean isRemote;

    @Shadow
    @Final
    public WorldProvider provider;

    @Shadow
    public float prevRainingStrength;

    @Shadow
    public float rainingStrength;

    @Shadow
    public float prevThunderingStrength;

    @Shadow
    public float thunderingStrength;

    @Inject(method = "getCelestialAngle", at = @At("HEAD"), cancellable = true)
    private void ionclient$fixedTime(float partialTicks, CallbackInfoReturnable<Float> cir) {
        long time = IonVisuals.fixedTime();
        if (isRemote && time >= 0) {
            cir.setReturnValue(provider.calculateCelestialAngle(time, 0.0F));
        }
    }

    @Inject(method = "getRainStrength", at = @At("HEAD"), cancellable = true)
    private void ionclient$noRain(float delta, CallbackInfoReturnable<Float> cir) {
        if (isRemote && IonVisuals.clearWeather()) {
            cir.setReturnValue(0.0F);
        }
    }

    @Inject(method = "getThunderStrength", at = @At("HEAD"), cancellable = true)
    private void ionclient$noThunder(float delta, CallbackInfoReturnable<Float> cir) {
        if (isRemote && IonVisuals.clearWeather()) {
            cir.setReturnValue(0.0F);
        }
    }

    @Redirect(method = "isRaining", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getRainStrength(F)F"))
    private float ionclient$serverRain(World world, float delta) {
        return ionclient$rain(delta);
    }

    @Redirect(method = "isThundering", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getThunderStrength(F)F"))
    private float ionclient$serverThunder(World world, float delta) {
        return (prevThunderingStrength + (thunderingStrength - prevThunderingStrength) * delta) * ionclient$rain(delta);
    }

    /** Vanilla's {@code getRainStrength}. */
    @Unique
    private float ionclient$rain(float delta) {
        return prevRainingStrength + (rainingStrength - prevRainingStrength) * delta;
    }
}
