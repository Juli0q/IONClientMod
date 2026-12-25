package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonGame;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The gameplay keys that act on a press (Fullbright, Edit HUD Layout), once per tick. */
@Mixin(Minecraft.class)
public abstract class GameTickMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$gameKeys(CallbackInfo ci) {
        IonGame.tick();
    }
}
