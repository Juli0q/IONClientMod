package de.ionnetwork.client.screenshots;

import java.io.File;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Does the viewer's slow work off the game thread: listing the folder, decoding thumbnails and
 * the one full picture. The screen asks for what it is showing and picks up finished pixels each
 * frame with {@link #poll}, turning them into textures itself.
 *
 * <p>Thumbnails are served newest request first, and a request the screen stopped repeating (its
 * tile was scrolled away) is dropped, so scrolling through a long list never waits for pictures
 * that are no longer on screen. Only the latest full picture asked for is decoded, and it is scaled
 * to the size it will be shown at while it is read, which looks better than leaving a 4K picture
 * to the graphics card to shrink and takes a fraction of the memory.
 */
public final class ScreenshotLoader {

    /** A thumbnail request not repeated for this long belongs to a tile that is no longer shown. */
    private static final long STALE_NANOS = 750_000_000L;
    private static final int WORKERS = 2;

    /** Finished pixels for {@link #shot}; {@code pixels} is null when the file could not be read. */
    public static final class Result {
        public final Screenshots.Shot shot;
        public final boolean full;
        /** For a full picture: the size it was asked to fit, which tells a late answer from the current one. */
        public final int maxWidth;
        public final int maxHeight;
        public final ScreenshotImages.Pixels pixels;

        Result(Screenshots.Shot shot, boolean full, int maxWidth, int maxHeight, ScreenshotImages.Pixels pixels) {
            this.shot = shot;
            this.full = full;
            this.maxWidth = maxWidth;
            this.maxHeight = maxHeight;
            this.pixels = pixels;
        }
    }

    private final File cacheDir;
    private final int maxFullSize;
    private final Object lock = new Object();
    /** Thumbnails asked for and not yet picked up: when each was last asked for. */
    private final Map<Screenshots.Shot, Long> wanted = new HashMap<>();
    /** The ones of {@link #wanted} still to decode, the latest request first. */
    private final ArrayDeque<Screenshots.Shot> queue = new ArrayDeque<>();
    private final ConcurrentLinkedQueue<Result> done = new ConcurrentLinkedQueue<>();
    private Screenshots.Shot fullWanted;
    private int fullWidth;
    private int fullHeight;
    private boolean closed;
    private boolean started;
    private volatile List<Screenshots.Shot> shots;

    /**
     * @param cacheDir    where thumbnails are kept, or null to make them each time
     * @param maxFullSize the most pixels per side a full picture may have, whatever is asked for (the texture size limit)
     */
    public ScreenshotLoader(File cacheDir, int maxFullSize) {
        this.cacheDir = cacheDir;
        this.maxFullSize = maxFullSize;
    }

    /** Lists {@code dir} in the background; {@link #shots} answers once that is done. */
    public void list(File dir) {
        Thread thread = new Thread(() -> {
            List<Screenshots.Shot> found = Screenshots.list(dir);
            shots = found;
            ScreenshotImages.prune(cacheDir, found);
        }, "ION Client screenshot list");
        thread.setDaemon(true);
        thread.start();
    }

    /** The folder's screenshots, newest first, or null while it is still being read. */
    public List<Screenshots.Shot> shots() {
        return shots;
    }

    /** Asks for a thumbnail. Called every frame the tile is visible; the repeats keep the request alive. */
    public void requestThumb(Screenshots.Shot shot) {
        synchronized (lock) {
            if (closed) {
                return;
            }
            if (wanted.put(shot, System.nanoTime()) == null) {
                queue.addFirst(shot);
                start();
                lock.notify();
            }
        }
    }

    /**
     * Asks for the full picture, scaled down (never up) to fit {@code maxWidth} x {@code maxHeight},
     * in place of any asked for earlier that is not being decoded yet.
     */
    public void requestFull(Screenshots.Shot shot, int maxWidth, int maxHeight) {
        synchronized (lock) {
            if (closed) {
                return;
            }
            fullWanted = shot;
            fullWidth = Math.max(1, Math.min(maxWidth, maxFullSize));
            fullHeight = Math.max(1, Math.min(maxHeight, maxFullSize));
            start();
            lock.notify();
        }
    }

    /** The next finished picture, or null. */
    public Result poll() {
        Result result = done.poll();
        if (result != null && !result.full) {
            synchronized (lock) {
                wanted.remove(result.shot);
            }
        }
        return result;
    }

    /** Stops the workers; what they are decoding at the moment is thrown away. */
    public void close() {
        synchronized (lock) {
            closed = true;
            queue.clear();
            wanted.clear();
            fullWanted = null;
            lock.notifyAll();
        }
        done.clear();
    }

    private void start() {
        if (started) {
            return;
        }
        started = true;
        for (int i = 0; i < WORKERS; i++) {
            Thread thread = new Thread(this::work, "ION Client screenshots " + (i + 1));
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            thread.start();
        }
    }

    private void work() {
        while (true) {
            Screenshots.Shot shot;
            boolean full;
            int width = 0;
            int height = 0;
            synchronized (lock) {
                while (!closed && fullWanted == null && queue.isEmpty()) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                if (closed) {
                    return;
                }
                if (fullWanted != null) {
                    shot = fullWanted;
                    fullWanted = null;
                    full = true;
                    width = fullWidth;
                    height = fullHeight;
                } else {
                    shot = queue.pollFirst();
                    full = false;
                    Long asked = wanted.get(shot);
                    if (asked == null || System.nanoTime() - asked > STALE_NANOS) {
                        wanted.remove(shot);
                        continue;
                    }
                }
            }
            ScreenshotImages.Pixels pixels = null;
            try {
                pixels = full ? ScreenshotImages.read(shot.file, width, height) : ScreenshotImages.thumbnail(shot, cacheDir);
            } catch (Exception | OutOfMemoryError e) {
                // Shown as a picture that cannot be read.
            }
            synchronized (lock) {
                if (closed) {
                    return;
                }
            }
            done.add(new Result(shot, full, width, height, pixels));
        }
    }
}
