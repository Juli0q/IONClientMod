package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A modern block sounds like itself while the player is breaking it. */
@Mixin(PlayerControllerMP.class)
public abstract class ModernBlocksHitSoundMixin {

    @Redirect(method = "onPlayerDamageBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/audio/SoundHandler;playSound(Lnet/minecraft/client/audio/ISound;)V"))
    private void ionclient$modernHitSound(SoundHandler handler, ISound sound, BlockPos pos, EnumFacing side) {
        ISound own = ModernSounds.hitting(Minecraft.getMinecraft().theWorld, pos, sound);
        if (own != null) {
            handler.playSound(own);
        }
    }
}
