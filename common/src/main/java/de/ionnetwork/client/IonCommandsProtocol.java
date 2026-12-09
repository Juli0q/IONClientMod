package de.ionnetwork.client;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * The {@value #CHANNEL} plugin channel: what a 1.8 client needs from the server to offer the 1.13+
 * command line (the command tree, server-side suggestions) and the chat length the server accepts.
 *
 * <p>Vanilla cannot carry any of this to a 1.8 client. A 1.20 server sends its command tree in a
 * packet ViaBackwards drops for 1.8, and turns suggestions into a bare list of words; a 1.8.8 server
 * has neither. The server sends this channel only to clients whose hello declares
 * {@link IonClientHello#CAPABILITY_COMMANDS}.
 *
 * <p>Every message starts with a type byte. Strings are a VarInt byte length and UTF-8.
 * <pre>
 * server to client
 *   0x00 INFO         VarInt format, VarInt max chat length
 *   0x01 TREE_PART    VarInt format, VarInt tree id, VarInt part, VarInt part count, rest: part bytes
 *   0x02 SUGGESTIONS  VarInt request id, VarInt start, VarInt length, VarInt count,
 *                     count x (String text, Boolean has tooltip, [String tooltip])
 * client to server
 *   0x00 SUGGEST      VarInt request id, String text up to the cursor, with or without its '/'
 * </pre>
 * The parts of one tree id, joined in order, are the deflated tree. Parts keep each message under
 * {@link #MAX_PART_SIZE} bytes, which every server and proxy in between passes (1.8 Bukkit refuses
 * plugin messages over 32766 bytes). The tree is a node list, as in 1.13's command packet:
 * <pre>
 *   VarInt node count, nodes, VarInt root index
 *   node: Byte flags (TYPE_MASK, FLAG_EXECUTABLE, FLAG_REDIRECT, FLAG_ASK_SERVER),
 *         VarInt child count, child indices, [VarInt redirect target],
 *         literal and argument: String name,
 *         argument: String parser id ("brigadier:integer", "minecraft:entity"), VarInt property length,
 *                   properties (the vanilla encoding for brigadier:*, opaque otherwise), Byte shape
 * </pre>
 * Suggestion ranges count from the start of the text the client sent, including its '/'.
 *
 * <p>The server side of this contract is {@code IonCommandsContract} in IONPlugins'
 * {@code core/utilities}; the two are kept in step by hand and both tests pin the same bytes.
 * Pure Java 8, no Minecraft imports.
 */
public final class IonCommandsProtocol {

    public static final String CHANNEL = "ionclient:cmds";
    public static final int FORMAT_VERSION = 1;

    /** What a server that never says otherwise accepts: the 1.8 limit. */
    public static final int VANILLA_CHAT_LENGTH = 100;
    /** The most any ION server accepts, the 1.11+ limit. */
    public static final int MAX_CHAT_LENGTH = 256;

    public static final int MAX_PART_SIZE = 30000;
    /** A tree that inflates past this is refused, so a broken server cannot exhaust memory. */
    public static final int MAX_TREE_SIZE = 8 * 1024 * 1024;
    private static final int MAX_STRING_BYTES = 32767;

    public static final byte S2C_INFO = 0x00;
    public static final byte S2C_TREE_PART = 0x01;
    public static final byte S2C_SUGGESTIONS = 0x02;
    public static final byte C2S_SUGGEST = 0x00;

    public static final int TYPE_MASK = 0x03;
    public static final int TYPE_ROOT = 0;
    public static final int TYPE_LITERAL = 1;
    public static final int TYPE_ARGUMENT = 2;
    public static final int FLAG_EXECUTABLE = 0x04;
    public static final int FLAG_REDIRECT = 0x08;
    /** The argument's suggestions come from the server. */
    public static final int FLAG_ASK_SERVER = 0x10;

    /**
     * How much input an argument takes, for parsers the client does not know. A word ends at a space
     * outside quotes and brackets, so selectors, NBT and JSON count as one.
     */
    public static final int SHAPE_WORD = 0;
    /** One word, or a quoted string with spaces. */
    public static final int SHAPE_PHRASE = 1;
    /** The rest of the input. */
    public static final int SHAPE_GREEDY = 2;
    /** Two words (a column or a rotation). */
    public static final int SHAPE_TWO_WORDS = 3;
    /** Three words (block positions and vectors). */
    public static final int SHAPE_THREE_WORDS = 4;

    private IonCommandsProtocol() {
    }

    // -- model --

    /** One node of the tree. */
    public static final class Node {
        public final int flags;
        public final int[] children;
        /** Index of the redirect target, or -1. */
        public final int redirect;
        /** Null for the root. */
        public final String name;
        /** Null unless an argument. */
        public final String parser;
        public final byte[] properties;
        public final int shape;

        public Node(int flags, int[] children, int redirect, String name, String parser, byte[] properties, int shape) {
            this.flags = flags;
            this.children = children;
            this.redirect = redirect;
            this.name = name;
            this.parser = parser;
            this.properties = properties;
            this.shape = shape;
        }

        public int type() {
            return flags & TYPE_MASK;
        }

        public boolean executable() {
            return (flags & FLAG_EXECUTABLE) != 0;
        }

        public boolean asksServer() {
            return (flags & FLAG_ASK_SERVER) != 0;
        }
    }

    /** A decoded tree: its nodes and which of them is the root. */
    public static final class Tree {
        public final List<Node> nodes;
        public final int root;

        public Tree(List<Node> nodes, int root) {
            this.nodes = nodes;
            this.root = root;
        }
    }

    /** One suggestion the server sent. */
    public static final class Suggestion {
        public final String text;
        /** Plain text, or null. */
        public final String tooltip;

        public Suggestion(String text, String tooltip) {
            this.text = text;
            this.tooltip = tooltip;
        }
    }

    /** A SUGGESTIONS message. */
    public static final class Suggestions {
        public final int id;
        public final int start;
        public final int length;
        public final List<Suggestion> entries;

        public Suggestions(int id, int start, int length, List<Suggestion> entries) {
            this.id = id;
            this.start = start;
            this.length = length;
            this.entries = entries;
        }
    }

    /** A TREE_PART message. */
    public static final class TreePart {
        public final int treeId;
        public final int part;
        public final int count;
        public final byte[] bytes;

        public TreePart(int treeId, int part, int count, byte[] bytes) {
            this.treeId = treeId;
            this.part = part;
            this.count = count;
            this.bytes = bytes;
        }
    }

    // -- client to server --

    public static byte[] encodeSuggest(int id, String text) {
        Writer out = new Writer();
        out.write(C2S_SUGGEST);
        out.varInt(id);
        out.string(text);
        return out.toByteArray();
    }

    // -- server to client: decoding. Every method returns null for anything malformed. --

    /** The message type, or -1 for an empty payload. */
    public static int typeOf(byte[] payload) {
        return payload == null || payload.length == 0 ? -1 : payload[0];
    }

    /** The max chat length of an INFO message, clamped to [{@value #VANILLA_CHAT_LENGTH}, {@value #MAX_CHAT_LENGTH}]. */
    public static Integer decodeInfo(byte[] payload) {
        Reader in = new Reader(payload, 1);
        Integer format = in.varInt();
        Integer length = in.varInt();
        if (format == null || format < FORMAT_VERSION || length == null) {
            return null;
        }
        return Math.max(VANILLA_CHAT_LENGTH, Math.min(MAX_CHAT_LENGTH, length));
    }

    public static TreePart decodeTreePart(byte[] payload) {
        Reader in = new Reader(payload, 1);
        Integer format = in.varInt();
        Integer treeId = in.varInt();
        Integer part = in.varInt();
        Integer count = in.varInt();
        if (format == null || format < FORMAT_VERSION || treeId == null || part == null || count == null
                || count < 1 || part < 0 || part >= count) {
            return null;
        }
        return new TreePart(treeId, part, count, in.rest());
    }

    public static Suggestions decodeSuggestions(byte[] payload) {
        Reader in = new Reader(payload, 1);
        Integer id = in.varInt();
        Integer start = in.varInt();
        Integer length = in.varInt();
        Integer count = in.varInt();
        if (id == null || start == null || length == null || count == null || start < 0 || length < 0 || count < 0) {
            return null;
        }
        List<Suggestion> entries = new ArrayList<Suggestion>(Math.min(count, 1024));
        for (int i = 0; i < count; i++) {
            String text = in.string();
            Boolean hasTooltip = in.bool();
            if (text == null || hasTooltip == null) {
                return null;
            }
            String tooltip = null;
            if (hasTooltip) {
                tooltip = in.string();
                if (tooltip == null) {
                    return null;
                }
            }
            entries.add(new Suggestion(text, tooltip));
        }
        return new Suggestions(id, start, length, entries);
    }

    /** Inflates joined tree parts and decodes the tree, or null when it is malformed. */
    public static Tree decodeTree(byte[] deflated) {
        byte[] raw = inflate(deflated);
        if (raw == null) {
            return null;
        }
        Reader in = new Reader(raw, 0);
        Integer count = in.varInt();
        if (count == null || count < 1 || count > raw.length) {
            return null;
        }
        List<Node> nodes = new ArrayList<Node>(count);
        for (int i = 0; i < count; i++) {
            Node node = readNode(in, count);
            if (node == null) {
                return null;
            }
            nodes.add(node);
        }
        Integer root = in.varInt();
        if (root == null || root < 0 || root >= count || nodes.get(root).type() != TYPE_ROOT) {
            return null;
        }
        return new Tree(nodes, root);
    }

    private static Node readNode(Reader in, int count) {
        Byte flagByte = in.readByte();
        Integer childCount = in.varInt();
        if (flagByte == null || childCount == null || childCount < 0 || childCount > count) {
            return null;
        }
        int flags = flagByte & 0xFF;
        int type = flags & TYPE_MASK;
        if (type > TYPE_ARGUMENT) {
            return null;
        }
        int[] children = new int[childCount];
        for (int i = 0; i < childCount; i++) {
            Integer child = in.varInt();
            if (child == null || child < 0 || child >= count) {
                return null;
            }
            children[i] = child;
        }
        int redirect = -1;
        if ((flags & FLAG_REDIRECT) != 0) {
            Integer target = in.varInt();
            if (target == null || target < 0 || target >= count) {
                return null;
            }
            redirect = target;
        }
        String name = null;
        String parser = null;
        byte[] properties = new byte[0];
        int shape = SHAPE_WORD;
        if (type != TYPE_ROOT) {
            name = in.string();
            if (name == null || name.isEmpty()) {
                return null;
            }
        }
        if (type == TYPE_ARGUMENT) {
            parser = in.string();
            Integer length = in.varInt();
            if (parser == null || length == null || length < 0) {
                return null;
            }
            properties = in.bytes(length);
            Byte shapeByte = in.readByte();
            if (properties == null || shapeByte == null) {
                return null;
            }
            shape = shapeByte;
        }
        return new Node(flags, children, redirect, name, parser, properties, shape);
    }

    // -- server to client: encoding, for tests and tools; the server has its own copy --

    public static byte[] encodeInfo(int maxChatLength) {
        Writer out = new Writer();
        out.write(S2C_INFO);
        out.varInt(FORMAT_VERSION);
        out.varInt(maxChatLength);
        return out.toByteArray();
    }

    public static byte[] encodeTree(Tree tree) {
        return deflate(encodeTreeRaw(tree));
    }

    /** The tree before compression. */
    static byte[] encodeTreeRaw(Tree tree) {
        Writer out = new Writer();
        out.varInt(tree.nodes.size());
        for (Node node : tree.nodes) {
            out.write(node.flags);
            out.varInt(node.children.length);
            for (int child : node.children) {
                out.varInt(child);
            }
            if ((node.flags & FLAG_REDIRECT) != 0) {
                out.varInt(node.redirect);
            }
            if (node.type() != TYPE_ROOT) {
                out.string(node.name);
            }
            if (node.type() == TYPE_ARGUMENT) {
                out.string(node.parser);
                out.varInt(node.properties.length);
                out.write(node.properties, 0, node.properties.length);
                out.write(node.shape);
            }
        }
        out.varInt(tree.root);
        return out.toByteArray();
    }

    /** The TREE_PART messages for a deflated tree. */
    public static List<byte[]> encodeTreeParts(int treeId, byte[] deflated) {
        int count = Math.max(1, (deflated.length + MAX_PART_SIZE - 1) / MAX_PART_SIZE);
        List<byte[]> parts = new ArrayList<byte[]>(count);
        for (int part = 0; part < count; part++) {
            int from = part * MAX_PART_SIZE;
            int to = Math.min(deflated.length, from + MAX_PART_SIZE);
            Writer out = new Writer();
            out.write(S2C_TREE_PART);
            out.varInt(FORMAT_VERSION);
            out.varInt(treeId);
            out.varInt(part);
            out.varInt(count);
            out.write(deflated, from, to - from);
            parts.add(out.toByteArray());
        }
        return parts;
    }

    public static byte[] encodeSuggestions(Suggestions suggestions) {
        Writer out = new Writer();
        out.write(S2C_SUGGESTIONS);
        out.varInt(suggestions.id);
        out.varInt(suggestions.start);
        out.varInt(suggestions.length);
        out.varInt(suggestions.entries.size());
        for (Suggestion entry : suggestions.entries) {
            out.string(entry.text);
            out.write(entry.tooltip != null ? 1 : 0);
            if (entry.tooltip != null) {
                out.string(entry.tooltip);
            }
        }
        return out.toByteArray();
    }

    // -- compression --

    static byte[] deflate(byte[] raw) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(raw);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length / 4 + 16);
            byte[] buffer = new byte[8192];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    static byte[] inflate(byte[] deflated) {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(deflated);
            ByteArrayOutputStream out = new ByteArrayOutputStream(deflated.length * 4 + 16);
            byte[] buffer = new byte[8192];
            while (!inflater.finished()) {
                int n = inflater.inflate(buffer);
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    return null;
                }
                out.write(buffer, 0, n);
                if (out.size() > MAX_TREE_SIZE) {
                    return null;
                }
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            return null;
        } finally {
            inflater.end();
        }
    }

    // -- VarInt and string encoding, bounds-checked so no payload can throw --

    static final class Writer extends ByteArrayOutputStream {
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

    static final class Reader {
        private final byte[] bytes;
        private int position;

        Reader(byte[] bytes, int position) {
            this.bytes = bytes == null ? new byte[0] : bytes;
            this.position = position;
        }

        Integer varInt() {
            int value = 0;
            int shift = 0;
            while (true) {
                if (position >= bytes.length || shift > 28) {
                    return null;
                }
                int b = bytes[position++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return value;
                }
                shift += 7;
            }
        }

        Byte readByte() {
            return position < bytes.length ? bytes[position++] : null;
        }

        Boolean bool() {
            Byte b = readByte();
            return b == null ? null : b != 0;
        }

        byte[] bytes(int length) {
            if (length < 0 || position + length > bytes.length) {
                return null;
            }
            byte[] out = Arrays.copyOfRange(bytes, position, position + length);
            position += length;
            return out;
        }

        String string() {
            Integer length = varInt();
            if (length == null || length > MAX_STRING_BYTES) {
                return null;
            }
            byte[] raw = bytes(length);
            return raw == null ? null : new String(raw, StandardCharsets.UTF_8);
        }

        byte[] rest() {
            byte[] out = Arrays.copyOfRange(bytes, Math.min(position, bytes.length), bytes.length);
            position = bytes.length;
            return out;
        }
    }
}
