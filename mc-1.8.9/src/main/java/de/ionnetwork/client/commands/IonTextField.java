package de.ionnetwork.client.commands;

/** What {@code GuiTextFieldMixin} adds to every 1.8 text field, for the chat box. */
public interface IonTextField {

    /** Colours the text as it is drawn: given a piece of the text and where it starts, returns it with formatting codes. */
    void ionclient$setFormatter(Formatter formatter);

    /** The index of the first character shown. */
    int ionclient$scrollOffset();

    interface Formatter {
        String format(String piece, int offset);
    }
}
