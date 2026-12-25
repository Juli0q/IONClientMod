package de.ionnetwork.client.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The settings of the Game Modes page: what is drawn around the crosshair, the hearts and the
 * experience bar in ION's rounds. All of it comes from the server and shows nowhere else, so all of
 * it is on until the player switches it off.
 *
 * <p>They are kept in the {@code gameModes} object of the settings file. Pure Java 8, no Minecraft imports.
 */
public final class IonGameModes {

    private static volatile boolean kitBar = true;
    private static volatile boolean flawlessHearts = true;
    private static volatile boolean hitMarker = true;
    private static volatile boolean damageDirection = true;

    private IonGameModes() {
    }

    /** Whether the experience bar counts the kit items ("3/8") in place of the level. */
    public static boolean kitBar() {
        return kitBar;
    }

    public static void setKitBar(boolean value) {
        kitBar = value;
    }

    /** Whether the hearts look like hardcore's until the first death of a round. */
    public static boolean flawlessHearts() {
        return flawlessHearts;
    }

    public static void setFlawlessHearts(boolean value) {
        flawlessHearts = value;
    }

    /** Whether the crosshair marks a shot that hit someone, with its distance. */
    public static boolean hitMarker() {
        return hitMarker;
    }

    public static void setHitMarker(boolean value) {
        hitMarker = value;
    }

    /** Whether an arc around the crosshair shows where a shot came from. */
    public static boolean damageDirection() {
        return damageDirection;
    }

    public static void setDamageDirection(boolean value) {
        damageDirection = value;
    }

    /** Takes what {@code settings} holds; anything missing or unreadable keeps its value. */
    public static void read(JsonObject settings) {
        JsonElement saved = settings.get("gameModes");
        if (saved == null || !saved.isJsonObject()) {
            return;
        }
        JsonObject json = saved.getAsJsonObject();
        kitBar = flag(json, "kitBar", kitBar);
        flawlessHearts = flag(json, "flawlessHearts", flawlessHearts);
        hitMarker = flag(json, "hitMarker", hitMarker);
        damageDirection = flag(json, "damageDirection", damageDirection);
    }

    public static void write(JsonObject settings) {
        JsonObject json = new JsonObject();
        json.addProperty("kitBar", kitBar);
        json.addProperty("flawlessHearts", flawlessHearts);
        json.addProperty("hitMarker", hitMarker);
        json.addProperty("damageDirection", damageDirection);
        settings.add("gameModes", json);
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : fallback;
    }
}
