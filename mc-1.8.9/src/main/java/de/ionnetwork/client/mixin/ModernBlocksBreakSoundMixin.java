package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernSounds;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A modern block breaks with its own sound, whoever breaks it. */
@Mixin(RenderGlobal.class)
public abstract class ModernBlocksBreakSoundMixin {

    @Shadow
    private WorldClient theWorld;

    @Redirect(method = "playAuxSFX", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/audio/SoundHandler;playSound(Lnet/minecraft/client/audio/ISound;)V"))
    private void ionclient$modernBreakSound(SoundHandler handler, ISound sound, EntityPlayer player, int effect, BlockPos pos, int data) {
        ISound own = effect == 2001 ? ModernSounds.breaking(theWorld, pos, data, sound) : sound;
        if (own != null) {
            handler.playSound(own);
        }
    }
}
