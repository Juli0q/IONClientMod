package de.ionnetwork.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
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
 *   0x03 TALL_CHUNK  Int chunk x, Int chunk z, Byte lowest section, Byte highest section + 1, VarInt
 *                palette size, palette: VarInt 1.8 block (id &lt;&lt; 4 | data), String modern name or "";
 *                VarInt section count, sections: Byte section y, Byte flags, then what the flags say:
 *                4096 palette indexes (Byte up to 256 entries, else Short), sky light, block light
 *   0x04 TALL_BLOCKS Int section x, Byte section y, Int section z, palette as in TALL_CHUNK,
 *                VarInt entry count, entries: Short position, VarInt palette index
 *   0x05 TALL_LIGHT  Int chunk x, Int chunk z, VarInt section count, sections as in TALL_CHUNK, without blocks
 * client to server
 *   0x00 ITEM    Short slot, String block ({@code minecraft:cherry_planks})
 * </pre>
 * CHUNK replaces everything known about the chunk and follows its chunk packet; BLOCKS follows the
 * block changes it describes. A position is {@code y << 8 | z << 4 | x} within the section.
 *
 * <p>The TALL messages carry the sections 1.8 has no room for, below y 0 and from y 256 up, to clients that
 * declare {@link IonClientHello#CAPABILITY_TALL_WORLDS}. TALL_CHUNK replaces all of them for the chunk and
 * follows its chunk packet; a section it leaves out is empty and open to the sky. Flags are bit 0 for
 * blocks, bits 1-2 for the sky light and bits 3-4 for the block light ({@link #LIGHT_ARRAY} and the ones
 * beside it); an array is 2048 bytes as in the chunk format.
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

    public static final int TALL_CHUNK = 0x03;
    public static final int TALL_BLOCKS = 0x04;
    public static final int TALL_LIGHT = 0x05;

    /** The sections the TALL messages can carry, besides 1.8's own 0 to 15: y -64 to 319. */
    public static final int TALL_MIN_SECTION = -4;
    public static final int TALL_MAX_SECTION = 20;

    /** The server did not say. */
    public static final int LIGHT_UNKNOWN = 0;
    public static final int LIGHT_ARRAY = 1;
    /** 0 everywhere. */
    public static final int LIGHT_DARK = 2;
    /** 15 everywhere. */
    public static final int LIGHT_FULL = 3;
    public static final int LIGHT_BYTES = 2048;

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

        void tallChunk(int chunkX, int chunkZ, int minSection, int maxSection, List<TallSection> sections);

        /** Single blocks of a tall section; {@code legacy} is what 1.8 has there, {@code section} names the modern ones. */
        void tallBlocks(int sectionX, int sectionZ, Section section, char[] legacy);

        void tallLight(int chunkX, int chunkZ, List<TallSection> sections);
    }

    /** A section 1.8 has no room for. */
    public static final class TallSection {
        public final int y;
        /** 1.8 blocks as the chunk format has them (id &lt;&lt; 4 | data), or null when there are none. */
        public final char[] legacy;
        /** The modern blocks among them, or null when there are none. */
        public final Section modern;
        public final int skyMode;
        public final byte[] sky;
        public final int blockMode;
        public final byte[] block;

        TallSection(int y, char[] legacy, Section modern, int skyMode, byte[] sky, int blockMode, byte[] block) {
            this.y = y;
            this.legacy = legacy;
            this.modern = modern;
            this.skyMode = skyMode;
            this.sky = sky;
            this.blockMode = blockMode;
            this.block = block;
        }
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
            case TALL_CHUNK: {
                int chunkX = in.integer();
                int chunkZ = in.integer();
                int min = in.signedByte();
                int max = in.signedByte();
                check(min >= TALL_MIN_SECTION && min <= 0 && max >= 16 && max <= TALL_MAX_SECTION, "height");
                TallPalette palette = new TallPalette(in);
                handler.tallChunk(chunkX, chunkZ, min, max, tallSections(in, palette));
                break;
            }
            case TALL_BLOCKS: {
                int sectionX = in.integer();
                int sectionY = tallSectionY(in);
                int sectionZ = in.integer();
                TallPalette palette = new TallPalette(in);
                int count = in.varInt();
                check(count >= 0 && count <= SECTION_SIZE, "entry count");
                short[] positions = new short[count];
                String[] names = new String[count];
                char[] legacy = new char[count];
                for (int i = 0; i < count; i++) {
                    int position = in.unsignedByte() << 8 | in.unsignedByte();
                    check(position < SECTION_SIZE, "position");
                    int index = palette.check(in.varInt());
                    positions[i] = (short) position;
                    names[i] = palette.names[index];
                    legacy[i] = palette.legacy[index];
                }
                handler.tallBlocks(sectionX, sectionZ, new Section(sectionY, positions, names), legacy);
                break;
            }
            case TALL_LIGHT: {
                int chunkX = in.integer();
                int chunkZ = in.integer();
                handler.tallLight(chunkX, chunkZ, tallSections(in, null));
                break;
            }
            default:
                break;
        }
    }

    /** What the cells of the TALL messages point to: a 1.8 block and the modern name, null for a 1.8 block. */
    private static final class TallPalette {
        final char[] legacy;
        final String[] names;

        TallPalette(Reader in) {
            int size = in.varInt();
            IonBlocksProtocol.check(size >= 0 && size <= in.remaining(), "palette size");
            legacy = new char[size];
            names = new String[size];
            for (int i = 0; i < size; i++) {
                int block = in.varInt();
                IonBlocksProtocol.check(block >= 0 && block <= 0xFFFF, "1.8 block");
                legacy[i] = (char) block;
                String name = in.string();
                names[i] = name.isEmpty() ? null : name;
            }
        }

        int check(int index) {
            IonBlocksProtocol.check(index >= 0 && index < legacy.length, "palette index");
            return index;
        }
    }

    private static int tallSectionY(Reader in) {
        int y = in.signedByte();
        check(y >= TALL_MIN_SECTION && y < TALL_MAX_SECTION && (y < 0 || y >= 16), "tall section y");
        return y;
    }

    private static List<TallSection> tallSections(Reader in, TallPalette palette) {
        int count = in.varInt();
        check(count >= 0 && count <= TALL_MAX_SECTION - TALL_MIN_SECTION - 16, "section count");
        List<TallSection> sections = new ArrayList<TallSection>(count);
        for (int i = 0; i < count; i++) {
            int y = tallSectionY(in);
            int flags = in.unsignedByte();
            char[] legacy = null;
            Section modern = null;
            if ((flags & 1) != 0) {
                check(palette != null, "flags");
                legacy = new char[SECTION_SIZE];
                short[] positions = new short[SECTION_SIZE];
                String[] names = new String[SECTION_SIZE];
                int named = 0;
                for (int cell = 0; cell < SECTION_SIZE; cell++) {
                    int index = palette.legacy.length > 256 ? in.unsignedByte() << 8 | in.unsignedByte() : in.unsignedByte();
                    legacy[cell] = palette.legacy[palette.check(index)];
                    if (palette.names[index] != null) {
                        positions[named] = (short) cell;
                        names[named++] = palette.names[index];
                    }
                }
                modern = named == 0 ? null : new Section(y, Arrays.copyOf(positions, named), Arrays.copyOf(names, named));
            }
            int skyMode = flags >> 1 & 3;
            int blockMode = flags >> 3 & 3;
            byte[] sky = skyMode == LIGHT_ARRAY ? in.bytes(LIGHT_BYTES) : null;
            byte[] block = blockMode == LIGHT_ARRAY ? in.bytes(LIGHT_BYTES) : null;
            sections.add(new TallSection(y, legacy, modern, skyMode, sky, blockMode, block));
        }
        return sections;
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

        int signedByte() {
            return (byte) unsignedByte();
        }

        byte[] bytes(int length) {
            check(length <= remaining(), "length");
            at += length;
            return Arrays.copyOfRange(data, at - length, at);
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
