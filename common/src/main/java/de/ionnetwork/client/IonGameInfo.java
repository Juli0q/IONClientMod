package de.ionnetwork.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the server said about the running round on {@link IonGameProtocol#CHANNEL}: the events to
 * come, the items the round is played for, and how the player is doing.
 *
 * <p>Pure Java 8, no Minecraft imports; the HUD reads it every frame. Everything here runs on the
 * client thread.
 */
public final class IonGameInfo {

    /** Something that is about to happen in the round. */
    public static final class Event {
        public final String label;
        public final long millisLeft;

        Event(String label, long millisLeft) {
            this.label = label;
            this.millisLeft = millisLeft;
        }
    }

    /** The player's kit items. */
    public static final class Kit {
        public final int items;
        public final int most;
        /** No more are charged in this round. */
        public final boolean chargeEnded;

        Kit(IonGameProtocol.Message message) {
            items = message.kitItems;
            most = message.mostKitItems;
            chargeEnded = message.chargeEnded;
        }

        public boolean full() {
            return items >= most;
        }
    }

    /** The player's numbers in this round. */
    public static final class Stats {
        public final int kills;
        public final int deaths;
        public final int shots;
        public final int hits;
        /** The longest hit in blocks, 0 before the first. */
        public final double longest;
        public final int streak;

        Stats(IonGameProtocol.Message message) {
            kills = message.kills;
            deaths = message.deaths;
            shots = message.shots;
            hits = message.hits;
            longest = message.longestTenths / 10.0;
            streak = message.streak;
        }
    }

    /** The player's shot hit someone. */
    public static final class Hit {
        /** In blocks. */
        public final double distance;
        public final boolean kitItem;
        public final long at;

        Hit(IonGameProtocol.Message message, long at) {
            distance = message.distanceTenths / 10.0;
            kitItem = message.kitItem;
            this.at = at;
        }
    }

    /** A shot hit the player. */
    public static final class Damage {
        /** The yaw that looks to where it came from. */
        public final int yaw;
        public final long at;

        Damage(IonGameProtocol.Message message, long at) {
            yaw = message.yaw;
            this.at = at;
        }
    }

    private static final class Timer {
        final IonGameProtocol.Message message;
        final long receivedAt;

        Timer(IonGameProtocol.Message message, long receivedAt) {
            this.message = message;
            this.receivedAt = receivedAt;
        }

        /** Milliseconds until the event, 0 or less once one that does not repeat is over. */
        long left(long now) {
            long left = message.paused ? message.millisLeft : message.millisLeft - Math.max(0, now - receivedAt);
            if (left > 0 || message.intervalMillis <= 0) {
                return left;
            }
            return message.intervalMillis - -left % message.intervalMillis;
        }
    }

    private static final Map<String, Timer> TIMERS = new LinkedHashMap<String, Timer>();
    private static List<String> resources = Collections.emptyList();
    private static Kit kit;
    private static Stats stats;
    private static Hit hit;
    private static Damage damage;

    private IonGameInfo() {
    }

    /** Applies one message from the server; a broken one is dropped. */
    public static void handle(byte[] payload, long now) {
        IonGameProtocol.Message message = IonGameProtocol.decode(payload);
        if (message == null) {
            return;
        }
        switch (message.type) {
            case IonGameProtocol.TIMER:
                TIMERS.put(message.id, new Timer(message, now));
                break;
            case IonGameProtocol.REMOVE:
                TIMERS.remove(message.id);
                break;
            case IonGameProtocol.RESOURCES:
                resources = message.items;
                break;
            case IonGameProtocol.KIT:
                kit = message.mostKitItems > 0 ? new Kit(message) : null;
                break;
            case IonGameProtocol.STATS:
                stats = message.shown ? new Stats(message) : null;
                break;
            case IonGameProtocol.HIT:
                hit = new Hit(message, now);
                break;
            case IonGameProtocol.DAMAGE:
                damage = new Damage(message, now);
                break;
            default:
                break;
        }
    }

    /** The events to come at {@code now}, the next one first. */
    public static List<Event> events(long now) {
        List<Event> events = new ArrayList<Event>(TIMERS.size());
        for (Timer timer : TIMERS.values()) {
            long left = timer.left(now);
            if (left > 0) {
                events.add(new Event(timer.message.label, left));
            }
        }
        Collections.sort(events, new Comparator<Event>() {
            @Override
            public int compare(Event a, Event b) {
                return Long.compare(a.millisLeft, b.millisLeft);
            }
        });
        return events;
    }

    /** The items the round is played for, as {@code minecraft:gold_ingot}; empty in most rounds. */
    public static List<String> resources() {
        return resources;
    }

    /** The player's kit items, or null without a kit. */
    public static Kit kit() {
        return kit;
    }

    /** The player's numbers in this round, or null outside one. */
    public static Stats stats() {
        return stats;
    }

    /** Whether the player is in a round and has not died in it. */
    public static boolean flawless() {
        return stats != null && stats.deaths == 0;
    }

    /** The player's last hit, however long ago, or null. */
    public static Hit hit() {
        return hit;
    }

    /** The last shot that hit the player, however long ago, or null. */
    public static Damage damage() {
        return damage;
    }

    /** Forgets the last server's round. */
    public static void clear() {
        TIMERS.clear();
        resources = Collections.emptyList();
        kit = null;
        stats = null;
        hit = null;
        damage = null;
    }
}
