package de.ionnetwork.client.macros;

import de.ionnetwork.client.IonSettingsMenu;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The wording and layout of the two macro screens, shared by every version's: the list of macros and
 * the editor for one. Both scroll in a band between header and footer, as the settings do; every y
 * here is before scrolling.
 */
public final class MacroMenu {

    public static final String TITLE_REST = " Client \u00b7 Macros";
    public static final String EDITOR_TITLE_REST = " Client \u00b7 Macro";
    public static final String NEW = "+ New Macro";
    public static final String EMPTY = "No macros yet.";
    public static final String EMPTY_HINT = "A macro sends chat messages or commands when you press its key.";
    public static final String NAME = "Name";
    public static final String SERVERS = "Only on Server";
    public static final String SERVERS_HINT = "Every server";
    public static final String MESSAGE_HINT = "Message or /command";
    public static final String ADD_MESSAGE = "+ Add Message";
    public static final String REMOVE_MESSAGE = "x";
    public static final String DELETE = "Delete";
    public static final String DELETE_CONFIRM = "Really Delete?";
    public static final String KEY_TOOLTIP = "Click, then press a key or a mouse button, with CTRL, SHIFT or ALT held if you "
            + "like. Escape clears it. Pressing the key of a macro that is still running stops it.";
    public static final String SERVERS_TOOLTIP = "Leave it empty to use the macro everywhere, or enter server addresses "
            + "separated by commas.";

    public static final int WIDTH = 2 * IonSettingsMenu.BUTTON_WIDTH + IonSettingsMenu.COLUMN_GAP;
    /** The footer's two buttons are as wide as the columns above them. */
    public static final int RIGHT_COLUMN = IonSettingsMenu.BUTTON_WIDTH + IonSettingsMenu.COLUMN_GAP;
    public static final int ROW_HEIGHT = 26;
    /** The right end of a list row, where a click switches the macro instead of opening it. */
    public static final int SWITCH_WIDTH = 32;
    /** The most of a list row the key's name takes. */
    public static final int KEY_WIDTH = 110;
    public static final int WAIT_WIDTH = 70;
    public static final int REMOVE_WIDTH = 20;
    public static final int GAP = 4;
    /** Text fields draw a border outside themselves; this much smaller they line up with buttons. */
    public static final int FIELD_INSET = 1;

    private static final List<Integer> WAITS = Collections.unmodifiableList(Arrays.asList(0, 5, 10, 20, 40, 60, 100, 200, 600));
    private static final List<String> WAIT_NAMES = Collections.unmodifiableList(
            Arrays.asList("0s", "0.25s", "0.5s", "1s", "2s", "3s", "5s", "10s", "30s"));
    private static final List<String> MODES = Collections.unmodifiableList(Arrays.asList("Send", "Open Chat"));

    private MacroMenu() {
    }

    // ---- the list ---------------------------------------------------------------------------

    public static int left(int screenWidth) {
        return screenWidth / 2 - WIDTH / 2;
    }

    public static IonSettingsMenu.Layout list(int count, int screenWidth, int screenHeight) {
        return band(count * ROW_HEIGHT + 2 * IonSettingsMenu.SCROLLBAR_GAP, screenWidth, screenHeight);
    }

    public static int rowY(int index) {
        return IonSettingsMenu.HEADER_HEIGHT + IonSettingsMenu.SCROLLBAR_GAP + index * ROW_HEIGHT;
    }

    /** The index of the macro whose row is under the mouse, or -1. */
    public static int rowAt(IonSettingsMenu.Layout layout, int count, int mouseX, int mouseY, int scroll, int screenWidth) {
        int left = left(screenWidth);
        if (mouseX < left || mouseX >= left + WIDTH || mouseY < layout.bandTop || mouseY >= layout.bandBottom) {
            return -1;
        }
        int index = Math.floorDiv(mouseY + scroll - rowY(0), ROW_HEIGHT);
        return index >= 0 && index < count ? index : -1;
    }

    public static boolean onSwitch(int mouseX, int screenWidth) {
        return mouseX >= left(screenWidth) + WIDTH - SWITCH_WIDTH;
    }

    // ---- the editor -------------------------------------------------------------------------

    /** How many message lines the editor shows: an auto text only has the one. */
    public static int lines(IonMacro macro) {
        return macro.openChat ? 1 : macro.messages.size();
    }

    public static final int LABELS_Y = IonSettingsMenu.HEADER_HEIGHT + IonSettingsMenu.SECTION_GAP;
    public static final int FIELDS_Y = LABELS_Y + IonSettingsMenu.HEADING_HEIGHT;
    public static final int BUTTONS_Y = FIELDS_Y + IonSettingsMenu.ROW_HEIGHT;
    public static final int MESSAGES_LABEL_Y = BUTTONS_Y + IonSettingsMenu.ROW_HEIGHT + IonSettingsMenu.SECTION_GAP;

    public static int lineY(int index) {
        return MESSAGES_LABEL_Y + IonSettingsMenu.HEADING_HEIGHT + index * IonSettingsMenu.ROW_HEIGHT;
    }

    /** A message field's width: the first has no wait before it, and an only line cannot be removed. */
    public static int lineWidth(IonMacro macro, int index) {
        return WIDTH - (index > 0 ? WAIT_WIDTH + GAP : 0) - (lines(macro) > 1 ? REMOVE_WIDTH + GAP : 0);
    }

    public static boolean canAdd(IonMacro macro) {
        return !macro.openChat && macro.messages.size() < IonMacro.MAX_MESSAGES;
    }

    public static IonSettingsMenu.Layout editor(IonMacro macro, int screenWidth, int screenHeight) {
        int rows = lines(macro) + (canAdd(macro) ? 1 : 0);
        return band(lineY(rows) - IonSettingsMenu.HEADER_HEIGHT, screenWidth, screenHeight);
    }

    private static IonSettingsMenu.Layout band(int content, int screenWidth, int screenHeight) {
        int top = IonSettingsMenu.HEADER_HEIGHT;
        int bottom = screenHeight - IonSettingsMenu.FOOTER_HEIGHT;
        return new IonSettingsMenu.Layout(top, bottom, Math.max(0, content - (bottom - top)),
                left(screenWidth) + WIDTH + IonSettingsMenu.SCROLLBAR_GAP);
    }

    public static String messagesLabel(IonMacro macro) {
        return macro.openChat ? "Text" : "Messages";
    }

    public static IonSettingsMenu.Choice mode(IonMacro macro) {
        return new IonSettingsMenu.Choice("On Press", "Send: the key sends the messages, one after the other. Open Chat: it "
                + "opens the chat with the text written in it, for you to finish and send.", true, false) {
            @Override
            public List<String> values() {
                return MODES;
            }

            @Override
            public int selected() {
                return macro.openChat ? 1 : 0;
            }

            @Override
            public void select(int index) {
                macro.openChat = index == 1;
            }
        };
    }

    public static IonSettingsMenu.Choice wait(IonMacro.Message message) {
        return new IonSettingsMenu.Choice("Wait", "How long to wait after the message above. Shift-click goes back.", true, false) {
            @Override
            public List<String> values() {
                return WAIT_NAMES;
            }

            /** The nearest step at or below what a hand-edited file says. */
            @Override
            public int selected() {
                int index = 0;
                while (index + 1 < WAITS.size() && WAITS.get(index + 1) <= message.waitTicks) {
                    index++;
                }
                return index;
            }

            @Override
            public void select(int index) {
                message.waitTicks = WAITS.get(index);
            }
        };
    }
}
