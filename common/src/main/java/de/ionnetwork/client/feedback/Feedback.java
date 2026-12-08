package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.ionnetwork.client.IonSettings;

import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Beta feedback from inside the game, shared by both versions: what a comment is about, the
 * screenshot and the telemetry that go with it, sending it, and the feed of everyone's comments.
 *
 * <p>The flow each version drives: the Feedback key in the world opens the composer on the
 * crosshair's block or entity; in any screen (inventory, chest, chat, menus) it starts picking,
 * where clicks add the slot, chat line or button under the mouse instead of acting, and the key
 * again (or Enter) opens the composer. Comments land in the same list as the website's beta
 * feedback (Strapi {@code /api/dev-feedback}, kind {@code game}), where developers read them.
 *
 * <p>All network work runs on one background thread; the render thread only reads results.
 */
public final class Feedback {

    /** Everything a comment being written is about. */
    public static final class Draft {
        public final List<FeedbackTarget> targets = new ArrayList<>();
        /**
         * What the HUD showed when the key was pressed (action bar, title, subtitle, boss bar,
         * sidebar): the composer offers each as "+ Action bar" and so on, since none can be clicked.
         */
        public final List<FeedbackTarget> hud = new ArrayList<>();
        public volatile String screenshot;
        public volatile boolean screenshotFailed;
        public JsonObject telemetry = new JsonObject();
        /** Where it was written: the server address, or "menu"/"singleplayer". */
        public String place = "menu";
        /** What the player has typed so far, kept across "Pick more" (each visit is a new composer). */
        public volatile String text = "";

        public boolean toggle(FeedbackTarget target) {
            for (int i = 0; i < targets.size(); i++) {
                if (targets.get(i).key.equals(target.key)) {
                    targets.remove(i);
                    return false;
                }
            }
            if (targets.size() < 20) {
                targets.add(target);
            }
            return true;
        }

        /**
         * The first picked text a wording edit can start from: a chat line, the action bar, a
         * title or subtitle, the boss bar.
         */
        public FeedbackTarget wordingLine() {
            for (FeedbackTarget t : targets) {
                if (t.plainText != null && !t.plainText.isEmpty()) {
                    return t;
                }
            }
            return null;
        }

        /** Kept for callers from before wording edits covered the HUD. */
        public FeedbackTarget chatLine() {
            return wordingLine();
        }

        public boolean picked(FeedbackTarget target) {
            for (FeedbackTarget t : targets) {
                if (t.key.equals(target.key)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "IONClient-Feedback");
        thread.setDaemon(true);
        return thread;
    });

    private static volatile FeedbackApi api;
    private static volatile String myUuid = "";
    private static volatile Draft draft;
    private static volatile boolean picking;
    private static volatile boolean feedRunning;
    private static volatile boolean inWorld;
    private static volatile String feedSince;
    private static final Map<Long, String> MINE_STATE = new HashMap<>();
    private static final ConcurrentLinkedQueue<String> NOTICES = new ConcurrentLinkedQueue<>();
    private static volatile List<JsonObject> recent = Collections.emptyList();
    private static volatile String listError;
    private static final Deque<String> CHAT_LOG = new ArrayDeque<>();

    private Feedback() {
    }

    /** Called once by each version with its account and Mojang join. */
    public static void init(FeedbackApi.Session session) {
        api = new FeedbackApi(session);
        myUuid = session.uuid().replace("-", "").toLowerCase();
    }

    // ---- the draft ------------------------------------------------------------------------

    public static Draft draft() {
        return draft;
    }

    public static boolean picking() {
        return picking;
    }

    /** Starts a new comment: the screenshot is encoded in the background. */
    public static Draft begin(BufferedImage frame, JsonObject telemetry, String place) {
        Draft d = new Draft();
        d.telemetry = telemetry == null ? new JsonObject() : telemetry;
        d.place = place == null ? "menu" : place;
        draft = d;
        if (frame != null) {
            WORKER.execute(() -> {
                try {
                    d.screenshot = FeedbackShots.encode(frame);
                    d.screenshotFailed = d.screenshot == null;
                } catch (Throwable e) {
                    d.screenshotFailed = true;
                }
            });
        } else {
            d.screenshotFailed = true;
        }
        return d;
    }

    public static void startPicking() {
        picking = true;
    }

