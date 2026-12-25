package de.ionnetwork.client.game;

import de.ionnetwork.client.IonSettings;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IonZoomTest {

    @After
    public void release() {
        IonZoom.hold(false);
        IonSettings.setZoomLevel(4);
        IonSettings.setZoomScroll(true);
    }

    @Test
    public void nothingChangesUntilTheKeyIsHeld() {
        assertEquals(70.0, IonZoom.fov(70.0), 0.0);
        assertEquals(0.5, IonZoom.sensitivity(0.5), 0.0);
        assertFalse(IonZoom.scroll(1));
    }

    @Test
    public void holdingDividesTheFovAndTheTurnSpeed() {
        IonZoom.hold(true);
        assertEquals(17.5, IonZoom.fov(70.0), 1e-9);
        // Minecraft turns by (0.6 s + 0.2)^3: that cube must come out four times smaller.
        double normal = Math.pow(0.5 * 0.6 + 0.2, 3);
        double zoomed = Math.pow(IonZoom.sensitivity(0.5) * 0.6 + 0.2, 3);
        assertEquals(normal / 4.0, zoomed, 1e-9);
    }

    @Test
    public void theWheelZoomsUntilTheKeyIsLetGo() {
        IonZoom.hold(true);
        assertTrue(IonZoom.scroll(1));
        assertTrue(IonZoom.fov(70.0) < 17.5);
        IonZoom.hold(false);
        IonZoom.hold(true);
        assertEquals(17.5, IonZoom.fov(70.0), 1e-9);
        IonSettings.setZoomScroll(false);
        assertFalse(IonZoom.scroll(1));
    }
}
