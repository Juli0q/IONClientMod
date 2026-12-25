package de.ionnetwork.client;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class IonBossBarProtocolTest {

    private static final UUID ID = new UUID(0x0102030405060708L, 0x090A0B0C0D0E0F10L);
    private static final UUID OTHER = new UUID(1, 2);
    private static final IonBossBars.TitleText AS_IS = new IonBossBars.TitleText() {
        @Override
        public String of(String titleJson) {
            return titleJson;
        }
    };

    @Before
    public void noBars() {
        IonBossBars.clear();
    }

    /** The same bytes as IONPlugins' IonBossBarContractTest. */
    @Test
    public void anAddIsThe19PacketFieldForField() {
        byte[] expected = {
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, // UUID
            0,                                                     // ADD
            4, '"', 'H', 'i', '"',                                 // title
            0x3F, 0x40, 0, 0,                                      // 0.75
            1,                                                     // blue
            2,                                                     // ten segments
            3,                                                     // flags
        };
        assertArrayEquals(expected, IonBossBarProtocol.add(ID, "\"Hi\"", 0.75f, 1, 2, 3));

        IonBossBarProtocol.Message message = IonBossBarProtocol.decode(expected);
        assertEquals(ID, message.id);
        assertEquals(IonBossBarProtocol.ADD, message.action);
        assertEquals("\"Hi\"", message.title);
        assertEquals(0.75f, message.health, 0);
        assertEquals(1, message.color);
        assertEquals(2, message.notches);
        assertEquals(3, message.flags);
    }

    @Test
    public void theUpdatesCarryOnlyTheirOwnFields() {
        assertEquals(17, IonBossBarProtocol.remove(ID).length);
        assertEquals(0.5f, IonBossBarProtocol.decode(IonBossBarProtocol.health(ID, 0.5f)).health, 0);
        assertEquals("{\"text\":\"\u00e4\"}", IonBossBarProtocol.decode(IonBossBarProtocol.title(ID, "{\"text\":\"\u00e4\"}")).title);
        IonBossBarProtocol.Message style = IonBossBarProtocol.decode(IonBossBarProtocol.style(ID, 6, 4));
        assertEquals(6, style.color);
        assertEquals(4, style.notches);
        assertEquals(0x80, IonBossBarProtocol.decode(IonBossBarProtocol.flags(ID, 0x80)).flags);
    }

    @Test
    public void aBrokenMessageIsNoMessage() {
        byte[] add = IonBossBarProtocol.add(ID, "\"Hi\"", 1, 0, 0, 0);
        for (int length = 0; length < add.length; length++) {
            byte[] cut = new byte[length];
            System.arraycopy(add, 0, cut, 0, length);
            assertNull("cut to " + length, IonBossBarProtocol.decode(cut));
        }
        byte[] unknown = IonBossBarProtocol.remove(ID);
        unknown[16] = 9;
        assertNull(IonBossBarProtocol.decode(unknown));
    }

    @Test
    public void aColourFromANewerServerIsDrawnPink() {
        assertEquals(0, IonBossBarProtocol.decode(IonBossBarProtocol.add(ID, "\"\"", 1, 7, 0, 0)).color);
    }

    @Test
    public void theNotchesCutTheBarAs19Does() {
        assertEquals(0, IonBossBarProtocol.segments(0));
        assertEquals(6, IonBossBarProtocol.segments(1));
        assertEquals(10, IonBossBarProtocol.segments(2));
        assertEquals(12, IonBossBarProtocol.segments(3));
        assertEquals(20, IonBossBarProtocol.segments(4));
        assertEquals(0, IonBossBarProtocol.segments(5));
    }

    @Test
    public void barsStayInTheOrderTheyWereAdded() {
        IonBossBars.handle(IonBossBarProtocol.add(ID, "first", 1, 0, 0, 0), AS_IS, 0);
        IonBossBars.handle(IonBossBarProtocol.add(OTHER, "second", 1, 2, 1, 0), AS_IS, 0);
        IonBossBars.handle(IonBossBarProtocol.title(ID, "renamed"), AS_IS, 0);
        IonBossBars.handle(IonBossBarProtocol.style(ID, 3, 4), AS_IS, 0);

        List<IonBossBars.Bar> bars = new ArrayList<IonBossBars.Bar>(IonBossBars.bars());
        assertEquals(2, bars.size());
        assertEquals("renamed", bars.get(0).title);
        assertEquals(3, bars.get(0).color);
        assertEquals(4, bars.get(0).notches);
        assertEquals("second", bars.get(1).title);

        IonBossBars.handle(IonBossBarProtocol.remove(ID), AS_IS, 0);
        assertEquals(1, IonBossBars.bars().size());
        IonBossBars.clear();
        assertTrue(IonBossBars.isEmpty());
    }

    @Test
    public void anUpdateForABarThatWasNeverAddedIsDropped() {
        IonBossBars.handle(IonBossBarProtocol.health(ID, 0.5f), AS_IS, 0);
        assertTrue(IonBossBars.isEmpty());
    }

    @Test
    public void healthSlidesToItsNewValueInATenthOfASecond() {
        IonBossBars.handle(IonBossBarProtocol.add(ID, "bar", 1, 0, 0, 0), AS_IS, 1000);
        IonBossBars.Bar bar = IonBossBars.bars().iterator().next();
        assertEquals(1, bar.health(1000), 0);

        IonBossBars.handle(IonBossBarProtocol.health(ID, 0.5f), AS_IS, 2000);
        assertEquals(1, bar.health(2000), 0.0001);
        assertEquals(0.75, bar.health(2050), 0.0001);
        assertEquals(0.5, bar.health(2100), 0.0001);
        assertEquals(0.5, bar.health(9000), 0.0001);

        // A health outside 0 to 1 is brought back into it.
        IonBossBars.handle(IonBossBarProtocol.health(ID, 7), AS_IS, 10000);
        assertEquals(1, bar.health(10200), 0);
    }
}