    public static void stopPicking() {
        picking = false;
    }

    public static void discard() {
        picking = false;
        draft = null;
    }

    /**
     * Sends the draft. {@code wording} is a chat line's rewrite ({@code en}, {@code de}), or null.
     * {@code done} gets null on success or the sentence to show.
     */
    public static void send(Draft d, String text, boolean withScreenshot, String[] wording, Consumer<String> done) {
        FeedbackApi client = api;
        if (client == null) {
            done.accept("Feedback is not ready yet.");
            return;
        }
        WORKER.execute(() -> {
            try {
                // A screenshot still encoding gets a moment to finish.
                for (int i = 0; i < 40 && withScreenshot && d.screenshot == null && !d.screenshotFailed; i++) {
                    Thread.sleep(50);
                }
                JsonObject body = new JsonObject();
                body.addProperty("kind", "game");
                body.addProperty("path", "/game/" + d.place.replaceAll("[^A-Za-z0-9._:-]", "_"));
                String trimmed = text == null ? "" : text.trim();
                FeedbackTarget line = d.wordingLine();
                if (wording != null && line != null) {
                    JsonObject translations = new JsonObject();
                    translations.addProperty("en", wording[0]);
                    translations.addProperty("de", wording[1]);
                    body.add("translations", translations);
                    body.addProperty("original", line.plainText == null ? line.label : line.plainText);
                    if (trimmed.isEmpty()) {
                        trimmed = "Wording: \"" + FeedbackText.clip(line.plainText, 200) + "\"";
                    }
                }
                body.addProperty("body", trimmed.isEmpty() ? "(no text)" : trimmed);
                JsonArray targets = new JsonArray();
                for (FeedbackTarget t : d.targets) {
                    targets.add(t.toJson());
                }
                body.add("targets", targets);
                JsonObject telemetry = d.telemetry;
                telemetry.add("chatLog", chatLog());
                body.add("context", telemetry);
                if (withScreenshot && d.screenshot != null) {
                    body.addProperty("screenshot", d.screenshot);
                }
                JsonObject stored = client.create(body);
                synchronized (MINE_STATE) {
                    MINE_STATE.put(stored.get("id").getAsLong(), stateOf(stored));
                }
                if (draft == d) {
                    draft = null;
                }
                NOTICES.add("§aThanks! Your feedback #" + stored.get("id").getAsLong() + " is in.");
                done.accept(null);
                refreshList();
                refreshMarkers();
            } catch (Exception e) {
                done.accept(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
        });
    }

    // ---- the list and the feed ------------------------------------------------------------

    public static List<JsonObject> recent() {
        return recent;
    }

    public static String listError() {
        return listError;
    }

    public static void refreshList() {
        FeedbackApi client = api;
        if (client == null) {
            return;
        }
        WORKER.execute(() -> {
            try {
                recent = Collections.unmodifiableList(client.list(null));
                listError = null;
            } catch (Exception e) {
                listError = e.getMessage();
            }
        });
    }

    public static void reply(long id, String text, Consumer<String> done) {
        act(done, () -> api.reply(id, text));
    }

    public static void setStatus(long id, String status, Consumer<String> done) {
        act(done, () -> api.setStatus(id, status));
    }

    private interface Call {
        JsonObject run() throws Exception;
    }

    private static void act(Consumer<String> done, Call call) {
        if (api == null) {
            done.accept("Feedback is not ready yet.");
            return;
        }
        WORKER.execute(() -> {
            try {
                JsonObject row = call.run();
                List<JsonObject> next = new ArrayList<>(recent);
                for (int i = 0; i < next.size(); i++) {
                    if (next.get(i).get("id").getAsLong() == row.get("id").getAsLong()) {
                        next.set(i, row);
                    }
                }
                recent = Collections.unmodifiableList(next);
                done.accept(null);
                refreshMarkers();
            } catch (Exception e) {
                done.accept(e.getMessage());
            }
        });
    }

    /** Whether the player is in a world: the feed only runs then. */
    public static void setInWorld(boolean value) {
        inWorld = value;
        if (value && !feedRunning && api != null) {
            feedRunning = true;
            WORKER.scheduleWithFixedDelay(Feedback::pollFeed, 3, 20, TimeUnit.SECONDS);
        }
    }

    /** Lines for chat, taken by the version on its tick. */
    public static String nextNotice() {
        return NOTICES.poll();
    }

    /** Fetches the open comments for the markers now (after sending, after a status change). */
    public static void refreshMarkers() {
        if (api != null && IonSettings.feedbackMarkers()) {
            WORKER.execute(Feedback::pollMarkers);
        }
    }

    private static void pollMarkers() {
        try {
            FeedbackMarkers.update(api.openLite());
        } catch (Exception ignored) {
            // Offline: the markers stay as they were.
        }
    }

    private static void pollFeed() {
        if (!inWorld || api == null) {
            return;
        }
        if (IonSettings.feedbackMarkers()) {
            pollMarkers();
        }
        if (!IonSettings.feedbackNotices()) {
            return;
        }
        try {
            List<JsonObject> rows = api.list(feedSince);
            boolean first = feedSince == null;
            String newest = feedSince;
            for (JsonObject row : rows) {
                String updated = str(row, "updatedAt");
                if (newest == null || updated.compareTo(newest) > 0) {
                    newest = updated;
                }
                if (!first) {
                    notice(row);
                }
            }
            if (first) {
                synchronized (MINE_STATE) {
                    for (JsonObject row : rows) {
                        if (row.has("mine") && row.get("mine").getAsBoolean()) {
                            MINE_STATE.put(row.get("id").getAsLong(), stateOf(row));
                        }
                    }
                }
            }
            feedSince = newest == null ? java.time.Instant.now().toString() : newest;
        } catch (Exception ignored) {
            // Offline or signed out: the next poll tries again.
        }
    }

    private static void notice(JsonObject row) {
        long id = row.get("id").getAsLong();
        boolean mine = row.has("mine") && row.get("mine").getAsBoolean();
        String state = stateOf(row);
        if (mine) {
            String before;
            synchronized (MINE_STATE) {
                before = MINE_STATE.put(id, state);
            }
            if (before == null || before.equals(state)) {
                return;
            }
            String status = str(row, "status");
            JsonArray replies = row.getAsJsonArray("replies");
            if (!before.startsWith(status + "|")) {
                String resolution = str(row, "resolution");
                NOTICES.add("§bYour feedback #" + id + " was marked " + ("done".equals(status) ? "done" : "wontfix".equals(status) ? "won't fix" : "open again")
                        + (resolution.isEmpty() ? "." : ": §f" + FeedbackText.clip(resolution, 160)));
            } else if (replies != null && replies.size() > 0) {
                JsonObject last = replies.get(replies.size() - 1).getAsJsonObject();
                NOTICES.add("§b" + str(last, "name") + " replied to your feedback #" + id + ": §f" + FeedbackText.clip(str(last, "body"), 160));
            }
            return;
        }
        // Someone else's new comment (not an edit of an old one).
        if (str(row, "createdAt").equals(str(row, "updatedAt"))) {
            NOTICES.add("§e[Feedback] §f" + str(row, "authorName") + ": " + FeedbackText.clip(str(row, "body"), 160));
        }
    }

    private static String stateOf(JsonObject row) {
        JsonArray replies = row.getAsJsonArray("replies");
        return str(row, "status") + "|" + (replies == null ? 0 : replies.size());
    }

    static String str(JsonObject row, String key) {
        JsonElement e = row.get(key);
        return e == null || e.isJsonNull() ? "" : e.getAsString();
    }

    // ---- the chat log that goes with a comment ------------------------------------------------

    /** Every chat line as it arrives (plain text), so a comment carries the last forty. */
    public static void recordChat(String plain) {
        synchronized (CHAT_LOG) {
            CHAT_LOG.addLast(java.time.LocalTime.now().withNano(0) + " " + FeedbackText.clip(plain, 400));
            while (CHAT_LOG.size() > 40) {
                CHAT_LOG.removeFirst();
            }
        }
    }

    private static JsonArray chatLog() {
        JsonArray out = new JsonArray();
        synchronized (CHAT_LOG) {
            for (String line : CHAT_LOG) {
                out.add(new com.google.gson.JsonPrimitive(line));
            }
        }
        return out;
    }

    /** Whether {@code uuid} (any spelling) is this player. */
    public static boolean isMe(String uuid) {
        return uuid != null && uuid.replace("-", "").equalsIgnoreCase(myUuid);
    }
}
