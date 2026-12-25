package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonBlocks;
import de.ionnetwork.client.IonBlocksProtocol;
import de.ionnetwork.client.IonCommandsProtocol;
import de.ionnetwork.client.IonFeatures;
import de.ionnetwork.client.IonServerChannels;
import de.ionnetwork.client.commands.IonCommands;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The client's side of ION's plugin channels.
 *
 * <p>Once per join, right after vanilla sends its brand, it tells the server this is ION Client
 * (see {@link IonServerChannels}). Join Game arrives again on every server switch behind the proxy, so
 * every backend hears it. Before the hello it registers the channels it listens to: Bukkit
 * only sends a player messages on channels the client registered, and the proxy only forwards them
 * to a 1.8 client then. Each join also forgets what the previous server said on them: chat is back
 * to 100 characters until the new server says it accepts more, the last server's boss bars
 * are gone, and no block is a modern one until it is named.
 */
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerPlayClientMixin {

    @Shadow
    public abstract NetworkManager getNetworkManager();

    @Inject(method = "handleJoinGame", at = @At("HEAD"))
    private void ionclient$forgetServer(S01PacketJoinGame packet, CallbackInfo ci) {
        IonCommands.reset(null);
        IonFeatures.joined();
        IonBlocks.reset();
    }

    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void ionclient$sendHello(S01PacketJoinGame packet, CallbackInfo ci) {
        IonServerChannels.introduce(getNetworkManager());
    }

    /** After vanilla moved the packet to the client thread. */
    @Inject(method = "handleCustomPayload", cancellable = true, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V"))
    private void ionclient$channels(S3FPacketCustomPayload packet, CallbackInfo ci) {
        String channel = packet.getChannelName();
        if (channel == null || !channel.startsWith("ionclient:")) {
            return;
        }
        PacketBuffer buffer = packet.getBufferData();
        byte[] payload = new byte[buffer.readableBytes()];
        buffer.getBytes(buffer.readerIndex(), payload);
        if (IonCommandsProtocol.CHANNEL.equals(channel)) {
            IonCommands.handle(payload);
        } else if (IonBlocksProtocol.CHANNEL.equals(channel)) {
            IonBlocks.handle(payload);
        } else if (!IonFeatures.handle(channel, payload)) {
            return;
        }
        ci.cancel();
    }
}
