package de.ionnetwork.client.capes;

/**
 * A cape as the game can draw it: on a canvas in vanilla's cape layout (64x32, or a power-of-two
 * multiple of it), whatever size the service sent.
 *
 * <p>None of the services sends that layout. OptiFine sends 46x22 (the cape and the elytra, with the
 * unused right and bottom cut off) or twice that, LabyMod only the cape's own 22x17 or a multiple up
 * to sixteen times that, MinecraftCapes the full layout at whatever resolution was uploaded. All of
 * them are the top-left part of the layout, so the image is copied to the top-left of the smallest
 * canvas that holds it.
 */
public final class IonCapeImage {

    /** The widest canvas kept. Anything larger is halved until it fits: that is 2 MB of texture. */
    public static final int MAX_WIDTH = 1024;
    /** Larger than any real cape; an image beyond this is not decoded into a cape at all. */
    public static final int MAX_SOURCE_SIZE = 4096;

    public final int width;
    public final int height;
    /**
     * Whether the image reaches into the layout's elytra area, so it can be drawn on an elytra
     * (1.9+). OptiFine's own test: wider than the canvas is high.
     */
    public final boolean elytra;
    private int[] argb;

    private IonCapeImage(int width, int height, boolean elytra, int[] argb) {
        this.width = width;
        this.height = height;
        this.elytra = elytra;
        this.argb = argb;
    }

    /** The canvas, row by row, or null once {@link #release} was called. */
    public int[] argb() {
        return argb;
    }

    /** Lets go of the pixels once they are a texture; an HD cape is 2 MB of them. */
    public void release() {
        argb = null;
    }

    /**
     * How many of an image's rows are its first frame. MinecraftCapes stacks the frames of an animated
     * cape below each other, each in the full layout (twice as wide as high); any other image is one
     * frame.
     */
    public static int firstFrameRows(int width, int height) {
        boolean strip = width > 0 && width % 64 == 0 && height > width / 2 && height % (width / 2) == 0;
        return strip ? width / 2 : height;
    }

    /**
     * Puts a downloaded image on its canvas.
     *
     * @param argb the image row by row, {@code width * height} pixels
     * @return null when the image cannot be a cape (empty, or absurdly large)
     */
    public static IonCapeImage fit(int[] argb, int width, int height) {
        if (width <= 0 || height <= 0 || width > MAX_SOURCE_SIZE || height > MAX_SOURCE_SIZE || argb.length < width * height) {
            return null;
        }
        int rows = firstFrameRows(width, height);
        int canvasWidth = 64;
        int canvasHeight = 32;
        while (canvasWidth < width || canvasHeight < rows) {
            canvasWidth *= 2;
            canvasHeight *= 2;
        }
        boolean elytra = width > canvasHeight;
        int step = 1;
        while (canvasWidth / step > MAX_WIDTH) {
            step *= 2;
        }
        int outWidth = canvasWidth / step;
        int outHeight = canvasHeight / step;
        int[] out = new int[outWidth * outHeight];
        for (int y = 0; y * step < rows; y++) {
            for (int x = 0; x * step < width; x++) {
                out[y * outWidth + x] = argb[y * step * width + x * step];
            }
        }
        return new IonCapeImage(outWidth, outHeight, elytra, out);
    }
}
