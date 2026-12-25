package de.ionnetwork.client;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class IonGameProtocolTest {

    /** The same bytes as IONPlugins' IonGameContractTest. */
    @Test
    public void aTimerIsItsIdItsLabelTheTimeLeftTheIntervalAndItsFlags() {
        byte[] expected = {0, 1, 'g', 4, 'G', 'o', 'l', 'd', (byte) 0xDC, 0x0B, (byte) 0xE0, (byte) 0xD4, 0x03, 1};
        assertArrayEquals(expected, IonGameProtocol.timer("g", "Gold", 1500, 60000, true));

        IonGameProtocol.Message message = IonGameProtocol.decode(expected);
        assertEquals(IonGameProtocol.TIMER, message.type);
        assertEquals("g", message.id);
        assertEquals("Gold", message.label);
        assertEquals(1500, message.millisLeft);
        assertEquals(60000, message.intervalMillis);
        assertTrue(message.paused);
        assertFalse(IonGameProtocol.decode(IonGameProtocol.timer("g", "Gold", 1500, 0, false)).paused);
    }

    @Test
    public void aRemovalIsTheTimersId() {
        byte[] expected = {1, 2, 'g', '1'};
        assertArrayEquals(expected, IonGameProtocol.remove("g1"));
        assertEquals("g1", IonGameProtocol.decode(expected).id);
    }

    @Test
    public void resourcesAreACountAndThatManyItemNames() {
        byte[] expected = {2, 2, 1, 'a', 2, 'b', 'c'};
        assertArrayEquals(expected, IonGameProtocol.resources(Arrays.asList("a", "bc")));
        assertEquals(Arrays.asList("a", "bc"), IonGameProtocol.decode(expected).items);
        assertEquals(Collections.emptyList(), IonGameProtocol.decode(new byte[] {2, 0}).items);
    }

    @Test
    public void kitItemsAreHowManyOfHowManyAndWhetherMoreCome() {
        byte[] expected = {3, 3, 8, 1};
        assertArrayEquals(expected, IonGameProtocol.kit(3, 8, true));
        IonGameProtocol.Message message = IonGameProtocol.decode(expected);
        assertEquals(3, message.kitItems);
        assertEquals(8, message.mostKitItems);
        assertTrue(message.chargeEnded);
        assertFalse(IonGameProtocol.decode(IonGameProtocol.kit(3, 8, false)).chargeEnded);
    }

    @Test
    public void statsAreSixNumbersOrNone() {
        byte[] expected = {4, 1, 5, 2, 40, 17, (byte) 0x9C, 0x03, 3};
        assertArrayEquals(expected, IonGameProtocol.stats(5, 2, 40, 17, 412, 3));
        IonGameProtocol.Message message = IonGameProtocol.decode(expected);
        assertTrue(message.shown);
        assertEquals(5, message.kills);
        assertEquals(2, message.deaths);
        assertEquals(40, message.shots);
        assertEquals(17, message.hits);
        assertEquals(412, message.longestTenths);
        assertEquals(3, message.streak);

        assertArrayEquals(new byte[] {4, 0}, IonGameProtocol.noStats());
        assertFalse(IonGameProtocol.decode(new byte[] {4, 0}).shown);
    }

    @Test
    public void aHitIsItsDistanceAndWhetherAKitItemDidIt() {
        byte[] expected = {5, (byte) 0x9C, 0x03, 1};
        assertArrayEquals(expected, IonGameProtocol.hit(412, true));
        IonGameProtocol.Message message = IonGameProtocol.decode(expected);
        assertEquals(412, message.distanceTenths);
        assertTrue(message.kitItem);
        assertFalse(IonGameProtocol.decode(IonGameProtocol.hit(412, false)).kitItem);
    }

    @Test
    public void damageIsTheYawThatFacesWhereItCameFrom() {
        byte[] expected = {6, (byte) 0x8E, 0x02};
        assertArrayEquals(expected, IonGameProtocol.damage(270));
        assertEquals(270, IonGameProtocol.decode(expected).yaw);
    }

    @Test
    public void aBrokenMessageIsNoMessage() {
        for (byte[] whole : new byte[][] {IonGameProtocol.timer("g", "Gold", 1500, 60000, true), IonGameProtocol.remove("g1"),
                IonGameProtocol.resources(Arrays.asList("a", "bc")), IonGameProtocol.kit(3, 8, true),
                IonGameProtocol.stats(5, 2, 40, 17, 412, 3), IonGameProtocol.hit(412, true), IonGameProtocol.damage(270)}) {
            for (int length = 0; length < whole.length; length++) {
                assertNull("cut to " + length, IonGameProtocol.decode(Arrays.copyOf(whole, length)));
            }
        }
        assertNull(IonGameProtocol.decode(new byte[] {9, 0}));
        assertNull(IonGameProtocol.decode(null));
        // A count no message could hold.
        assertNull(IonGameProtocol.decode(new byte[] {2, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x07}));
    }

    /** What a later server adds at the end must not cost an older client the message. */
    @Test
    public void bytesAfterAMessageAreIgnored() {
        assertEquals("g1", IonGameProtocol.decode(new byte[] {1, 2, 'g', '1', 5, 5}).id);
    }
}
