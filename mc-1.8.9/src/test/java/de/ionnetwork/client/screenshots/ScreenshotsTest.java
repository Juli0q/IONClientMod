package de.ionnetwork.client.screenshots;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** The screenshot viewer's shared parts: the listing, the list's layout, and reading pictures. */
public class ScreenshotsTest {

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private static long at(int year, int month, int day, int hour, int minute, int second) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month - 1, day, hour, minute, second);
        return calendar.getTimeInMillis();
    }

    /** A picture with a red left half and a blue right half; with an alpha channel when asked, as 1.21 writes them. */
    private static File picture(File file, int width, int height, boolean alpha) throws IOException {
        BufferedImage image = new BufferedImage(width, height, alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, width / 2, height);
        g.setColor(Color.BLUE);
        g.fillRect(width / 2, 0, width - width / 2, height);
        g.dispose();
        assertTrue(ImageIO.write(image, "png", file));
        return file;
    }

    private static Screenshots.Shot shot(File file) {
        int[] size = Screenshots.pngSize(file);
        return new Screenshots.Shot(file, file.lastModified(), file.lastModified(), file.length(), size[0], size[1]);
    }

    private static List<Screenshots.Shot> shotsAt(long... taken) {
        List<Screenshots.Shot> shots = new ArrayList<>();
        for (int i = 0; i < taken.length; i++) {
            shots.add(new Screenshots.Shot(new File("shot" + i + ".png"), taken[i], taken[i], 1000, 1920, 1080));
        }
        return shots;
    }

    @Test
    public void takenComesFromAVanillaName() {
        long expected = at(2026, 12, 25, 14, 3, 11);
        assertEquals(expected, Screenshots.takenAt("2026-12-25_14.03.11.png", 5));
        assertEquals(expected, Screenshots.takenAt("2026-12-25_14.03.11_2.png", 5));
        assertEquals(5, Screenshots.takenAt("ionclient-autotest-title.png", 5));
        assertEquals(5, Screenshots.takenAt("2026-13-45_14.03.11.png", 5));
        assertEquals(5, Screenshots.takenAt("a.png", 5));
    }

    @Test
    public void listIsNewestFirstAndPngOnly() throws IOException {
        File dir = temp.newFolder("screenshots");
        picture(new File(dir, "2026-12-24_10.00.00.png"), 8, 4, false);
        picture(new File(dir, "2026-12-25_10.00.00.png"), 16, 9, false);
        picture(new File(dir, "2026-12-25_10.00.00_1.png"), 4, 4, true);
        Files.write(new File(dir, "notes.txt").toPath(), "x".getBytes(StandardCharsets.UTF_8));
        Files.write(new File(dir, "broken.png").toPath(), "not a picture".getBytes(StandardCharsets.UTF_8));
        assertTrue(new File(dir, "folder.png").mkdir());
        assertTrue(new File(dir, "broken.png").setLastModified(at(2020, 1, 1, 0, 0, 0)));

        List<Screenshots.Shot> shots = Screenshots.list(dir);
        List<String> names = new ArrayList<>();
        for (Screenshots.Shot shot : shots) {
            names.add(shot.name);
        }
        assertEquals("[2026-12-25_10.00.00_1.png, 2026-12-25_10.00.00.png, 2026-12-24_10.00.00.png, broken.png]", names.toString());
        assertEquals("16 × 9", shots.get(1).dimensions());
        assertEquals("", shots.get(3).dimensions());
        assertTrue(Screenshots.list(new File(dir, "missing")).isEmpty());
    }

    @Test
    public void sizesAndDays() {
        assertEquals("812 B", Screenshots.formatSize(812));
        assertEquals("2 KB", Screenshots.formatSize(2048));
        assertEquals("1.4 MB", Screenshots.formatSize(1_468_006));
        assertEquals("2.31 GB", Screenshots.formatSize(2_480_343_613L));

        long now = at(2027, 1, 1, 0, 30, 0);
        assertEquals("Today", Screenshots.dayLabel(at(2027, 1, 1, 0, 5, 0), now));
        // Across the turn of the year.
        assertEquals("Yesterday", Screenshots.dayLabel(at(2026, 12, 31, 23, 59, 0), now));
        assertEquals("30 December 2026", Screenshots.dayLabel(at(2026, 12, 30, 12, 0, 0), now));

        Screenshots.Shot shot = new Screenshots.Shot(new File("2026-12-25_14.03.11.png"), at(2026, 12, 25, 14, 3, 11), 0, 1_468_006, 1920, 1080);
        assertEquals("2026-12-25_14.03.11.png · 14:03 · 1920 × 1080 · 1.4 MB", Screenshots.listLine(shot));
        assertEquals("25 December 2026, 14:03 · 1920 × 1080 · 1.4 MB", Screenshots.viewLine(shot));
        assertEquals("2 screenshots · 2.8 MB", Screenshots.summary(java.util.Arrays.asList(shot, shot)));
    }

    @Test
    public void gridGroupsByDay() {
        long now = at(2026, 12, 25, 18, 0, 0);
        // Three today, one yesterday, two on an earlier day.
        List<Screenshots.Shot> shots = shotsAt(at(2026, 12, 25, 12, 0, 0), at(2026, 12, 25, 11, 0, 0), at(2026, 12, 25, 10, 0, 0),
                at(2026, 12, 24, 10, 0, 0), at(2026, 11, 2, 10, 0, 0), at(2026, 11, 2, 9, 0, 0));
        ScreenshotGrid grid = ScreenshotGrid.layout(shots, 240, now);
        assertEquals(2, grid.columns);
        assertEquals(118, grid.tileWidth);
        assertEquals(66, grid.tileHeight);
        assertEquals(240, grid.width);

        assertEquals(3, grid.headings.size());
        assertEquals("Today", grid.headings.get(0).text);
        assertEquals("Yesterday", grid.headings.get(1).text);
        assertEquals(new SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(shots.get(4).taken), grid.headings.get(2).text);

        int row = grid.tileHeight + ScreenshotGrid.GAP;
        int today = ScreenshotGrid.HEADING_HEIGHT;
        assertTile(grid, 0, 0, today);
        assertTile(grid, 1, 122, today);
        assertTile(grid, 2, 0, today + row);
        // A day's last row may be half empty; the next heading follows it.
        int yesterdayHeading = today + row + grid.tileHeight + ScreenshotGrid.DAY_GAP;
        assertEquals(yesterdayHeading, grid.headings.get(1).y);
        assertTile(grid, 3, 0, yesterdayHeading + ScreenshotGrid.HEADING_HEIGHT);
        int earlierHeading = yesterdayHeading + ScreenshotGrid.HEADING_HEIGHT + grid.tileHeight + ScreenshotGrid.DAY_GAP;
        assertEquals(earlierHeading, grid.headings.get(2).y);
        assertTile(grid, 5, 122, earlierHeading + ScreenshotGrid.HEADING_HEIGHT);
        assertEquals(earlierHeading + ScreenshotGrid.HEADING_HEIGHT + grid.tileHeight, grid.height);

        assertEquals(1, grid.tileAt(122, today));
        assertEquals(1, grid.tileAt(239, today + grid.tileHeight - 1));
        assertEquals(-1, grid.tileAt(119, today)); // the gap between two tiles
        assertEquals(-1, grid.tileAt(0, 0)); // a heading
        assertEquals(-1, grid.tileAt(122, today + row)); // the empty half of today's last row
    }

    private static void assertTile(ScreenshotGrid grid, int index, int x, int y) {
        ScreenshotGrid.Tile tile = grid.tiles.get(index);
        assertEquals(index, tile.index);
        assertEquals("x of tile " + index, x, tile.x);
        assertEquals("y of tile " + index, y, tile.y);
    }

    @Test
    public void gridScrollsAndCrops() {
        long now = at(2026, 12, 25, 18, 0, 0);
        long[] taken = new long[20];
        for (int i = 0; i < taken.length; i++) {
            taken[i] = at(2026, 12, 25, 12, 0, 0) - i * 60_000L;
        }
        ScreenshotGrid grid = ScreenshotGrid.layout(shotsAt(taken), 240, now);
        assertEquals(ScreenshotGrid.HEADING_HEIGHT + 10 * (grid.tileHeight + ScreenshotGrid.GAP) - ScreenshotGrid.GAP, grid.height);
        assertEquals(0, grid.clampScroll(-5, 100));
        assertEquals(grid.height - 100, grid.clampScroll(100_000, 100));
        // Everything fits: nothing to scroll.
        assertEquals(0, grid.clampScroll(50, grid.height + 10));
        // The first tile brings its heading along; a tile below the view comes up just far enough.
        assertEquals(0, grid.scrollTo(0, 300, 100));
        ScreenshotGrid.Tile last = grid.tiles.get(19);
        assertEquals(last.y + grid.tileHeight - 100, grid.scrollTo(19, 0, 100));
        // Already in view: stays put.
        ScreenshotGrid.Tile middle = grid.tiles.get(10);
        assertEquals(middle.y - 10, grid.scrollTo(10, middle.y - 10, 100));
        // Above the view: comes down with room for a heading.
        assertEquals(middle.y - ScreenshotGrid.HEADING_HEIGHT, grid.scrollTo(10, middle.y + 20, 100));

        // 118 x 66 tiles: a wider picture loses its sides, a taller one its top and bottom.
        assertArrayEquals(new int[]{0, 0, 1180, 660}, grid.crop(1180, 660));
        int[] wide = grid.crop(2000, 660);
        assertArrayEquals(new int[]{410, 0, 1180, 660}, wide);
        int[] tall = grid.crop(300, 480);
        assertArrayEquals(new int[]{0, 156, 300, 167}, tall);
    }

    @Test
    public void readScalesDownAndNeverUp() throws IOException {
        File file = picture(temp.newFile("wide.png"), 1600, 900, false);
        assertArrayEquals(new int[]{1600, 900}, Screenshots.pngSize(file));

        ScreenshotImages.Pixels full = ScreenshotImages.read(file, 4096, 4096);
        assertEquals(1600, full.width);
        assertEquals(900, full.height);
        assertEquals(0xFFFF0000, full.argb[0]);
        assertEquals(0xFF0000FF, full.argb[full.argb.length - 1]);

        ScreenshotImages.Pixels fitted = ScreenshotImages.read(file, 854, 480);
        assertEquals(853, fitted.width);
        assertEquals(480, fitted.height);

        ScreenshotImages.Pixels thumb = ScreenshotImages.read(file, ScreenshotImages.THUMB_WIDTH, ScreenshotImages.THUMB_MAX_HEIGHT);
        assertEquals(320, thumb.width);
        assertEquals(180, thumb.height);
        assertEquals(320 * 180, thumb.argb.length);
        assertEquals(0xFFFF0000, thumb.argb[90 * 320 + 40]);
        assertEquals(0xFF0000FF, thumb.argb[90 * 320 + 280]);
    }

    @Test
    public void alphaChannelIsDropped() throws IOException {
        // 1.21 writes RGBA screenshots; the viewer's pixels are always opaque.
        ScreenshotImages.Pixels pixels = ScreenshotImages.read(picture(temp.newFile("rgba.png"), 64, 36, true), 4096, 4096);
        assertEquals(0xFFFF0000, pixels.argb[0]);
        assertEquals(0xFF0000FF, pixels.argb[pixels.argb.length - 1]);
    }

    @Test(expected = IOException.class)
    public void aBrokenFileIsAnIOException() throws IOException {
        File file = temp.newFile("broken.png");
        Files.write(file.toPath(), "not a picture".getBytes(StandardCharsets.UTF_8));
        ScreenshotImages.read(file, 100, 100);
    }

    @Test
    public void thumbnailsAreCachedAndPruned() throws IOException {
        File dir = temp.newFolder("screenshots");
        File cache = new File(temp.getRoot(), "thumbs");
        Screenshots.Shot kept = shot(picture(new File(dir, "2026-12-25_10.00.00.png"), 1280, 720, false));
        Screenshots.Shot gone = shot(picture(new File(dir, "2026-12-24_10.00.00.png"), 640, 360, false));

        ScreenshotImages.Pixels first = ScreenshotImages.thumbnail(kept, cache);
        ScreenshotImages.thumbnail(gone, cache);
        assertEquals(320, first.width);
        assertEquals(180, first.height);
        File cached = new File(cache, ScreenshotImages.cacheName(kept));
        assertTrue(cached.isFile());
        assertEquals(2, cache.list().length);

        // With the screenshot itself gone, only the cache can answer.
        assertTrue(kept.file.delete());
        ScreenshotImages.Pixels second = ScreenshotImages.thumbnail(kept, cache);
        assertEquals(320, second.width);
        assertEquals(180, second.height);
        // JPEG, so close to the colours rather than exactly them.
        assertEquals(0xFF, second.argb[90 * 320 + 40] >> 16 & 0xFF, 12);
        assertEquals(0xFF, second.argb[90 * 320 + 280] & 0xFF, 12);

        ScreenshotImages.prune(cache, java.util.Collections.singletonList(kept));
        assertArrayEquals(new String[]{cached.getName()}, cache.list());
        // No cache folder: made each time, nothing written.
        assertNotNull(ScreenshotImages.thumbnail(gone, null));
    }

    @Test
    public void loaderDeliversThumbnailsAndTheLatestFullPicture() throws Exception {
        File dir = temp.newFolder("screenshots");
        picture(new File(dir, "2026-12-25_10.00.00.png"), 1280, 720, false);
        picture(new File(dir, "2026-12-24_10.00.00.png"), 640, 360, true);
        Files.write(new File(dir, "broken.png").toPath(), "not a picture".getBytes(StandardCharsets.UTF_8));

        ScreenshotLoader loader = new ScreenshotLoader(new File(temp.getRoot(), "thumbs"), 512);
        try {
            assertNull(loader.poll());
            loader.list(dir);
            List<Screenshots.Shot> shots = null;
            for (int i = 0; i < 500 && (shots = loader.shots()) == null; i++) {
                Thread.sleep(10);
            }
            assertNotNull(shots);
            assertEquals(3, shots.size());

            for (Screenshots.Shot shot : shots) {
                loader.requestThumb(shot);
                loader.requestThumb(shot); // every frame, in the game: asked once all the same
            }
            // By name: broken.png is dated by its file, so where it sorts depends on the clock.
            Screenshots.Shot wide = null;
            for (Screenshots.Shot shot : shots) {
                if (shot.name.equals("2026-12-25_10.00.00.png")) {
                    wide = shot;
                }
            }
            assertNotNull(wide);
            // Larger than the loader's limit of 512 a side: clamped to it.
            loader.requestFull(wide, 4096, 4096);

            int thumbs = 0;
            int broken = 0;
            ScreenshotLoader.Result full = null;
            for (int i = 0; i < 1000 && (thumbs + broken < 3 || full == null); i++) {
                ScreenshotLoader.Result result = loader.poll();
                if (result == null) {
                    Thread.sleep(10);
                } else if (result.full) {
                    full = result;
                } else if (result.pixels == null) {
                    assertEquals("broken.png", result.shot.name);
                    broken++;
                } else {
                    assertEquals(320, result.pixels.width);
                    thumbs++;
                }
            }
            assertEquals(2, thumbs);
            assertEquals(1, broken);
            assertNotNull(full);
            assertEquals(512, full.maxWidth);
            assertEquals(512, full.pixels.width);
            assertEquals(288, full.pixels.height);
        } finally {
            loader.close();
        }
        assertNull(loader.poll());
        // Closed: asking is harmless and answers nothing.
        loader.requestThumb(new Screenshots.Shot(new File(dir, "2026-12-25_10.00.00.png"), 0, 0, 0, 0, 0));
        Thread.sleep(50);
        assertNull(loader.poll());
    }
}
