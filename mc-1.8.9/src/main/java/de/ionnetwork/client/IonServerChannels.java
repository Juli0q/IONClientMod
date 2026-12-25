package de.ionnetwork.client;

import de.ionnetwork.client.commands.IonCommands;
import io.netty.buffer.Unpooled;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;

import java.nio.charset.StandardCharsets;

/** Introduces the client to the server it is on: the channels it listens to, then its hello. */
public final class IonServerChannels {

    private IonServerChannels() {
    }

    public static void introduce(NetworkManager network) {
        IonCommands.reset(payload -> send(network, IonCommandsProtocol.CHANNEL, payload));
        // REGISTER takes its channel names separated by NUL.
        send(network, "REGISTER", String.join("\0", IonFeatures.channels()).getBytes(StandardCharsets.UTF_8));
        send(network, IonClientHello.CHANNEL, IonClientHello.encode(IonClient.VERSION, IonFeatures.capabilities()));
    }

    static void send(NetworkManager network, String channel, byte[] payload) {
        network.sendPacket(new C17PacketCustomPayload(channel, new PacketBuffer(Unpooled.wrappedBuffer(payload))));
    }
}
