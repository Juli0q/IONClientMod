package de.ionnetwork.client;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The boss bars the server has shown on {@link IonBossBarProtocol#CHANNEL}, in the order it added
 * them, which is the order they are drawn in from the top.
 *
 * <p>Pure Java 8: each version turns a title into text its font draws ({@link TitleText}) and reads
 * the bars every frame. Everything here runs on the client thread.
 */
public final class IonBossBars {

    /** How long the filled part takes to reach a new health, as on a modern client. */
    private static final long SLIDE_MILLIS = 100;

    /** Turns a title (a chat component as JSON) into the text to draw. */
    public interface TitleText {
        String of(String titleJson);
    }

    public static final class Bar {
        public final UUID id;
        public String title;
        public int color;
        public int notches;
        public int flags;
        private float from;
        private float to;
        private long since;

        Bar(UUID id) {
            this.id = id;
        }

        /** How much of the bar is filled at {@code now}, 0 to 1. */
        public float health(long now) {
            long passed = now - since;
            if (passed >= SLIDE_MILLIS || passed < 0) {
                return to;
            }
            return from + (to - from) * passed / SLIDE_MILLIS;
        }

        void health(float health, long now) {
            from = health(now);
            to = Math.max(0, Math.min(1, health));
            since = now;
        }
    }

    private static final Map<UUID, Bar> BARS = new LinkedHashMap<UUID, Bar>();

    private IonBossBars() {
    }

    /** Applies one message from the server. An update for a bar that was never added is dropped. */
    public static void handle(byte[] payload, TitleText titles, long now) {
        IonBossBarProtocol.Message message = IonBossBarProtocol.decode(payload);
        if (message == null) {
            return;
        }
        if (message.action == IonBossBarProtocol.ADD) {
            Bar bar = new Bar(message.id);
            bar.title = titles.of(message.title);
            bar.color = message.color;
            bar.notches = message.notches;
            bar.flags = message.flags;
            bar.health(message.health, now);
            bar.from = bar.to;
            BARS.put(message.id, bar);
            return;
        }
        if (message.action == IonBossBarProtocol.REMOVE) {
            BARS.remove(message.id);
            return;
        }
        Bar bar = BARS.get(message.id);
        if (bar == null) {
            return;
        }
        switch (message.action) {
            case IonBossBarProtocol.HEALTH:
                bar.health(message.health, now);
                break;
            case IonBossBarProtocol.TITLE:
                bar.title = titles.of(message.title);
                break;
            case IonBossBarProtocol.STYLE:
                bar.color = message.color;
                bar.notches = message.notches;
                break;
            case IonBossBarProtocol.FLAGS:
                bar.flags = message.flags;
                break;
            default:
                break;
        }
    }

    /** Forgets every bar: on Join Game, since the next server knows nothing of them. */
    public static void clear() {
        BARS.clear();
    }

    public static boolean isEmpty() {
        return BARS.isEmpty();
    }

    /** The bars, top first. */
    public static Collection<Bar> bars() {
        return BARS.values();
    }
}
