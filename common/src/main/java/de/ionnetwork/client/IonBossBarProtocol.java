package de.ionnetwork.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * The {@value #CHANNEL} plugin channel: the boss bars of 1.9 and later, for a 1.8 client.
 *
 * <p>1.8 has one bar, the health of a wither or dragon nearby; a bar with a colour, notches or a
 * second bar under it cannot be said in its protocol, and ViaRewind shows a modern bar by spawning a
 * wither. A server sends this channel instead of its boss bar packet to clients whose hello declares
 * {@link IonClientHello#CAPABILITY_BOSS_BARS}.
 *
 * <p>A message is the 1.9 boss bar packet, field for field (server to client only):
 * <pre>
 *   Long, Long  the bar's UUID, most significant bits first
 *   VarInt      action
 *     0 ADD     String title, Float health, VarInt colour, VarInt notches, Byte flags
 *     1 REMOVE
 *     2 HEALTH  Float health (0 to 1)
 *     3 TITLE   String title
 *     4 STYLE   VarInt colour, VarInt notches
 *     5 FLAGS   Byte flags
 * </pre>
 * Strings are a VarInt byte length and UTF-8; a title is a chat component as JSON. Colours are 0
 * pink, 1 blue, 2 red, 3 green, 4 yellow, 5 purple, 6 white; notches are 0 none, 1 six, 2 ten,
 * 3 twelve, 4 twenty segments. The bars are forgotten on every Join Game, as on a modern client.
 *
 * <p>The server side of this contract is {@code IonBossBarContract} in IONPlugins'
 * {@code core/utilities}; the two are kept in step by hand and both tests pin the same bytes.
 * Pure Java 8, no Minecraft imports.
 */
public final class IonBossBarProtocol {

    public static final String CHANNEL = "ionclient:bossbar";

    public static final int ADD = 0;
    public static final int REMOVE = 1;
    public static final int HEALTH = 2;
    public static final int TITLE = 3;
    public static final int STYLE = 4;
    public static final int FLAGS = 5;

    public static final int COLORS = 7;
    /** How many segments each notches value cuts the bar into; 0 is an uncut bar. */
    private static final int[] SEGMENTS = {0, 6, 10, 12, 20};

    private static final int MAX_TITLE_BYTES = 32767 * 4;

    private IonBossBarProtocol() {
    }

    /** One message. Only the fields its {@link #action} carries are set. */
    public static final class Message {
        public final UUID id;
        public final int action;
        public final String title;
        public final float health;
        public final int color;
        public final int notches;
        public final int flags;

        Message(UUID id, int action, String title, float health, int color, int notches, int flags) {
            this.id = id;
            this.action = action;
            this.title = title;
            this.health = health;
            this.color = color;
            this.notches = notches;
            this.flags = flags;
        }
    }

    /** The segments a bar with {@code notches} is cut into, 0 for none. */
    public static int segments(int notches) {
        return notches >= 0 && notches < SEGMENTS.length ? SEGMENTS[notches] : 0;
    }

    // -- reading --

    /** Parses a message; null when it is cut short or names an action this client does not know. */
    public static Message decode(byte[] payload) {
        try {
            Reader in = new Reader(payload);
            UUID id = new UUID(in.readLong(), in.readLong());
            int action = in.varInt();
            switch (action) {
                case ADD: {
                    String title = in.string();
                    float health = in.readFloat();
                    return new Message(id, action, title, health, color(in.varInt()), in.varInt(), in.readByte() & 0xFF);
                }
                case REMOVE:
                    return new Message(id, action, null, 0, 0, 0, 0);
                case HEALTH:
                    return new Message(id, action, null, in.readFloat(), 0, 0, 0);
                case TITLE:
                    return new Message(id, action, in.string(), 0, 0, 0, 0);
                case STYLE:
                    return new Message(id, action, null, 0, color(in.varInt()), in.varInt(), 0);
                case FLAGS:
                    return new Message(id, action, null, 0, 0, 0, in.readByte() & 0xFF);
                default:
                    return null;
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** A colour this client does not know is drawn pink, the colour of the 1.8 bar. */
    private static int color(int color) {
        return color >= 0 && color < COLORS ? color : 0;
    }

    // -- writing (the server's side; here for the tests and the self-test) --

    public static byte[] add(UUID id, String title, float health, int color, int notches, int flags) {
        Writer out = new Writer(id, ADD);
        out.string(title);
        out.writeFloat(health);
        out.varInt(color);
        out.varInt(notches);
        out.write(flags);
        return out.toByteArray();
    }

    public static byte[] remove(UUID id) {
        return new Writer(id, REMOVE).toByteArray();
    }

    public static byte[] health(UUID id, float health) {
        Writer out = new Writer(id, HEALTH);
        out.writeFloat(health);
        return out.toByteArray();
    }

    public static byte[] title(UUID id, String title) {
        Writer out = new Writer(id, TITLE);
        out.string(title);
        return out.toByteArray();
    }

    public static byte[] style(UUID id, int color, int notches) {
        Writer out = new Writer(id, STYLE);
        out.varInt(color);
        out.varInt(notches);
        return out.toByteArray();
    }

    public static byte[] flags(UUID id, int flags) {
        Writer out = new Writer(id, FLAGS);
        out.write(flags);
        return out.toByteArray();
    }

    private static final class Reader {
        private final byte[] bytes;
        private int position;

        Reader(byte[] bytes) {
            this.bytes = bytes;
        }

        int readByte() {
            if (position >= bytes.length) {
                throw new IllegalArgumentException("message cut short");
            }
            return bytes[position++];
        }

        long readLong() {
            long value = 0;
            for (int index = 0; index < 8; index++) {
                value = value << 8 | readByte() & 0xFF;
            }
            return value;
        }

        float readFloat() {
            int bits = 0;
            for (int index = 0; index < 4; index++) {
                bits = bits << 8 | readByte() & 0xFF;
            }
            return Float.intBitsToFloat(bits);
        }

        int varInt() {
            int value = 0;
            for (int shift = 0; shift <= 28; shift += 7) {
                int read = readByte();
                value |= (read & 0x7F) << shift;
                if ((read & 0x80) == 0) {
                    return value;
                }
            }
            throw new IllegalArgumentException("VarInt too long");
        }

        String string() {
            int length = varInt();
            if (length < 0 || length > MAX_TITLE_BYTES || position + length > bytes.length) {
                throw new IllegalArgumentException("bad string length " + length);
            }
            String value = new String(bytes, position, length, StandardCharsets.UTF_8);
            position += length;
            return value;
        }
    }

    private static final class Writer extends ByteArrayOutputStream {

        Writer(UUID id, int action) {
            writeLong(id.getMostSignificantBits());
            writeLong(id.getLeastSignificantBits());
            varInt(action);
        }

        void writeLong(long value) {
            for (int shift = 56; shift >= 0; shift -= 8) {
                write((int) (value >>> shift));
            }
        }

        void writeFloat(float value) {
            int bits = Float.floatToIntBits(value);
            for (int shift = 24; shift >= 0; shift -= 8) {
                write(bits >>> shift);
            }
        }

        void varInt(int value) {
            while ((value & ~0x7F) != 0) {
                write(value & 0x7F | 0x80);
                value >>>= 7;
            }
            write(value);
        }

        void string(String value) {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            varInt(bytes.length);
            write(bytes, 0, bytes.length);
        }
    }
}
