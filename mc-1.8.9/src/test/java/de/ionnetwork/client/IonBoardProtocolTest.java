package de.ionnetwork.client;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class IonBoardProtocolTest {

    /** The same bytes as IONPlugins' IonBoardContractTest. */
    @Test
    public void aTeamIsItsNameItsPrefixAndItsSuffix() {
        byte[] expected = {0, 2, 't', '1', 3, (byte) 0xC2, (byte) 0xA7, 'a', 0};
        assertArrayEquals(expected, IonBoardProtocol.team("t1", "\u00a7a", ""));

        IonBoardProtocol.Message message = IonBoardProtocol.decode(expected);
        assertEquals(IonBoardProtocol.TEAM, message.type);
        assertEquals("t1", message.name);
        assertEquals("\u00a7a", message.first);
        assertEquals("", message.second);
    }

    @Test
    public void anObjectiveIsItsNameAndItsTitle() {
        byte[] expected = {1, 1, 'o', 2, 'I', 'O'};
        assertArrayEquals(expected, IonBoardProtocol.objective("o", "IO"));

        IonBoardProtocol.Message message = IonBoardProtocol.decode(expected);
        assertEquals(IonBoardProtocol.OBJECTIVE, message.type);
        assertEquals("o", message.name);
        assertEquals("IO", message.first);
        assertNull(message.second);
    }

    @Test
    public void textPastA127ByteLengthSurvives() {
        StringBuilder line = new StringBuilder();
        for (int index = 0; index < 300; index++) {
            line.append('\u00e4');
        }
        assertEquals(line.toString(), IonBoardProtocol.decode(IonBoardProtocol.team("team", line.toString(), "")).first);
    }

    @Test
    public void aBrokenMessageIsNoMessage() {
        byte[] team = IonBoardProtocol.team("t1", "prefix", "suffix");
        for (int length = 0; length < team.length; length++) {
            byte[] cut = new byte[length];
            System.arraycopy(team, 0, cut, 0, length);
            assertNull("cut to " + length, IonBoardProtocol.decode(cut));
        }
        assertNull(IonBoardProtocol.decode(new byte[] {9, 0}));
        assertNull(IonBoardProtocol.decode(null));
    }
}
