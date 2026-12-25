package de.ionnetwork.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * The {@value #CHANNEL} plugin channel: scoreboard text that does not fit a 1.8 packet.
 *
 * <p>A 1.8 team prefix and suffix hold 16 characters and an objective's title 32; since 1.13 they
 * are chat components of any length. A 1.8 server can simply write longer strings to a client whose
 * hello declares {@link IonClientHello#CAPABILITY_LONG_SCOREBOARD_TEXT}, which reads them. A modern
 * server cannot: ViaBackwards cuts the strings to the 1.8 lengths on the way. Such a server sends
 * the whole text here, right after the scoreboard packet that carries the cut one.
 *
 * <p>Every message starts with a type byte (server to client only). Strings are a VarInt byte
 * length and UTF-8; the text is what the 1.8 field would hold if it were long enough, formatting
 * codes and all ({@link IonRgbText}'s included).
 * <pre>
 *   0x00 TEAM       String team name, String prefix, String suffix
 *   0x01 OBJECTIVE  String objective name, String title
 * </pre>
 * The text stands in for the team's or objective's own until the next scoreboard packet sets that
 * one again, so whatever was said last counts and nothing has to be taken back. A 1.13+ team colours
 * its members' names; the server ends the prefix with that colour's code, as ViaBackwards does.
 * A message for a team or objective the client does not have is dropped.
 *
 * <p>The server side of this contract is {@code IonBoardContract} in IONPlugins'
 * {@code core/utilities}; the two are kept in step by hand and both tests pin the same bytes.
 * Pure Java 8, no Minecraft imports.
 */
public final class IonBoardProtocol {

    public static final String CHANNEL = "ionclient:board";

    public static final byte TEAM = 0x00;
    public static final byte OBJECTIVE = 0x01;

    private static final int MAX_STRING_BYTES = 32767 * 4;

    private IonBoardProtocol() {
    }

    /** One message: a team's {@link #first prefix} and {@link #second suffix}, or an objective's {@link #first title}. */
    public static final class Message {
        public final byte type;
        public final String name;
        public final String first;
        public final String second;

        Message(byte type, String name, String first, String second) {
            this.type = type;
            this.name = name;
            this.first = first;
            this.second = second;
        }
    }

    /** Parses a message; null when it is cut short or of a type this client does not know. */
    public static Message decode(byte[] payload) {
        if (payload == null || payload.length == 0) {
            return null;
        }
        int[] position = {1};
        try {
            switch (payload[0]) {
                case TEAM:
                    return new Message(TEAM, string(payload, position), string(payload, position), string(payload, position));
                case OBJECTIVE:
                    return new Message(OBJECTIVE, string(payload, position), string(payload, position), null);
                default:
                    return null;
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    // -- writing (the server's side; here for the tests and the self-test) --

    public static byte[] team(String name, String prefix, String suffix) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(TEAM);
        string(out, name);
        string(out, prefix);
        string(out, suffix);
        return out.toByteArray();
    }

    public static byte[] objective(String name, String title) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(OBJECTIVE);
        string(out, name);
        string(out, title);
        return out.toByteArray();
    }

    private static String string(byte[] bytes, int[] position) {
        int length = 0;
        int shift = 0;
        while (true) {
            if (shift > 28) {
                throw new IllegalArgumentException("VarInt too long");
            }
            byte read = bytes[position[0]++];
            length |= (read & 0x7F) << shift;
            if ((read & 0x80) == 0) {
                break;
            }
            shift += 7;
        }
        if (length < 0 || length > MAX_STRING_BYTES || position[0] + length > bytes.length) {
            throw new IllegalArgumentException("bad string length " + length);
        }
        String value = new String(bytes, position[0], length, StandardCharsets.UTF_8);
        position[0] += length;
        return value;
    }

    private static void string(ByteArrayOutputStream out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        int length = bytes.length;
        while ((length & ~0x7F) != 0) {
            out.write(length & 0x7F | 0x80);
            length >>>= 7;
        }
        out.write(length);
        out.write(bytes, 0, bytes.length);
    }
}
