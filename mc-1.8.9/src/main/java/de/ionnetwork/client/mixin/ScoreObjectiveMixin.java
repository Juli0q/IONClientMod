package de.ionnetwork.client.mixin;

import de.ionnetwork.client.hud.IonBoardText;
import net.minecraft.scoreboard.ScoreObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An objective's whole title, where the server sent it beside the cut one (see {@link IonBoardText}). */
@Mixin(ScoreObjective.class)
public abstract class ScoreObjectiveMixin implements IonBoardText {

    @Unique
    private String ionclient$title;

    @Override
    public void ionclient$boardText(String first, String second) {
        ionclient$title = first;
    }

    @Override
    public boolean ionclient$hasBoardText() {
        return ionclient$title != null;
    }

    @Inject(method = "setDisplayName", at = @At("HEAD"))
    private void ionclient$ownTitle(String title, CallbackInfo ci) {
        ionclient$title = null;
    }

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void ionclient$wholeTitle(CallbackInfoReturnable<String> cir) {
        if (ionclient$title != null) {
            cir.setReturnValue(ionclient$title);
        }
    }
}
