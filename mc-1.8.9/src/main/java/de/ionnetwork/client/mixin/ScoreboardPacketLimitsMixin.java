package de.ionnetwork.client.mixin;

import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3DPacketDisplayScoreboard;
import net.minecraft.network.play.server.S3EPacketTeams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Reads scoreboard strings of any length. 1.8.9 refuses a team prefix or suffix over 16 characters,
 * a title over 32 and an entry over 40 while decoding the packet, which disconnects the player;
 * since 1.13 those are chat components without a limit. A sidebar line is a prefix, an entry and a
 * suffix, so the limits are what keeps lines short on 1.8.
 */
@Mixin({S3EPacketTeams.class, S3BPacketScoreboardObjective.class, S3CPacketUpdateScore.class, S3DPacketDisplayScoreboard.class})
public abstract class ScoreboardPacketLimitsMixin {

    @Unique
    private static final int ionclient$ANY_LENGTH = 32767;

    @ModifyConstant(method = "readPacketData", constant = @Constant(intValue = 16))
    private int ionclient$names(int limit) {
        return ionclient$ANY_LENGTH;
    }

    @ModifyConstant(method = "readPacketData", constant = @Constant(intValue = 32))
    private int ionclient$titles(int limit) {
        return ionclient$ANY_LENGTH;
    }

    @ModifyConstant(method = "readPacketData", constant = @Constant(intValue = 40))
    private int ionclient$entries(int limit) {
        return ionclient$ANY_LENGTH;
    }
}
