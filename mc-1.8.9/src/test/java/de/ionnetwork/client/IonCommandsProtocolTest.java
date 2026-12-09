package de.ionnetwork.client;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Pins the bytes of the {@code ionclient:cmds} channel. IONPlugins' {@code IonCommandsContractTest}
 * pins the same hex strings: change one, change both.
 */
public class IonCommandsProtocolTest {

    /** /tp &lt;target&gt; with /teleport redirecting to /tp. */
    static IonCommandsProtocol.Tree sampleTree() {
        return new IonCommandsProtocol.Tree(Arrays.asList(
                new IonCommandsProtocol.Node(IonCommandsProtocol.TYPE_ROOT, new int[]{1, 3}, -1, null, null, new byte[0], 0),
                new IonCommandsProtocol.Node(IonCommandsProtocol.TYPE_LITERAL | IonCommandsProtocol.FLAG_EXECUTABLE,
                        new int[]{2}, -1, "tp", null, new byte[0], 0),
                new IonCommandsProtocol.Node(IonCommandsProtocol.TYPE_ARGUMENT | IonCommandsProtocol.FLAG_EXECUTABLE
                        | IonCommandsProtocol.FLAG_ASK_SERVER, new int[0], -1, "target", "minecraft:entity", new byte[]{1},
                        IonCommandsProtocol.SHAPE_WORD),
                new IonCommandsProtocol.Node(IonCommandsProtocol.TYPE_LITERAL | IonCommandsProtocol.FLAG_REDIRECT,
                        new int[0], 1, "teleport", null, new byte[0], 0)), 0);
    }

    static final String SAMPLE_TREE_HEX = "04" + "00020103" + "050102027470"
            + "16000674617267657410" + "6d696e6563726166743a656e74697479" + "010100"
            + "0900010874656c65706f7274" + "00";

    @Test
    public void treeBytes() {
        assertEquals(SAMPLE_TREE_HEX, hex(IonCommandsProtocol.encodeTreeRaw(sampleTree())));
    }

    @Test
    public void treeRoundTrip() {
        IonCommandsProtocol.Tree tree = IonCommandsProtocol.decodeTree(IonCommandsProtocol.encodeTree(sampleTree()));
        assertEquals(4, tree.nodes.size());
        assertEquals(0, tree.root);
        assertEquals("teleport", tree.nodes.get(3).name);
        assertEquals(1, tree.nodes.get(3).redirect);
        assertEquals("minecraft:entity", tree.nodes.get(2).parser);
        assertArrayEquals(new byte[]{1}, tree.nodes.get(2).properties);
    }

    @Test
    public void infoBytesAndClamp() {
        assertEquals("00018002", hex(IonCommandsProtocol.encodeInfo(256)));
        assertEquals(Integer.valueOf(256), IonCommandsProtocol.decodeInfo(IonCommandsProtocol.encodeInfo(256)));
        assertEquals(Integer.valueOf(256), IonCommandsProtocol.decodeInfo(IonCommandsProtocol.encodeInfo(5000)));
        assertEquals(Integer.valueOf(100), IonCommandsProtocol.decodeInfo(IonCommandsProtocol.encodeInfo(10)));
        assertNull(IonCommandsProtocol.decodeInfo(new byte[]{0}));
    }

    @Test
    public void suggestionsBytes() {
        IonCommandsProtocol.Suggestions message = new IonCommandsProtocol.Suggestions(7, 4, 2, Arrays.asList(
                new IonCommandsProtocol.Suggestion("Alice", null),
                new IonCommandsProtocol.Suggestion("Bob", "a tip")));
        String hex = "02" + "07" + "04" + "02" + "02" + "05416c69636500" + "03426f6201" + "056120746970";
        assertEquals(hex, hex(IonCommandsProtocol.encodeSuggestions(message)));
        IonCommandsProtocol.Suggestions decoded = IonCommandsProtocol.decodeSuggestions(unhex(hex));
        assertEquals("Bob", decoded.entries.get(1).text);
        assertEquals("a tip", decoded.entries.get(1).tooltip);
        assertNull(decoded.entries.get(0).tooltip);
    }

    @Test
    public void suggestBytes() {
        assertEquals("0003062f747020416c", hex(IonCommandsProtocol.encodeSuggest(3, "/tp Al")));
    }

    @Test
    public void treeSplitsIntoParts() {
        byte[] big = new byte[IonCommandsProtocol.MAX_PART_SIZE * 2 + 5];
        for (int i = 0; i < big.length; i++) {
            big[i] = (byte) (i * 31);
        }
        List<byte[]> parts = IonCommandsProtocol.encodeTreeParts(9, big);
        assertEquals(3, parts.size());
        IonCommandsProtocol.TreePart last = IonCommandsProtocol.decodeTreePart(parts.get(2));
        assertEquals(9, last.treeId);
        assertEquals(2, last.part);
        assertEquals(3, last.count);
        assertEquals(5, last.bytes.length);
        for (byte[] part : parts) {
            assertEquals(true, part.length <= IonCommandsProtocol.MAX_PART_SIZE + 16);
        }
    }

    @Test
    public void malformedInputIsRefused() {
        assertNull(IonCommandsProtocol.decodeTree(new byte[]{1, 2, 3}));
        assertNull(IonCommandsProtocol.decodeTree(IonCommandsProtocol.deflate(new byte[]{1, 0, 0, 5})));
        assertNull(IonCommandsProtocol.decodeSuggestions(new byte[]{2, 1, 0, 0, 5}));
        assertNull(IonCommandsProtocol.decodeTreePart(new byte[]{1, 1, 0, 3, 2}));
    }

    static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) {
            out.append(String.format("%02x", b & 0xFF));
        }
        return out.toString();
    }

    static byte[] unhex(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }
}
