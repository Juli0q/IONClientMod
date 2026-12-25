package de.ionnetwork.client.text;

/**
 * What {@code ChatStyleMixin} adds to every {@link net.minecraft.util.ChatStyle}: an RGB colour
 * beside the one of the sixteen the game knows. A style with an RGB colour also carries the nearest
 * of the sixteen as its ordinary colour, so everything that asks the style for its colour still
 * gets an answer, and "which style up the chain sets the colour" has one answer for both.
 */
public interface IonRgbStyle {

    /** This style's own RGB colour, or null. */
    Integer ionclient$ownRgb();

    void ionclient$rgb(Integer rgb);

    /** The RGB colour text in this style is drawn in: that of the nearest style that sets a colour, or null. */
    Integer ionclient$rgbInForce();
}
