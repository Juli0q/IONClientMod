package de.ionnetwork.client.mixin;

import de.ionnetwork.client.hud.IonHud;
import de.ionnetwork.client.hud.IonSidebar;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The HUD widgets, drawn over the game's HUD. Two of the game's own parts step aside for them: the
 * effect icons in the corner while the Potion Effects widget is on, and the sidebar once the
 * player has moved it, resized it, mirrored it or hidden its numbers ({@link IonSidebar} draws it then).
 */
@Mixin(Gui.class)
public abstract class GuiHudMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void ionclient$drawWidgets(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        IonHud.drawInGame(graphics);
    }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void ionclient$effectsWidget(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (IonHud.replacesEffectIcons()) {
            ci.cancel();
        }
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void ionclient$sidebar(GuiGraphics graphics, Objective objective, CallbackInfo ci) {
        if (IonSidebar.custom()) {
            IonSidebar.draw(graphics, objective);
            ci.cancel();
        }
    }
}
