package de.ionnetwork.client.mixin;

import de.ionnetwork.client.hud.IonBoardText;
import net.minecraft.scoreboard.ScorePlayerTeam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A team's whole prefix and suffix, where the server sent them beside the cut ones (see {@link IonBoardText}). */
@Mixin(ScorePlayerTeam.class)
public abstract class ScorePlayerTeamMixin implements IonBoardText {

    @Unique
    private String ionclient$prefix;
    @Unique
    private String ionclient$suffix;

    @Override
    public void ionclient$boardText(String first, String second) {
        ionclient$prefix = first;
        ionclient$suffix = second;
    }

    @Override
    public boolean ionclient$hasBoardText() {
        return ionclient$prefix != null || ionclient$suffix != null;
    }

    @Inject(method = "setNamePrefix", at = @At("HEAD"))
    private void ionclient$ownPrefix(String prefix, CallbackInfo ci) {
        ionclient$prefix = null;
    }

    @Inject(method = "setNameSuffix", at = @At("HEAD"))
    private void ionclient$ownSuffix(String suffix, CallbackInfo ci) {
        ionclient$suffix = null;
    }

    @Inject(method = "getColorPrefix", at = @At("HEAD"), cancellable = true)
    private void ionclient$wholePrefix(CallbackInfoReturnable<String> cir) {
        if (ionclient$prefix != null) {
            cir.setReturnValue(ionclient$prefix);
        }
    }

    @Inject(method = "getColorSuffix", at = @At("HEAD"), cancellable = true)
    private void ionclient$wholeSuffix(CallbackInfoReturnable<String> cir) {
        if (ionclient$suffix != null) {
            cir.setReturnValue(ionclient$suffix);
        }
    }
}
