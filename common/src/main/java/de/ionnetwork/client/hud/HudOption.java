package de.ionnetwork.client.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What can be set per HUD widget, in the panel the layout editor opens beside it. The first value is
 * the default. Which widget has which options is {@link HudWidget}'s, the chosen values are kept by
 * {@link HudLayout}.
 */
public enum HudOption {

    STYLE("style", "Style", "Label: \"FPS: 144\". Short: \"144 FPS\".",
            "label", "Label", "short", "Short"),
    BACKGROUND("background", "Background", "A dark box behind the text.",
            "off", "OFF", "on", "ON"),
    CPS_BUTTONS("buttons", "Buttons", "Whose clicks are counted.",
            "both", "Both", "left", "Left"),
    POSITION("position", "Position", "The block you stand in.",
            "on", "ON", "off", "OFF"),
    FACING("facing", "Facing", "The direction you look in.",
            "on", "ON", "off", "OFF"),
    MOUSE("mouse", "Mouse", "The two mouse buttons. Clicks: they turn into your clicks per second while you click.",
            "names", "Names", "clicks", "Clicks", "off", "OFF"),
    JUMP("jump", "Jump Bar", "The bar for your jump key.",
            "on", "ON", "off", "OFF"),
    DIRECTION("layout", "Layout", "The items below each other, or side by side.",
            "column", "Column", "row", "Row"),
    DURABILITY("durability", "Durability", "How much is left of each item: as a number, in percent, as the bar the "
            + "inventory shows, or not at all.",
            "number", "Number", "percent", "Percent", "bar", "Bar", "off", "OFF"),
    HELD("held", "Held Item", "The item in your hand, after the armor.",
            "on", "ON", "off", "OFF"),
    ARROWS("arrows", "Arrows", "How many arrows you carry: while you hold a bow, or whenever you have some.",
            "bow", "With Bow", "always", "Always", "off", "OFF"),
    EFFECT_STYLE("style", "Style", "Full: name, level and time. Compact: only the icon and the time.",
            "full", "Full", "compact", "Compact"),
    EVENTS_SHOWN("show", "Show", "Only the next event, or a list of the next few.",
            "next", "Next", "2", "Next 2", "3", "Next 3", "list", "Next 5"),
    SPRINT_LINE("sprint", "Sprint", "Says when Toggle Sprint is holding sprint.",
            "on", "ON", "off", "OFF"),
    SNEAK_LINE("sneak", "Sneak", "Says when Toggle Sneak is holding sneak.",
            "on", "ON", "off", "OFF"),
    STATS_STYLE("style", "Style", "Label: a line for each, with its name. Short: only the values, in one line.",
            "label", "Label", "short", "Short"),
    ACCURACY("accuracy", "Accuracy", "How many of your shots hit: in percent, as hits out of shots, or both.",
            "both", "43% (17/40)", "percent", "43%", "shots", "17/40", "off", "OFF"),
    STREAK("streak", "Streak", "Your kills since you last died.",
            "on", "ON", "off", "OFF"),
    LONGEST("longest", "Longest Hit", "The distance of your longest hit in this round.",
            "on", "ON", "off", "OFF"),
    /** Every widget has this one, after its own; {@link HudLayout#scale} turns it into a factor. */
    SIZE("size", "Size", "How large it is drawn, on top of your GUI scale.",
            "100", "100%", "125", "125%", "150", "150%", "200", "200%", "50", "50%", "75", "75%");

    /** The key in the settings file, unique within one widget. */
    public final String id;
    public final String label;
    public final String tooltip;
    /** The values as the settings file names them. */
    public final List<String> values;
    /** The values as the buttons name them, in the same order. */
    public final List<String> valueLabels;

    HudOption(String id, String label, String tooltip, String... valuesAndLabels) {
        this.id = id;
        this.label = label;
        this.tooltip = tooltip;
        List<String> values = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < valuesAndLabels.length; i += 2) {
            values.add(valuesAndLabels[i]);
            labels.add(valuesAndLabels[i + 1]);
        }
        this.values = Collections.unmodifiableList(values);
        this.valueLabels = Collections.unmodifiableList(labels);
    }
}
