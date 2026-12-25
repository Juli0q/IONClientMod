package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonSettingsMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The list of widgets to add to the HUD: what a search finds and where its rows go. The list
 * scrolls in a band between header and footer, as the settings do.
 */
public final class HudPicker {

    public static final String TITLE = "Add Widget";
    public static final String SEARCH_HINT = "Search...";
    /** Room for the title and the search field under it. */
    public static final int HEADER_HEIGHT = 50;
    public static final int TITLE_Y = 8;
    public static final int SEARCH_Y = 23;
    public static final int SEARCH_WIDTH = 200;
    public static final int SEARCH_HEIGHT = 18;
    public static final int ROW_HEIGHT = 26;
    public static final int ROW_HOVER_FILL = 0x30FFFFFF;
    private static final int MAX_ROW_WIDTH = 300;

    public final List<HudWidget> widgets;
    public final IonSettingsMenu.Layout layout;
    public final int left;
    public final int rowWidth;

    public HudPicker(String query, boolean legacy, int screenWidth, int screenHeight) {
        widgets = search(query, legacy);
        rowWidth = Math.min(MAX_ROW_WIDTH, screenWidth - 40);
        left = (screenWidth - rowWidth) / 2;
        int top = HEADER_HEIGHT;
        int bottom = screenHeight - IonSettingsMenu.FOOTER_HEIGHT;
        int content = widgets.size() * ROW_HEIGHT + 2 * IonSettingsMenu.SCROLLBAR_GAP;
        layout = new IonSettingsMenu.Layout(top, bottom, Math.max(0, content - (bottom - top)),
                left + rowWidth + IonSettingsMenu.SCROLLBAR_GAP);
    }

    /** The widgets not on the HUD yet that match every word of {@code query}. */
    public static List<HudWidget> search(String query, boolean legacy) {
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<HudWidget> found = new ArrayList<>();
        for (HudWidget widget : HudWidget.values()) {
            if (widget.builtIn() || HudLayout.on(widget) || widget.legacyOnly && !legacy) {
                continue;
            }
            String text = (widget.label + " " + widget.description + " " + widget.keywords).toLowerCase(Locale.ROOT);
            boolean matches = true;
            for (String word : words) {
                matches &= text.contains(word);
            }
            if (matches) {
                found.add(widget);
            }
        }
        return found;
    }

    public int rowY(int index, int scroll) {
        return layout.bandTop + IonSettingsMenu.SCROLLBAR_GAP + index * ROW_HEIGHT - scroll;
    }

    /** The widget whose row is under the mouse, or null. */
    public HudWidget at(int mouseX, int mouseY, int scroll) {
        if (mouseX < left || mouseX >= left + rowWidth || mouseY < layout.bandTop || mouseY >= layout.bandBottom) {
            return null;
        }
        int index = Math.floorDiv(mouseY - rowY(0, scroll), ROW_HEIGHT);
        return index >= 0 && index < widgets.size() ? widgets.get(index) : null;
    }

    /** What stands in for an empty list. */
    public static String emptyText(String query) {
        return query.trim().isEmpty() ? "Every widget is on your screen already." : "No widget matches your search.";
    }
}
