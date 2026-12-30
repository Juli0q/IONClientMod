package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server's sound for a placed block is the stand-in's; see {@link ModernSounds}. */
@Mixin(NetHandlerPlayClient.class)
public abstract class ModernBlocksPlaceSoundMixin {

    /** After vanilla moved the packet to the client thread. */
    @Inject(method = "handleSoundEffect", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V"))
    private void ionclient$modernPlaceSound(S29PacketSoundEffect packet, CallbackInfo ci) {
        if (ModernSounds.serverSound(Minecraft.getMinecraft().theWorld, packet.getX(), packet.getY(), packet.getZ(),
                packet.getSoundName(), packet.getVolume(), packet.getPitch())) {
            ci.cancel();
        }
    }
}
