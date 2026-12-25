package de.ionnetwork.client.hud;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The HUD widgets, in the order they stack while the player has not moved them.
 *
 * <p>Pure Java 8, no Minecraft imports: each version draws them, {@link HudLayout} says where.
 */
public enum HudWidget {

    FPS("fps", "FPS", "Your frames per second", "framerate", Home.FLOW, false,
            HudOption.STYLE, HudOption.BACKGROUND),
    PING("ping", "Ping", "Your delay to the server", "latency ms connection", Home.FLOW, false,
            HudOption.STYLE, HudOption.BACKGROUND),
    CPS("cps", "CPS", "Your clicks per second", "mouse", Home.FLOW, false,
            HudOption.STYLE, HudOption.CPS_BUTTONS, HudOption.BACKGROUND),
    COORDS("coords", "Coordinates", "Your position and the direction you face", "xyz location", Home.FLOW, false,
            HudOption.STYLE, HudOption.POSITION, HudOption.FACING, HudOption.BACKGROUND),
    SPRINT("sprint", "Sprint Status", "When Toggle Sprint or Toggle Sneak is on", "sneaking", Home.FLOW, true,
            HudOption.SPRINT_LINE, HudOption.SNEAK_LINE, HudOption.BACKGROUND),
    KEYSTROKES("keystrokes", "Keystrokes", "Your movement keys and mouse buttons", "wasd lmb rmb cps", Home.FLOW, false,
            HudOption.MOUSE, HudOption.JUMP),
    ARMOR("armor", "Armor", "Your armor, held item and arrows", "armour durability bow pvp", Home.RIGHT_MIDDLE, false,
            HudOption.DIRECTION, HudOption.DURABILITY, HudOption.HELD, HudOption.ARROWS),
    POTIONS("potions", "Potion Effects", "Your active effects and their time left", "status", Home.TOP_RIGHT, false,
            HudOption.EFFECT_STYLE),
    EVENTS("events", "Next Event", "On ION: when the round's next items or event come", "timer countdown spawn wave gold bowbash bedwars",
            Home.FLOW, false, HudOption.EVENTS_SHOWN, HudOption.BACKGROUND),
    RESOURCES("resources", "Resources", "On ION: the bronze, silver and gold you carry", "bedwars piratecraft currency diamond", Home.FLOW, false,
            HudOption.DIRECTION),
    BOW_STATS("bowstats", "Bow Stats", "On ION: your accuracy, kill streak and longest hit in this round",
            "bowbash shots hits distance", Home.FLOW, false,
            HudOption.STATS_STYLE, HudOption.ACCURACY, HudOption.STREAK, HudOption.LONGEST, HudOption.BACKGROUND),
    /** Minecraft's own sidebar: neither added nor removed here, but placed like the others. */
    SIDEBAR("sidebar", "Sidebar", "The server's sidebar", "scoreboard", Home.VANILLA, false);

    /** Where a widget sits until the player drags it. */
    public enum Home {
        /** Stacked from the top-left corner with the other unmoved widgets. */
        FLOW,
        TOP_RIGHT,
        RIGHT_MIDDLE,
        /** Where the game itself draws it; whoever draws the widget says where that is. */
        VANILLA
    }

    /** The key in the settings file. */
    public final String id;
    public final String label;
    /** One line for the list of widgets to add. */
    public final String description;
    /** More words the list's search finds it by. */
    final String keywords;
    public final Home home;
    /** Only where the feature it belongs to exists (1.8.9: vanilla has no sprint or sneak toggle there). */
    public final boolean legacyOnly;
    /** The widget's own settings, then {@link HudOption#SIZE}. */
    public final List<HudOption> options;

    /** Whether this is one of the game's own HUD parts, which cannot be added or removed. */
    public boolean builtIn() {
        return home == Home.VANILLA;
    }

    HudWidget(String id, String label, String description, String keywords, Home home, boolean legacyOnly, HudOption... options) {
        this.id = id;
        this.label = label;
        this.description = description;
        this.keywords = keywords;
        this.home = home;
        this.legacyOnly = legacyOnly;
        List<HudOption> all = new ArrayList<>(Arrays.asList(options));
        all.add(HudOption.SIZE);
        this.options = Collections.unmodifiableList(all);
    }
}
