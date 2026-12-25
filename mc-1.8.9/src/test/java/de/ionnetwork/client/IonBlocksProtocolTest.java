package de.ionnetwork.client;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/**
 * Pins the bytes of {@code ionclient:blocks}. The hex strings are the same as in IONPlugins'
 * {@code IonBlocksContractTest}: change one, change both.
 */
public class IonBlocksProtocolTest {

    private static final String CHUNK = "00" + "00000003" + "fffffffe"
            + "02" + "0b6d696e6563726166743a61" + "106d696e6563726166743a625b783d315d"
            + "02" + "00" + "02" + "0000" + "00" + "0fff" + "01"
            + "0f" + "01" + "0123" + "01";
    private static final String BLOCKS = "01" + "ffffffff" + "04" + "00000002"
            + "01" + "0b6d696e6563726166743a61" + "02" + "0010" + "01" + "0011" + "00";
    private static final String CREATIVE = "0201" + "8806" + "0432362e32";

    /** Writes down what it is told. */
    private static final class Log implements IonBlocksProtocol.Handler {
        final StringBuilder text = new StringBuilder();

        @Override
        public void chunk(int chunkX, int chunkZ, List<IonBlocksProtocol.Section> sections) {
            text.append("chunk ").append(chunkX).append(' ').append(chunkZ);
            for (IonBlocksProtocol.Section section : sections) {
                append(section);
            }
        }

        @Override
        public void blocks(int sectionX, int sectionZ, IonBlocksProtocol.Section section) {
            text.append("blocks ").append(sectionX).append(' ').append(sectionZ);
            append(section);
        }

        @Override
        public void creative(int list, int protocol, String version) {
            text.append("creative ").append(list).append(' ').append(protocol).append(' ').append(version);
        }

        private void append(IonBlocksProtocol.Section section) {
            text.append(" | ").append(section.y);
            for (int i = 0; i < section.positions.length; i++) {
                text.append(' ').append(Integer.toHexString(section.positions[i])).append('=').append(section.states[i]);
            }
        }
    }

    @Test
    public void decodesTheServersBytes() {
        assertEquals("chunk 3 -2 | 0 0=minecraft:a fff=minecraft:b[x=1] | 15 123=minecraft:b[x=1]", decode(CHUNK));
        assertEquals("blocks -1 2 | 4 10=minecraft:a 11=null", decode(BLOCKS));
        assertEquals("creative 1 776 26.2", decode(CREATIVE));
    }

    @Test
    public void encodesTheSameBytes() {
        assertEquals(CHUNK, hex(IonBlocksProtocol.encodeChunk(3, -2, Arrays.asList(
                new IonBlocksProtocol.Section(0, new short[]{0, 0xFFF}, new String[]{"minecraft:a", "minecraft:b[x=1]"}),
                new IonBlocksProtocol.Section(15, new short[]{0x123}, new String[]{"minecraft:b[x=1]"})))));
        assertEquals(BLOCKS, hex(IonBlocksProtocol.encodeBlocks(-1, 2,
                new IonBlocksProtocol.Section(4, new short[]{0x10, 0x11}, new String[]{"minecraft:a", null}))));
        assertArrayEquals(bytes(CREATIVE), IonBlocksProtocol.encodeCreative(IonBlocksProtocol.LIST_MODERN, 776, "26.2"));
    }

    @Test
    public void ignoresTypesFromALaterVersion() {
        assertEquals("", decode("7f0102"));
    }

    @Test
    public void namesAnItem() {
        assertEquals("000024176d696e6563726166743a6368657272795f706c616e6b73",
                hex(IonBlocksProtocol.encodeItem(36, "minecraft:cherry_planks")));
        assertEquals("00ffff", hex(IonBlocksProtocol.encodeItem(-1, "")).substring(0, 6));
    }

    @Test
    public void refusesEveryTruncation() {
        for (String whole : new String[]{CHUNK, BLOCKS, CREATIVE}) {
            for (int length = 0; length < whole.length(); length += 2) {
                try {
                    decode(whole.substring(0, length));
                    fail("accepted " + whole.substring(0, length));
                } catch (IllegalArgumentException expected) {
                    // as it should be
                }
            }
        }
    }

    private static String decode(String hex) {
        Log log = new Log();
        IonBlocksProtocol.decode(bytes(hex), log);
        return log.text.toString();
    }

    private static byte[] bytes(String hex) {
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) {
            out.append(String.format("%02x", b));
        }
        return out.toString();
    }
}
