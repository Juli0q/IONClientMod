package de.ionnetwork.client.mixin;

import de.ionnetwork.client.hud.IonSidebar;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.scoreboard.ScoreObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hands the sidebar to {@link IonSidebar} once the player has moved it, resized it, mirrored it or hidden its numbers. */
@Mixin(GuiIngame.class)
public abstract class GuiIngameScoreMixin {

    @Inject(method = "renderScoreboard", at = @At("HEAD"), cancellable = true)
    private void ionclient$sidebar(ScoreObjective objective, ScaledResolution scaledRes, CallbackInfo ci) {
        if (IonSidebar.custom()) {
            IonSidebar.draw(objective, scaledRes.getScaledWidth(), scaledRes.getScaledHeight());
            ci.cancel();
        }
    }
}
