package de.ionnetwork.client.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The settings of the Visuals page: changes to how the player's own screen is drawn. None of them
 * tells the player anything the game would not have shown, and the server never hears of them.
 *
 * <p>They are kept in the {@code visuals} object of the settings file. Each default is the game as
 * it is without the mod.
 *
 * <p>Pure Java 8, no Minecraft imports.
 */
public final class IonVisuals {

    /** {@link #time()} value: the sky follows the server's clock. */
    public static final String TIME_SERVER = "server";
    public static final String TIME_SUNRISE = "sunrise";
    public static final String TIME_DAY = "day";
    public static final String TIME_SUNSET = "sunset";
    public static final String TIME_NIGHT = "night";
    /** Every {@link #time()} value, in the order the settings screen cycles through them. */
    public static final List<String> TIMES = Collections.unmodifiableList(
            Arrays.asList(TIME_SERVER, TIME_SUNRISE, TIME_DAY, TIME_SUNSET, TIME_NIGHT));

    /** How far the first-person fire is moved down, in the units its quads are drawn in (1 is the screen's height). */
    public static final float LOW_FIRE_DROP = 0.3F;

    /** Every {@link #fovStrength()} value in percent, in the order the settings screen cycles through them. */
    public static final List<Integer> FOV_STRENGTHS = Collections.unmodifiableList(
            Arrays.asList(100, 90, 80, 70, 60, 50, 40, 30, 20, 10));

    private static volatile boolean menuBlur;
    private static volatile boolean minimalBobbing;
    private static volatile boolean dynamicFov = true;
    private static volatile int fovStrength = 100;
    private static volatile boolean damageTilt = true;
    private static volatile boolean lowFire;
    private static volatile boolean ownNameTag;
    private static volatile boolean itemPhysics;
    private static volatile boolean clearWeather;
    private static volatile String time = TIME_SERVER;

    private IonVisuals() {
    }

    /** 1.8.9 only: whether the world behind an open menu is blurred, as later versions do. */
    public static boolean menuBlur() {
        return menuBlur;
    }

    public static void setMenuBlur(boolean value) {
        menuBlur = value;
    }

    /** Whether View Bobbing sways only the hand and leaves the world still. */
    public static boolean minimalBobbing() {
        return minimalBobbing;
    }

    public static void setMinimalBobbing(boolean value) {
        minimalBobbing = value;
    }

    /** 1.8.9 only: whether sprinting, flying and speed effects change the field of view. */
    public static boolean dynamicFov() {
        return dynamicFov;
    }

    public static void setDynamicFov(boolean value) {
        dynamicFov = value;
    }

    /** 1.8.9 only: how much of the game's own change of the field of view is kept, in percent; one of {@link #FOV_STRENGTHS}. */
    public static int fovStrength() {
        return fovStrength;
    }

    public static void setFovStrength(int percent) {
        fovStrength = FOV_STRENGTHS.contains(percent) ? percent : 100;
    }

    /**
     * The factor the field of view is multiplied by, after Dynamic FOV and its strength.
     *
     * @param vanilla the game's own factor, from movement and the bow together
     * @param bow     the bow's part of it (1 when none is drawn), which is always kept whole
     */
    public static float fovModifier(float vanilla, float bow) {
        if (!dynamicFov) {
            return bow;
        }
        if (fovStrength == 100) {
            return vanilla;
        }
        return bow * (1.0F + (vanilla / bow - 1.0F) * fovStrength / 100.0F);
    }

    /** 1.8.9 only: whether the camera tilts when the player is hurt. */
    public static boolean damageTilt() {
        return damageTilt;
    }

    public static void setDamageTilt(boolean value) {
        damageTilt = value;
    }

    /** Whether the fire drawn over the screen while the player burns sits lower. */
    public static boolean lowFire() {
        return lowFire;
    }

    public static void setLowFire(boolean value) {
        lowFire = value;
    }

    /** Whether the player's own name tag is drawn in third person. */
    public static boolean ownNameTag() {
        return ownNameTag;
    }

    public static void setOwnNameTag(boolean value) {
        ownNameTag = value;
    }

    /** Whether dropped items tumble and lie on the ground, see {@link IonItemPhysics}. */
    public static boolean itemPhysics() {
        return itemPhysics;
    }

    public static void setItemPhysics(boolean value) {
        itemPhysics = value;
    }

    /** Whether rain, snow and the dark sky that comes with them are left out. */
    public static boolean clearWeather() {
        return clearWeather;
    }

    public static void setClearWeather(boolean value) {
        clearWeather = value;
    }

    /** One of {@link #TIMES}. */
    public static String time() {
        return time;
    }

    public static void setTime(String value) {
        time = TIMES.contains(value) ? value : TIME_SERVER;
    }

    /**
     * The time of day the sky is drawn at, in ticks since sunrise (0 to 23999), or {@code -1} to
     * follow the server's clock.
     */
    public static long fixedTime() {
        switch (time) {
            case TIME_SUNRISE:
                return 23500L;
            case TIME_DAY:
                return 6000L;
            case TIME_SUNSET:
                return 12500L;
            case TIME_NIGHT:
                return 18000L;
            default:
                return -1L;
        }
    }

    // ---- the settings file ------------------------------------------------------------------

    /** Reads the {@code visuals} object of the settings file; anything missing keeps its default. */
    public static void read(JsonObject settings) {
        JsonElement saved = settings.get("visuals");
        if (saved == null || !saved.isJsonObject()) {
            return;
        }
        JsonObject json = saved.getAsJsonObject();
        menuBlur = flag(json, "menuBlur", menuBlur);
        minimalBobbing = flag(json, "minimalBobbing", minimalBobbing);
        dynamicFov = flag(json, "dynamicFov", dynamicFov);
        JsonElement savedStrength = json.get("fovStrength");
        if (savedStrength != null && savedStrength.isJsonPrimitive() && savedStrength.getAsJsonPrimitive().isNumber()) {
            setFovStrength(savedStrength.getAsInt());
        }
        damageTilt = flag(json, "damageTilt", damageTilt);
        lowFire = flag(json, "lowFire", lowFire);
        ownNameTag = flag(json, "ownNameTag", ownNameTag);
        itemPhysics = flag(json, "itemPhysics", itemPhysics);
        clearWeather = flag(json, "clearWeather", clearWeather);
        JsonElement savedTime = json.get("time");
        if (savedTime != null && savedTime.isJsonPrimitive() && savedTime.getAsJsonPrimitive().isString()) {
            setTime(savedTime.getAsString());
        }
    }

    /** Adds the {@code visuals} object to the settings being saved. */
    public static void write(JsonObject settings) {
        JsonObject json = new JsonObject();
        json.addProperty("menuBlur", menuBlur);
        json.addProperty("minimalBobbing", minimalBobbing);
        json.addProperty("dynamicFov", dynamicFov);
        json.addProperty("fovStrength", fovStrength);
        json.addProperty("damageTilt", damageTilt);
        json.addProperty("lowFire", lowFire);
        json.addProperty("ownNameTag", ownNameTag);
        json.addProperty("itemPhysics", itemPhysics);
        json.addProperty("clearWeather", clearWeather);
        json.addProperty("time", time);
        settings.add("visuals", json);
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : fallback;
    }
}
