package de.ionnetwork.client.mixin;

import net.minecraft.scoreboard.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The scoreboard's own checks of the lengths {@link ScoreboardPacketLimitsMixin} lets through. */
@Mixin(Scoreboard.class)
public abstract class ScoreboardLimitsMixin {

    @ModifyConstant(method = {"addScoreObjective", "createTeam"}, constant = @Constant(intValue = 16))
    private int ionclient$names(int limit) {
        return Integer.MAX_VALUE;
    }

    @ModifyConstant(method = {"getValueFromObjective", "addPlayerToTeam"}, constant = @Constant(intValue = 40))
    private int ionclient$entries(int limit) {
        return Integer.MAX_VALUE;
    }
}
