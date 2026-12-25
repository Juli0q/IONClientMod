package de.ionnetwork.client.mixin;

import de.ionnetwork.client.hud.IonHud;
import de.ionnetwork.client.hud.IonRoundHud;
import de.ionnetwork.client.hud.IonSidebar;
import de.ionnetwork.client.hud.RoundOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The HUD widgets, drawn over the game's HUD. Two of the game's own parts step aside for them: the
 * effect icons in the corner while the Potion Effects widget is on, and the sidebar once the
 * player has moved it, resized it, mirrored it or hidden its numbers ({@link IonSidebar} draws it then). In a
 * round, {@link IonRoundHud} adds to the crosshair, the experience bar and the hearts.
 */
@Mixin(Gui.class)
public abstract class GuiHudMixin {

    @Shadow
    private boolean isExperienceBarVisible() {
        throw new AssertionError();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void ionclient$drawWidgets(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        IonRoundHud.drawCrosshair(graphics);
        IonHud.drawInGame(graphics);
    }

    @Inject(method = "renderExperienceBar", at = @At("TAIL"))
    private void ionclient$kitBar(GuiGraphics graphics, int x, CallbackInfo ci) {
        IonRoundHud.drawExperience(graphics);
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void ionclient$kitItems(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (RoundOverlay.level() != null && isExperienceBarVisible()) {
            IonRoundHud.drawLevel(graphics);
            ci.cancel();
        }
    }

    @Redirect(method = "renderHearts", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/LevelData;isHardcore()Z"))
    private boolean ionclient$flawlessHearts(LevelData level) {
        return level.isHardcore() || RoundOverlay.flawlessHearts();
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
