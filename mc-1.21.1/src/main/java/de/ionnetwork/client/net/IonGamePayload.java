package de.ionnetwork.client.net;

import de.ionnetwork.client.IonGameProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * A message on {@link IonGameProtocol#CHANNEL} as a 1.21.1 custom payload: only its bytes, which the
 * shared decoder reads. {@code DiscardedPayloadMixin} makes the packet codec produce it.
 */
public record IonGamePayload(byte[] bytes) implements CustomPacketPayload {

    public static final Type<IonGamePayload> TYPE = new Type<>(ResourceLocation.parse(IonGameProtocol.CHANNEL));

    public static final StreamCodec<FriendlyByteBuf, IonGamePayload> STREAM_CODEC = CustomPacketPayload.codec(
            (payload, buf) -> buf.writeBytes(payload.bytes()),
            buf -> {
                byte[] bytes = new byte[buf.readableBytes()];
                buf.readBytes(bytes);
                return new IonGamePayload(bytes);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
