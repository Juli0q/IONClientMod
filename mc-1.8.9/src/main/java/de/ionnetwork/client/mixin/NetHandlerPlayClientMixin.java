package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonClientHello;
import de.ionnetwork.client.IonCommandsProtocol;
import de.ionnetwork.client.IonFeatures;
import de.ionnetwork.client.commands.IonCommands;
import io.netty.buffer.Unpooled;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S3FPacketCustomPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.charset.StandardCharsets;

/**
 * The client's side of ION's plugin channels.
 *
 * <p>Once per join, right after vanilla sends its brand, it tells the server this is ION Client
 * and what it can do (see {@link IonClientHello}, {@link IonFeatures}). Join Game arrives again on
 * every server switch behind the proxy, so every backend hears it. Before the hello it registers
 * the channels it listens on: Bukkit only sends a player messages on channels the client
 * registered, and the proxy only forwards them to a 1.8 client then. Each join also forgets what
 * the previous server said on them, so chat is back to 100 characters until the new server says it
 * accepts more, and the last server's boss bars are gone.
 */
@Mixin(NetHandlerPlayClient.class)
public abstract class NetHandlerPlayClientMixin {

    @Shadow
    public abstract NetworkManager getNetworkManager();

    @Inject(method = "handleJoinGame", at = @At("HEAD"))
    private void ionclient$forgetServer(S01PacketJoinGame packet, CallbackInfo ci) {
        IonCommands.reset(null);
        IonFeatures.joined();
    }

    @Inject(method = "handleJoinGame", at = @At("TAIL"))
    private void ionclient$sendHello(S01PacketJoinGame packet, CallbackInfo ci) {
        NetworkManager network = getNetworkManager();
        IonCommands.reset(payload -> ionclient$send(network, IonCommandsProtocol.CHANNEL, payload));
        // REGISTER takes its channel names separated by NUL.
        ionclient$send(network, "REGISTER", String.join("\0", IonFeatures.channels()).getBytes(StandardCharsets.UTF_8));
        ionclient$send(network, IonClientHello.CHANNEL, IonClientHello.encode(IonClient.VERSION, IonFeatures.capabilities()));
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
        } else if (!IonFeatures.handle(channel, payload)) {
            return;
        }
        ci.cancel();
    }

    private static void ionclient$send(NetworkManager network, String channel, byte[] payload) {
        network.sendPacket(new C17PacketCustomPayload(channel, new PacketBuffer(Unpooled.wrappedBuffer(payload))));
    }
}
