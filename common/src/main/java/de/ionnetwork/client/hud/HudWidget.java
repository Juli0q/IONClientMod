package de.ionnetwork.client.hud;

/**
 * The HUD widgets, in the order they stack while the player has not moved them.
 *
 * <p>Pure Java 8, no Minecraft imports: each version draws them, {@link HudLayout} says where.
 */
public enum HudWidget {

    FPS("fps", "FPS", "Frames per second.", Home.FLOW, false),
    PING("ping", "Ping", "Your connection's delay to the server, as the tab list knows it.", Home.FLOW, false),
    CPS("cps", "CPS", "Your clicks per second, left and right.", Home.FLOW, false),
    COORDS("coords", "Coordinates", "Your position and the direction you face.", Home.FLOW, false),
    SPRINT("sprint", "Sprint Status", "Says when Toggle Sprint or Toggle Sneak holds the key for you.", Home.FLOW, true),
    KEYSTROKES("keystrokes", "Keystrokes", "Your movement keys and mouse buttons, lit while held.", Home.FLOW, false),
    ARMOR("armor", "Armor", "Your armor and held item with what is left of them, and your arrows while you hold a bow.",
            Home.RIGHT_MIDDLE, false),
    POTIONS("potions", "Potion Effects", "Your active effects with their remaining time.", Home.TOP_RIGHT, false),
    /** Minecraft's own sidebar: not switched on or off here, but placed like the others. */
    SIDEBAR("sidebar", "Sidebar", "The server's sidebar.", Home.VANILLA, false);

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
    public final String tooltip;
    public final Home home;
    /** Only where the feature it belongs to exists (1.8.9: vanilla has no sprint or sneak toggle there). */
    public final boolean legacyOnly;

    /** Whether this is one of the game's own HUD parts, which has no switch in the settings. */
    public boolean builtIn() {
        return home == Home.VANILLA;
    }

    HudWidget(String id, String label, String tooltip, Home home, boolean legacyOnly) {
        this.id = id;
        this.label = label;
        this.tooltip = tooltip;
        this.home = home;
        this.legacyOnly = legacyOnly;
    }
}
