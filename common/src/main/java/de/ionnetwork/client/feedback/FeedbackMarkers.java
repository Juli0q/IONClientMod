package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Every open in-game comment, cut into one marker per thing it is about, so each version can
 * draw it where it was made: a tag above the block or entity, a mark on the menu slot or button,
 * a sign after the chat line. Refreshed from the service's light list every poll.
 */
public final class FeedbackMarkers {

    /** One comment on one thing. Fields that do not apply to the kind stay null / -1. */
    public static final class Marker {
        public final long id;
        public final String author;
        public final String body;
        public final int replies;
        public final String kind;
        /** Server address the comment was written on ("ion-network.de", "singleplayer"). */
        public final String place;
        /** As the version wrote it: 0/-1/1 on 1.8.9, "minecraft:overworld" on 1.21; null unknown. */
        public final String dimension;
        public final String label;
        public double[] pos;
        public String blockId;
        public String entityName;
        public String entityUuid;
        public String inventory;
        public int slotNumber = -1;
        public String itemName;
        public String buttonText;
        public String chatText;

        Marker(long id, String author, String body, int replies, String kind, String place, String dimension, String label) {
            this.id = id;
            this.author = author;
            this.body = body;
            this.replies = replies;
            this.kind = kind;
            this.place = place;
            this.dimension = dimension;
            this.label = label;
        }

        /** "#12 Juli0q: too dark here" (clipped), what a tag shows. */
        public String headline(int max) {
            return "#" + id + " " + author + ": " + FeedbackText.clip(FeedbackText.plain(body), max)
                    + (replies > 0 ? " (" + replies + (replies == 1 ? " reply)" : " replies)") : "");
        }

        public boolean in(String place, String dimension) {
            return this.place.equalsIgnoreCase(place) && (this.dimension == null || dimension == null || this.dimension.equals(dimension));
        }
    }

    private static volatile List<Marker> all = Collections.emptyList();

    private FeedbackMarkers() {
    }

    public static List<Marker> all() {
        return all;
    }

    static void update(List<JsonObject> rows) {
        List<Marker> out = new ArrayList<>();
        for (JsonObject row : rows) {
            if (!"open".equals(Feedback.str(row, "status"))) {
                continue;
            }
            long id = row.get("id").getAsLong();
            String place = Feedback.str(row, "path").replaceFirst("^/game/", "");
            String rowDimension = Feedback.str(row, "dimension");
            JsonArray replies = row.getAsJsonArray("replies");
            JsonArray targets = row.getAsJsonArray("targets");
            if (targets == null) {
                continue;
            }
            for (JsonElement t : targets) {
                JsonObject element = t.isJsonObject() ? t.getAsJsonObject().getAsJsonObject("element") : null;
                if (element == null) {
                    continue;
                }
                String kind = Feedback.str(element, "kind");
                String dimension = Feedback.str(element, "dimension");
                Marker m = new Marker(id, Feedback.str(row, "authorName"), Feedback.str(row, "body"),
                        replies == null ? 0 : replies.size(), kind, place,
                        dimension.isEmpty() ? (rowDimension.isEmpty() ? null : rowDimension) : dimension,
                        Feedback.str(element, "label"));
                JsonArray pos = element.getAsJsonArray("pos");
                if (pos != null && pos.size() == 3) {
                    m.pos = new double[]{pos.get(0).getAsDouble(), pos.get(1).getAsDouble(), pos.get(2).getAsDouble()};
                }
                switch (kind) {
                    case FeedbackTarget.BLOCK:
                        m.blockId = Feedback.str(element, "id");
                        break;
                    case FeedbackTarget.ENTITY:
                        m.entityName = Feedback.str(element, element.has("customName") ? "customName" : "name");
                        m.entityUuid = Feedback.str(element, "uuid");
                        break;
                    case FeedbackTarget.SLOT:
                        m.inventory = Feedback.str(element, "inventory");
                        m.slotNumber = element.has("slotNumber") ? element.get("slotNumber").getAsInt() : -1;
                        JsonObject item = element.getAsJsonObject("item");
                        m.itemName = item == null ? null : Feedback.str(item, "name");
                        break;
                    case FeedbackTarget.BUTTON:
                        m.buttonText = Feedback.str(element, "text");
                        break;
                    case FeedbackTarget.CHAT:
                        m.chatText = Feedback.str(element, "text");
                        break;
                    default:
                        break;
                }
                out.add(m);
            }
        }
        all = Collections.unmodifiableList(out);
    }

    /** Markers on the block at {@code x y z} here, or an empty list. */
    public static List<Marker> onBlock(String place, String dimension, int x, int y, int z) {
        List<Marker> out = new ArrayList<>();
        for (Marker m : all) {
            if (FeedbackTarget.BLOCK.equals(m.kind) && m.pos != null && m.in(place, dimension)
                    && (int) Math.floor(m.pos[0]) == x && (int) Math.floor(m.pos[1]) == y && (int) Math.floor(m.pos[2]) == z) {
                out.add(m);
            }
        }
        return out;
    }

    /**
     * Markers on an entity here: the same UUID, or the same name within four blocks of where it
     * was (server NPCs often get a new UUID on every restart).
     */
    public static List<Marker> onEntity(String place, String dimension, String uuid, String name, double x, double y, double z) {
        List<Marker> out = new ArrayList<>();
        for (Marker m : all) {
            if (!FeedbackTarget.ENTITY.equals(m.kind) || !m.in(place, dimension)) {
                continue;
            }
            boolean sameUuid = uuid != null && uuid.equalsIgnoreCase(m.entityUuid);
            boolean nearSameName = m.pos != null && name != null && name.equals(m.entityName)
                    && Math.abs(m.pos[0] - x) < 4 && Math.abs(m.pos[1] - y) < 4 && Math.abs(m.pos[2] - z) < 4;
            if (sameUuid || nearSameName) {
                out.add(m);
            }
        }
        return out;
    }

    /** Markers on slot {@code slotNumber} of the menu titled {@code inventory} here. */
    public static List<Marker> onSlot(String place, String inventory, int slotNumber) {
        List<Marker> out = new ArrayList<>();
        for (Marker m : all) {
            if (FeedbackTarget.SLOT.equals(m.kind) && m.slotNumber == slotNumber && m.place.equalsIgnoreCase(place)
                    && inventory != null && inventory.equals(m.inventory)) {
                out.add(m);
            }
        }
        return out;
    }

    /** Markers on a button labelled {@code text} here. */
    public static List<Marker> onButton(String place, String text) {
        List<Marker> out = new ArrayList<>();
        for (Marker m : all) {
            if (FeedbackTarget.BUTTON.equals(m.kind) && m.place.equalsIgnoreCase(place) && text != null && text.equals(m.buttonText)) {
                out.add(m);
            }
        }
        return out;
    }

    /** Markers on a chat message with exactly this plain text, anywhere. */
    public static List<Marker> onChat(String plain) {
        List<Marker> out = new ArrayList<>();
        if (plain == null || plain.isEmpty()) {
            return out;
        }
        for (Marker m : all) {
            if (FeedbackTarget.CHAT.equals(m.kind) && plain.equals(m.chatText)) {
                out.add(m);
            }
        }
        return out;
    }
}
