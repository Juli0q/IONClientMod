package de.ionnetwork.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The {@value #CHANNEL} plugin channel: what the running round tells the HUD.
 *
 * <p>The server names a timer once and the client counts it down by itself. The server only repeats
 * it when that countdown would be wrong: the round was paused, the server lagged, the interval
 * changed. The label comes in the player's language, so a new timer needs no new client.
 *
 * <p>Every message starts with a type byte (server to client only). Strings are a VarInt byte
 * length and UTF-8.
 * <pre>
 *   0x00 TIMER      String id, String label, VarInt milliseconds left,
 *                   VarInt interval in milliseconds (0: it happens once), Byte flags (1: paused)
 *   0x01 REMOVE     String id
 *   0x02 RESOURCES  VarInt count, that many Strings: the items the round is played for,
 *                   as {@code minecraft:gold_ingot}, by names 1.8 and modern versions share
 *   0x03 KIT        VarInt kit items the player holds, VarInt the most they can hold (0: no kit),
 *                   Byte flags (1: no more are charged in this round)
 *   0x04 STATS      Byte 1, VarInt kills, VarInt deaths, VarInt shots, VarInt hits,
 *                   VarInt longest hit in tenths of a block, VarInt kill streak;
 *                   or only Byte 0: the player is in no round
 *   0x05 HIT        the player's shot hit someone: VarInt distance in tenths of a block,
 *                   Byte flags (1: with a kit item)
 *   0x06 DAMAGE     a shot hit the player: VarInt the yaw, 0 to 359, that looks to where it came from
 * </pre>
 * A TIMER with a known id replaces that timer; a RESOURCES replaces the last one, and an empty one
 * takes the counter away. The charge of the next kit item is not in KIT: the game's own experience
 * bar shows it. Bytes after a message are ignored. The client forgets everything on every
 * Join Game.
 *
 * <p>The server side of this contract is {@code IonGameContract} in IONPlugins'
 * {@code core/utilities}; the two are kept in step by hand and both tests pin the same bytes.
 * Pure Java 8, no Minecraft imports.
 */
public final class IonGameProtocol {

    public static final String CHANNEL = "ionclient:game";

    public static final byte TIMER = 0x00;
    public static final byte REMOVE = 0x01;
    public static final byte RESOURCES = 0x02;
    public static final byte KIT = 0x03;
    public static final byte STATS = 0x04;
    public static final byte HIT = 0x05;
    public static final byte DAMAGE = 0x06;

    private static final int FLAG_PAUSED = 1;
    private static final int FLAG_CHARGE_ENDED = 1;
    private static final int FLAG_KIT_ITEM = 1;
    private static final int MAX_STRING_BYTES = 1024;

    private IonGameProtocol() {
    }

    /** One message; which fields are set depends on its {@link #type}. */
    public static final class Message {
        public final byte type;
        public String id;
        public String label;
        public int millisLeft;
        public int intervalMillis;
        public boolean paused;
        public List<String> items = Collections.emptyList();
        public int kitItems;
        public int mostKitItems;
        public boolean chargeEnded;
        /** STATS: whether there are any. */
        public boolean shown;
        public int kills;
        public int deaths;
        public int shots;
        public int hits;
        public int longestTenths;
        public int streak;
        public int distanceTenths;
        public boolean kitItem;
        public int yaw;

        Message(byte type) {
            this.type = type;
        }
    }

    /** Parses a message; null when it is cut short, malformed or of a type this client does not know. */
    public static Message decode(byte[] payload) {
        if (payload == null || payload.length == 0) {
            return null;
        }
        int[] position = {1};
        Message message = new Message(payload[0]);
        try {
            switch (message.type) {
                case TIMER:
                    message.id = string(payload, position);
                    message.label = string(payload, position);
                    message.millisLeft = varInt(payload, position);
                    message.intervalMillis = varInt(payload, position);
                    message.paused = (payload[position[0]] & FLAG_PAUSED) != 0;
                    return message.millisLeft < 0 || message.intervalMillis < 0 ? null : message;
                case REMOVE:
                    message.id = string(payload, position);
                    return message;
                case RESOURCES:
                    int count = varInt(payload, position);
                    // Every item takes at least its length byte.
                    if (count < 0 || count > payload.length - position[0]) {
                        return null;
                    }
                    List<String> items = new ArrayList<String>(count);
                    for (int index = 0; index < count; index++) {
                        items.add(string(payload, position));
                    }
                    message.items = Collections.unmodifiableList(items);
                    return message;
                case KIT:
                    message.kitItems = varInt(payload, position);
                    message.mostKitItems = varInt(payload, position);
                    message.chargeEnded = (payload[position[0]] & FLAG_CHARGE_ENDED) != 0;
                    return message;
                case STATS:
                    message.shown = payload[position[0]++] != 0;
                    if (message.shown) {
                        message.kills = varInt(payload, position);
                        message.deaths = varInt(payload, position);
                        message.shots = varInt(payload, position);
                        message.hits = varInt(payload, position);
                        message.longestTenths = varInt(payload, position);
                        message.streak = varInt(payload, position);
                    }
                    return message;
                case HIT:
                    message.distanceTenths = varInt(payload, position);
                    message.kitItem = (payload[position[0]] & FLAG_KIT_ITEM) != 0;
                    return message;
                case DAMAGE:
                    message.yaw = varInt(payload, position);
                    return message;
                default:
                    return null;
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    // -- writing (the server's side; here for the tests and the self-test) --

    public static byte[] timer(String id, String label, int millisLeft, int intervalMillis, boolean paused) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(TIMER);
        string(out, id);
        string(out, label);
        varInt(out, millisLeft);
        varInt(out, intervalMillis);
        out.write(paused ? FLAG_PAUSED : 0);
        return out.toByteArray();
    }

    public static byte[] remove(String id) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(REMOVE);
        string(out, id);
        return out.toByteArray();
    }

    public static byte[] resources(List<String> items) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(RESOURCES);
        varInt(out, items.size());
        for (String item : items) {
            string(out, item);
        }
        return out.toByteArray();
    }

    public static byte[] kit(int items, int most, boolean chargeEnded) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(KIT);
        varInt(out, items);
        varInt(out, most);
        out.write(chargeEnded ? FLAG_CHARGE_ENDED : 0);
        return out.toByteArray();
    }

    public static byte[] stats(int kills, int deaths, int shots, int hits, int longestTenths, int streak) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(STATS);
        out.write(1);
        for (int value : new int[] {kills, deaths, shots, hits, longestTenths, streak}) {
            varInt(out, value);
        }
        return out.toByteArray();
    }

    public static byte[] noStats() {
        return new byte[] {STATS, 0};
    }

    public static byte[] hit(int distanceTenths, boolean kitItem) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(HIT);
        varInt(out, distanceTenths);
        out.write(kitItem ? FLAG_KIT_ITEM : 0);
        return out.toByteArray();
    }

    public static byte[] damage(int yaw) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(DAMAGE);
        varInt(out, yaw);
        return out.toByteArray();
    }

    private static int varInt(byte[] bytes, int[] position) {
        int value = 0;
        for (int shift = 0; shift <= 28; shift += 7) {
            byte read = bytes[position[0]++];
            value |= (read & 0x7F) << shift;
            if ((read & 0x80) == 0) {
                return value;
            }
        }
        throw new IllegalArgumentException("VarInt too long");
    }

    private static String string(byte[] bytes, int[] position) {
        int length = varInt(bytes, position);
        if (length < 0 || length > MAX_STRING_BYTES || position[0] + length > bytes.length) {
            throw new IllegalArgumentException("bad string length " + length);
        }
        String value = new String(bytes, position[0], length, StandardCharsets.UTF_8);
        position[0] += length;
        return value;
    }

    private static void varInt(ByteArrayOutputStream out, int value) {
        while ((value & ~0x7F) != 0) {
            out.write(value & 0x7F | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    private static void string(ByteArrayOutputStream out, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        varInt(out, bytes.length);
        out.write(bytes, 0, bytes.length);
    }
}
