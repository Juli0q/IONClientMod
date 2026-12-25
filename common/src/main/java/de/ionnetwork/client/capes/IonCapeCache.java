package de.ionnetwork.client.capes;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

/**
 * Which cape each player wears, as far as the {@link IonCapeSource services} say.
 *
 * <p>The renderer calls {@link #lookup} for every player it draws, every frame. The first call for a
 * player starts one background lookup and answers null (no cape) until it is back; the answer,
 * cape or none, is then kept for {@link #REFRESH_MILLIS} and checked again after that, with the old
 * cape staying up meanwhile. When a service cannot be reached the player is tried again after
 * {@link #RETRY_MILLIS}, and the service is left alone for as long, so that a dead one does not cost
 * every player in a lobby a timeout.
 *
 * <p>Only real accounts are looked up (see {@link #lookedUp}). The cache holds a fixed number of
 * players and forgets the one drawn longest ago; whoever turns capes into textures hears through
 * {@link #onDrop} when one is no longer needed.
 */
public final class IonCapeCache {

    public static final long REFRESH_MILLIS = 30L * 60L * 1000L;
    public static final long RETRY_MILLIS = 60L * 1000L;

    /** Asks one service about one player. */
    public interface Fetcher {
        /**
         * @return the player's cape, or null when they have none there
         * @throws Exception when the service could not be asked
         */
        IonCapeImage fetch(IonCapeSource source, UUID id, String name) throws Exception;
    }

    public interface Clock {
        long millis();
    }

    /** The services to ask, as one bit per {@link IonCapeSource#ordinal}. */
    public interface Sources {
        int mask();
    }

    public interface DropListener {
        /** Called from any thread once {@code cape} is out of the cache. */
        void dropped(Cape cape);
    }

    /** A player's cape. */
    public static final class Cape {
        public final IonCapeSource source;
        public final IonCapeImage image;
        /** For the renderer: the texture it made of {@link #image}. Not touched here. */
        public volatile Object texture;

        Cape(IonCapeSource source, IonCapeImage image) {
            this.source = source;
            this.image = image;
        }
    }

    private static final class Entry {
        Cape cape;
        long nextCheckAt;
        boolean pending;
        /** Out of the cache: an answer still on its way is for nobody. */
        boolean gone;
    }

    private final Fetcher fetcher;
    private final Executor executor;
    private final Clock clock;
    private final Sources sources;
    private final int capacity;
    private final List<DropListener> listeners = new CopyOnWriteArrayList<>();

    private final Object lock = new Object();
    /** In the order the players were last drawn, longest ago first. */
    private final LinkedHashMap<UUID, Entry> entries = new LinkedHashMap<>(64, 0.75F, true);
    private final long[] pausedUntil = new long[IonCapeSource.values().length];
    private int mask;

    public IonCapeCache(Fetcher fetcher, Executor executor, Clock clock, Sources sources, int capacity) {
        this.fetcher = fetcher;
        this.executor = executor;
        this.clock = clock;
        this.sources = sources;
        this.capacity = capacity;
        this.mask = sources.mask();
    }

    public void onDrop(DropListener listener) {
        listeners.add(listener);
    }

    /**
     * Whether a player is looked up at all: a version 4 UUID and a valid account name, which is what
     * a real, online-mode player has. NPCs (version 2 UUIDs, or names with colour codes and spaces)
     * and offline-mode players (version 3) are nobody the services could know.
     */
    public static boolean lookedUp(UUID id, String name) {
        if (id == null || name == null || id.version() != 4 || name.isEmpty() || name.length() > 16) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_')) {
                return false;
            }
        }
        return true;
    }

    /** The player's cape, or null when they have none or it is not known yet. Cheap; call it every frame. */
    public Cape lookup(UUID id, String name) {
        if (!lookedUp(id, name)) {
            return null;
        }
        int wanted = sources.mask();
        List<Cape> drops = new ArrayList<>(0);
        Entry due = null;
        Cape cape = null;
        synchronized (lock) {
            if (wanted != mask) {
                // Another choice of services gives other answers: start over.
                for (Entry entry : entries.values()) {
                    forget(entry, drops);
                }
                entries.clear();
                mask = wanted;
            }
            if (wanted != 0) {
                Entry entry = entries.get(id);
                if (entry == null) {
                    entry = new Entry();
                    entries.put(id, entry);
                    Iterator<Map.Entry<UUID, Entry>> eldest = entries.entrySet().iterator();
                    while (entries.size() > capacity && eldest.hasNext()) {
                        forget(eldest.next().getValue(), drops);
                        eldest.remove();
                    }
                }
                if (!entry.pending && clock.millis() >= entry.nextCheckAt) {
                    entry.pending = true;
                    due = entry;
                }
                cape = entry.cape;
            }
        }
        notifyDropped(drops);
        if (due != null) {
            Entry entry = due;
            executor.execute(() -> check(entry, id, name, wanted));
        }
        return cape;
    }

    private static void forget(Entry entry, List<Cape> drops) {
        entry.gone = true;
        if (entry.cape != null) {
            drops.add(entry.cape);
            entry.cape = null;
        }
    }

    /** Runs on the executor: asks the services in order until one has a cape. */
    private void check(Entry entry, UUID id, String name, int wanted) {
        Cape found = null;
        boolean incomplete = false;
        for (IonCapeSource source : IonCapeSource.values()) {
            if ((wanted & 1 << source.ordinal()) == 0) {
                continue;
            }
            synchronized (lock) {
                if (entry.gone) {
                    return;
                }
                if (clock.millis() < pausedUntil[source.ordinal()]) {
                    incomplete = true;
                    continue;
                }
            }
            try {
                IonCapeImage image = fetcher.fetch(source, id, name);
                if (image != null) {
                    found = new Cape(source, image);
                    break;
                }
            } catch (Exception e) {
                incomplete = true;
                synchronized (lock) {
                    pausedUntil[source.ordinal()] = clock.millis() + RETRY_MILLIS;
                }
            }
        }

        Cape replaced = null;
        synchronized (lock) {
            if (entry.gone) {
                return;
            }
            entry.pending = false;
            if (found == null && incomplete) {
                // Not every service answered: whatever was known stays, and the player is tried again soon.
                entry.nextCheckAt = clock.millis() + RETRY_MILLIS;
            } else {
                replaced = entry.cape;
                entry.cape = found;
                entry.nextCheckAt = clock.millis() + REFRESH_MILLIS;
            }
        }
        if (replaced != null) {
            List<Cape> drops = new ArrayList<>(1);
            drops.add(replaced);
            notifyDropped(drops);
        }
    }

    private void notifyDropped(List<Cape> drops) {
        for (Cape cape : drops) {
            for (DropListener listener : listeners) {
                listener.dropped(cape);
            }
        }
    }
}
