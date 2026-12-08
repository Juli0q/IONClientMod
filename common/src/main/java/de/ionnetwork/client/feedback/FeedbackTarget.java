package de.ionnetwork.client.feedback;

import com.google.gson.JsonObject;

/**
 * One thing a feedback comment is about: a chat line, an item in a slot, the block or entity under
 * the crosshair, a button, the open screen. {@code label} is what the player sees in the list;
 * {@code data} is everything a developer needs to find it again (ids, names, positions, the
 * text). Sent as {@code {anchor: {kind, label}, element: {kind, label, ...data}}}, the shape the
 * website's comments use.
 */
public final class FeedbackTarget {

    public static final String CHAT = "chat";
    public static final String SLOT = "slot";
    public static final String BLOCK = "block";
    public static final String ENTITY = "entity";
    public static final String BUTTON = "button";
    public static final String SCREEN = "screen";
    public static final String HELD = "held";
    /** HUD texts, snapshot when the Feedback key is pressed (they cannot be clicked). */
    public static final String ACTIONBAR = "actionbar";
    public static final String TITLE = "title";
    public static final String SUBTITLE = "subtitle";
    public static final String BOSSBAR = "bossbar";
    public static final String SIDEBAR = "sidebar";

    public final String kind;
    public final String label;
    public final JsonObject data;
    /** For a chat line: its plain text, which a wording edit starts from. */
    public final String plainText;
    /** Identity for "click again takes it out": the same slot, the same line. */
    public final String key;

    public FeedbackTarget(String kind, String label, JsonObject data, String plainText, String key) {
        this.kind = kind;
        this.label = label == null ? kind : label;
        this.data = data == null ? new JsonObject() : data;
        this.plainText = plainText;
        this.key = key == null ? kind + ":" + this.label : key;
    }

    public JsonObject toJson() {
        JsonObject anchor = new JsonObject();
        anchor.addProperty("kind", kind);
        anchor.addProperty("label", FeedbackText.clip(label, 200));
        JsonObject element = new JsonObject();
        element.addProperty("kind", kind);
        element.addProperty("label", FeedbackText.clip(label, 200));
        for (java.util.Map.Entry<String, com.google.gson.JsonElement> e : data.entrySet()) {
            element.add(e.getKey(), e.getValue());
        }
        JsonObject out = new JsonObject();
        out.add("anchor", anchor);
        out.add("element", element);
        return out;
    }
}
