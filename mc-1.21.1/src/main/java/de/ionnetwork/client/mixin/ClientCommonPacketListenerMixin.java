package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonGameInfo;
import de.ionnetwork.client.net.IonGamePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Takes the round's info off the network before anyone else looks at it: NeoForge ends the
 * connection over a payload its own registry does not know. This runs on the network thread, so the
 * message moves to the client thread, where it stays behind the login packet that came before it.
 */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {

    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V",
            at = @At("HEAD"), cancellable = true)
    private void ionclient$gameInfo(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        if (packet.payload() instanceof IonGamePayload game) {
            Minecraft.getInstance().execute(() -> IonGameInfo.handle(game.bytes(), System.currentTimeMillis()));
            ci.cancel();
        }
    }
}
