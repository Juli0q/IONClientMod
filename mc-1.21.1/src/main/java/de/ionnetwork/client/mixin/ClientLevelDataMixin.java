package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Time of Day ({@link IonVisuals}): the client's copy of the world's clock answers with the chosen
 * time of the current day, so the sky, the light and the moon's phase all follow it. The server's
 * clock is not involved, and its next time update is taken as always.
 */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientLevelDataMixin {

    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true, require = 0)
    private void ionclient$fixedTime(CallbackInfoReturnable<Long> cir) {
        long time = IonVisuals.fixedTime();
        if (time >= 0) {
            cir.setReturnValue(Math.floorDiv(cir.getReturnValue(), 24000L) * 24000L + time);
        }
    }
}
