package de.ionnetwork.client.capes;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The sizes below are the ones the services really answer with (checked December 2026). */
public class IonCapeImageTest {

    /** An image whose pixel at (x, y) is {@code 0xFF000000 | y << 12 | x}, so every pixel differs. */
    private static int[] numbered(int width, int height) {
        int[] argb = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                argb[y * width + x] = pixel(x, y);
            }
        }
        return argb;
    }

    private static int pixel(int x, int y) {
        return 0xFF000000 | y << 12 | x;
    }

    private static int at(IonCapeImage image, int x, int y) {
        return image.argb()[y * image.width + x];
    }

    @Test
    public void optifineCapeGoesTopLeftOnAVanillaSizedCanvas() {
        IonCapeImage image = IonCapeImage.fit(numbered(46, 22), 46, 22);

        assertEquals(64, image.width);
        assertEquals(32, image.height);
        assertEquals(pixel(0, 0), at(image, 0, 0));
        assertEquals(pixel(45, 21), at(image, 45, 21));
        assertEquals("right of the image stays clear", 0, at(image, 46, 0));
        assertEquals("below the image stays clear", 0, at(image, 0, 22));
    }

    @Test
    public void optifineCapeCarriesItsElytra() {
        assertTrue(IonCapeImage.fit(numbered(46, 22), 46, 22).elytra);
    }

    @Test
    public void labyModCloakIsOnlyTheCapeAndHasNoElytra() {
        IonCapeImage image = IonCapeImage.fit(numbered(22, 17), 22, 17);

        assertEquals(64, image.width);
        assertEquals(32, image.height);
        assertEquals(pixel(21, 16), at(image, 21, 16));
        assertFalse(image.elytra);
    }

    @Test
    public void doubleSizeCapeGetsADoubleSizeCanvas() {
        IonCapeImage image = IonCapeImage.fit(numbered(92, 44), 92, 44);

        assertEquals(128, image.width);
        assertEquals(64, image.height);
        assertEquals(pixel(91, 43), at(image, 91, 43));
        assertTrue(image.elytra);
    }

    @Test
    public void hdLabyModCloakKeepsItsResolution() {
        IonCapeImage image = IonCapeImage.fit(numbered(352, 272), 352, 272);

        assertEquals(1024, image.width);
        assertEquals(512, image.height);
        assertEquals(pixel(351, 271), at(image, 351, 271));
        assertFalse(image.elytra);
    }

    @Test
    public void fullLayoutCapeIsKeptAsItIs() {
        IonCapeImage image = IonCapeImage.fit(numbered(128, 64), 128, 64);

        assertEquals(128, image.width);
        assertEquals(64, image.height);
        assertEquals(pixel(127, 63), at(image, 127, 63));
        assertTrue(image.elytra);
    }

    @Test
    public void animatedStripShowsItsFirstFrame() {
        // MinecraftCapes stacks an animated cape's frames below each other.
        IonCapeImage image = IonCapeImage.fit(numbered(64, 96), 64, 96);

        assertEquals(64, image.width);
        assertEquals(32, image.height);
        assertEquals(pixel(63, 31), at(image, 63, 31));
    }

    @Test
    public void hugeCapeIsHalvedUntilItFits() {
        IonCapeImage image = IonCapeImage.fit(numbered(2048, 1024), 2048, 1024);

        assertEquals(1024, image.width);
        assertEquals(512, image.height);
        assertEquals(pixel(2, 2), at(image, 1, 1));
        assertEquals(pixel(2046, 1022), at(image, 1023, 511));
    }

    @Test
    public void emptyImageIsNoCape() {
        assertNull(IonCapeImage.fit(new int[0], 0, 0));
    }

    @Test
    public void absurdlyLargeImageIsNoCape() {
        assertNull(IonCapeImage.fit(new int[0], 8192, 4096));
    }

    @Test
    public void releaseFreesThePixels() {
        IonCapeImage image = IonCapeImage.fit(numbered(46, 22), 46, 22);

        image.release();

        assertNull(image.argb());
    }
}
