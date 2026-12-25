package de.ionnetwork.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code ionclient:blocks} channel: which blocks of the world are really newer than 1.8, and
 * whether the player should see them.
 *
 * <p>A 1.8 client on a modern server is sent the closest 1.8 block for everything it does not know
 * (ViaVersion's doing). That stays as it is, since collisions, sounds and block breaking on the
 * client all depend on it. This channel names the real block at those positions, so an ION Client
 * can draw it. It is sent only to players whose hello declares
 * {@link IonClientHello#CAPABILITY_MODERN_BLOCKS}.
 *
 * <p>Every message starts with a VarInt type; strings are a VarInt byte length and UTF-8. Blocks are
 * named by their full modern state ({@code minecraft:cherry_stairs[facing=east,half=bottom,...]}),
 * so neither side needs the other's block ids and a client that is older than the server simply
 * keeps the 1.8 block for a name it does not know.
 * <pre>
 * server to client
 *   0x00 CHUNK   Int chunk x, Int chunk z, VarInt palette size, palette strings,
 *                VarInt section count, sections: Byte section y (0-15), VarInt entry count,
 *                entries: Short position, VarInt palette index
 *   0x01 BLOCKS  Int section x, Byte section y (0-15), Int section z, VarInt palette size,
 *                palette strings, VarInt entry count,
 *                entries: Short position, VarInt palette index + 1, or 0 for "nothing special here"
 *   0x02 CREATIVE Byte list ({@link #LIST_LEGACY}, {@link #LIST_MODERN}, {@link #LIST_PLAYER}),
 *                VarInt protocol version and String name ("26.2") of the server's own Minecraft
 *                version, which is how the client knows the newest blocks it has
 * client to server
 *   0x00 ITEM    Short slot, String block ({@code minecraft:cherry_planks})
 * </pre>
 * CHUNK replaces everything known about the chunk and follows its chunk packet; BLOCKS follows the
 * block changes it describes. A position is {@code y << 8 | z << 4 | x} within the section.
 *
 * <p>ITEM goes right before a creative inventory packet and says which modern block or item the 1.8 item in it
 * stands for; the slot is that packet's. The item's own tag cannot say it: ViaVersion drops the tags
 * it did not write itself.
 *
 * <p>The server side is {@code IonBlocksContract} in IONPlugins' {@code core/utilities}; the two are
 * kept in step by hand and their tests pin the same bytes.
 */
public final class IonBlocksProtocol {

    public static final String CHANNEL = "ionclient:blocks";

    public static final int CHUNK = 0x00;
    public static final int BLOCKS = 0x01;
    public static final int CREATIVE = 0x02;

    /** To the server. */
    public static final int ITEM = 0x00;

    /** The creative inventory should list the blocks 1.8 has. */
    public static final int LIST_LEGACY = 0;
    /** The creative inventory should list every block the server has. */
    public static final int LIST_MODERN = 1;
    /** The server has no wish: the player's own choice counts again. */
    public static final int LIST_PLAYER = 2;

    /** Name of the item tag that holds the modern item id ({@code "minecraft:cherry_planks"}). */
    public static final String ITEM_TAG = "ionBlock";

    private static final int SECTION_SIZE = 4096;
    private static final int MAX_STRING_BYTES = 1024;

    private IonBlocksProtocol() {
    }

    /** Receives one decoded message. */
    public interface Handler {
        void chunk(int chunkX, int chunkZ, List<Section> sections);

        void blocks(int sectionX, int sectionZ, Section section);

        void creative(int list, int protocol, String version);
    }

    /** Positions of one section and the state name at each; a null name clears the position. */
    public static final class Section {
        public final int y;
        public final short[] positions;
        public final String[] states;

        public Section(int y, short[] positions, String[] states) {
            this.y = y;
            this.positions = positions;
            this.states = states;
        }
    }

    /**
     * Decodes {@code payload} and hands it to {@code handler}; types this version does not know are
     * ignored.
     *
     * @throws IllegalArgumentException when the payload is cut short or out of range
     */
    public static void decode(byte[] payload, Handler handler) {
        Reader in = new Reader(payload);
        switch (in.varInt()) {
            case CHUNK: {
                int chunkX = in.integer();
                int chunkZ = in.integer();
                String[] palette = palette(in);
                int count = in.varInt();
                check(count >= 0 && count <= 16, "section count");
                List<Section> sections = new ArrayList<Section>(count);
                for (int i = 0; i < count; i++) {
                    sections.add(section(in, sectionY(in), palette, 0));
                }
                handler.chunk(chunkX, chunkZ, sections);
                break;
            }
            case BLOCKS: {
                int sectionX = in.integer();
                int sectionY = sectionY(in);
                int sectionZ = in.integer();
                String[] palette = palette(in);
                handler.blocks(sectionX, sectionZ, section(in, sectionY, palette, 1));
                break;
            }
            case CREATIVE:
                handler.creative(in.unsignedByte(), in.varInt(), in.string());
                break;
            default:
                break;
        }
    }

    private static int sectionY(Reader in) {
        int y = in.unsignedByte();
        check(y < 16, "section y");
        return y;
    }

    private static String[] palette(Reader in) {
        int size = in.varInt();
        check(size >= 0 && size <= in.remaining(), "palette size");
        String[] palette = new String[size];
        for (int i = 0; i < size; i++) {
            palette[i] = in.string();
        }
        return palette;
    }

    private static Section section(Reader in, int y, String[] palette, int offset) {
        int count = in.varInt();
        check(count >= 0 && count <= SECTION_SIZE, "entry count");
        short[] positions = new short[count];
        String[] states = new String[count];
        for (int i = 0; i < count; i++) {
            int position = in.unsignedByte() << 8 | in.unsignedByte();
            check(position < SECTION_SIZE, "position");
            int index = in.varInt() - offset;
            check(index >= -offset && index < palette.length, "palette index");
            positions[i] = (short) position;
            states[i] = index < 0 ? null : palette[index];
        }
        return new Section(y, positions, states);
    }

    /** A CHUNK payload; the client only needs it to test itself without a server. */
    public static byte[] encodeChunk(int chunkX, int chunkZ, List<Section> sections) {
        Writer out = new Writer();
        out.varInt(CHUNK);
        out.integer(chunkX);
        out.integer(chunkZ);
        List<String> palette = new ArrayList<String>();
        for (Section section : sections) {
            collect(section, palette);
        }
        out.palette(palette);
        out.varInt(sections.size());
        for (Section section : sections) {
            out.write(section.y);
            entries(out, section, palette, 0);
        }
        return out.toByteArray();
    }

    /** A BLOCKS payload; see {@link #encodeChunk}. */
    public static byte[] encodeBlocks(int sectionX, int sectionZ, Section section) {
        Writer out = new Writer();
        out.varInt(BLOCKS);
        out.integer(sectionX);
        out.write(section.y);
        out.integer(sectionZ);
        List<String> palette = new ArrayList<String>();
        collect(section, palette);
        out.palette(palette);
        entries(out, section, palette, 1);
        return out.toByteArray();
    }

    /** A CREATIVE payload; see {@link #encodeChunk}. */
    public static byte[] encodeCreative(int list, int protocol, String version) {
        Writer out = new Writer();
        out.varInt(CREATIVE);
        out.write(list);
        out.varInt(protocol);
        out.string(version);
        return out.toByteArray();
    }

    /** An ITEM payload for the creative inventory packet that follows it. */
    public static byte[] encodeItem(int slot, String block) {
        Writer out = new Writer();
        out.varInt(ITEM);
        out.write(slot >> 8);
        out.write(slot);
        out.string(block);
        return out.toByteArray();
    }

    private static void collect(Section section, List<String> palette) {
        for (String state : section.states) {
            if (state != null && !palette.contains(state)) {
                palette.add(state);
            }
        }
    }

    private static void entries(Writer out, Section section, List<String> palette, int offset) {
        out.varInt(section.positions.length);
        for (int i = 0; i < section.positions.length; i++) {
            out.write(section.positions[i] >> 8);
            out.write(section.positions[i]);
            out.varInt(section.states[i] == null ? 0 : palette.indexOf(section.states[i]) + offset);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new IllegalArgumentException("bad " + what);
        }
    }

    private static final class Reader {
        private final byte[] data;
        private int at;

        Reader(byte[] data) {
            this.data = data;
        }

        int remaining() {
            return data.length - at;
        }

        int unsignedByte() {
            check(at < data.length, "length");
            return data[at++] & 0xFF;
        }

        int integer() {
            return unsignedByte() << 24 | unsignedByte() << 16 | unsignedByte() << 8 | unsignedByte();
        }

        int varInt() {
            int value = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                int b = unsignedByte();
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return value;
                }
            }
            throw new IllegalArgumentException("bad VarInt");
        }

        String string() {
            int length = varInt();
            check(length >= 0 && length <= MAX_STRING_BYTES && length <= remaining(), "string length");
            String value = new String(data, at, length, StandardCharsets.UTF_8);
            at += length;
            return value;
        }
    }

    private static final class Writer extends ByteArrayOutputStream {
        void integer(int value) {
            write(value >> 24);
            write(value >> 16);
            write(value >> 8);
            write(value);
        }

        void varInt(int value) {
            while ((value & ~0x7F) != 0) {
                write(value & 0x7F | 0x80);
                value >>>= 7;
            }
            write(value);
        }

        void palette(List<String> palette) {
            varInt(palette.size());
            for (String state : palette) {
                string(state);
            }
        }

        void string(String value) {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            varInt(bytes.length);
            write(bytes, 0, bytes.length);
        }
    }
}
