package de.ionnetwork.client.capes;

import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The game's one {@link IonCapeCache}: capes from the services the settings have switched on,
 * downloaded on a few background threads.
 *
 * <p>Each version hooks its player renderer up to {@link #lookup}, turns the image into a texture
 * and deletes that texture when {@link #onDrop} says so. Pure Java 8, no Minecraft imports.
 */
public final class IonCapes {

    /** Players remembered at once, with or without a cape. Far more than are ever in view. */
    private static final int CAPACITY = 512;
    private static final int THREADS = 4;

    private static volatile int shownByGame;
    private static final IonCapeCache CACHE = new IonCapeCache(IonCapeDownload::fetch, pool(), System::currentTimeMillis,
            IonCapes::mask, CAPACITY);

    private IonCapes() {
    }

    /** The player's cape, or null when they have none or it is not known yet. Call it every frame. */
    public static IonCapeCache.Cape lookup(UUID id, String name) {
        return CACHE.lookup(id, name);
    }

    /** Registers who is told, from any thread, that a cape is no longer in use. */
    public static void onDrop(IonCapeCache.DropListener listener) {
        CACHE.onDrop(listener);
    }

    /**
     * Says that something else in the game already draws a service's capes (OptiFine its own), so
     * ION Client does not ask that service a second time.
     */
    public static void setShownByGame(IonCapeSource source, boolean shown) {
        int bit = 1 << source.ordinal();
        shownByGame = shown ? shownByGame | bit : shownByGame & ~bit;
    }

    public static boolean shownByGame(IonCapeSource source) {
        return (shownByGame & 1 << source.ordinal()) != 0;
    }

    private static int mask() {
        int mask = 0;
        for (IonCapeSource source : IonCapeSource.values()) {
            if (source.enabled()) {
                mask |= 1 << source.ordinal();
            }
        }
        return mask;
    }

    private static ThreadPoolExecutor pool() {
        AtomicInteger count = new AtomicInteger();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(THREADS, THREADS, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
            Thread thread = new Thread(task, "ION Capes " + count.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
        pool.allowCoreThreadTimeOut(true);
        return pool;
    }
}
