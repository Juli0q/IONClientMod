package de.ionnetwork.client;

/**
 * 1.16's RGB text colours for a client whose font only knows the sixteen.
 *
 * <p>In plain text a colour is written the way Spigot and BungeeCord write it: {@code §x} and then
 * the six hex digits, each as a code of its own ({@code §x§f§f§a§a§0§0}). A vanilla 1.8 client reads
 * that as seven colour codes and shows the last digit's colour, so text stays readable for it. In a
 * chat component the colour is {@code "color":"#ffaa00"}, as it is on a modern client.
 *
 * <p>Like any colour code, an RGB code ends bold, italic and the other styles before it.
 *
 * <p>Pure Java 8, no Minecraft imports.
 */
public final class IonRgbText {

    /** The length of an RGB code in plain text. */
    public static final int CODE_LENGTH = 14;

    private static final char SECTION = '\u00a7';
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    /** The sixteen colours of {@code §0} to {@code §f}. */
    private static final int[] LEGACY = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    };

    private IonRgbText() {
    }

    /** The RGB code for {@code rgb}. */
    public static String code(int rgb) {
        char[] code = new char[CODE_LENGTH];
        code[0] = SECTION;
        code[1] = 'x';
        for (int digit = 0; digit < 6; digit++) {
            code[2 + digit * 2] = SECTION;
            code[3 + digit * 2] = HEX[rgb >> (20 - digit * 4) & 0xF];
        }
        return new String(code);
    }

    /** The colour of the RGB code that starts at {@code index}, or -1 when there is none there. */
    public static int colorAt(CharSequence text, int index) {
        if (index < 0 || index + CODE_LENGTH > text.length() || text.charAt(index) != SECTION) {
            return -1;
        }
        char marker = text.charAt(index + 1);
        if (marker != 'x' && marker != 'X') {
            return -1;
        }
        int rgb = 0;
        for (int digit = 0; digit < 6; digit++) {
            if (text.charAt(index + 2 + digit * 2) != SECTION) {
                return -1;
            }
            int value = Character.digit(text.charAt(index + 3 + digit * 2), 16);
            if (value < 0) {
                return -1;
            }
            rgb = rgb << 4 | value;
        }
        return rgb;
    }

    /** Where the next RGB code at or after {@code from} starts, or -1. */
    public static int next(String text, int from) {
        int last = text.length() - CODE_LENGTH;
        for (int index = text.indexOf(SECTION, from); index >= 0 && index <= last; index = text.indexOf(SECTION, index + 1)) {
            if (colorAt(text, index) >= 0) {
                return index;
            }
        }
        return -1;
    }

    /** The colour of the drop shadow under {@code rgb}: a quarter of it, as for the sixteen. */
    public static int shadow(int rgb) {
        return (rgb & 0xFCFCFC) >> 2;
    }

    /** The colour of {@code "#rrggbb"}, or -1 for anything else. */
    public static int parseHex(String color) {
        if (color == null || color.length() != 7 || color.charAt(0) != '#') {
            return -1;
        }
        int rgb = 0;
        for (int index = 1; index < 7; index++) {
            int value = Character.digit(color.charAt(index), 16);
            if (value < 0) {
                return -1;
            }
            rgb = rgb << 4 | value;
        }
        return rgb;
    }

    /** {@code "#rrggbb"} for {@code rgb}. */
    public static String toHex(int rgb) {
        char[] hex = new char[7];
        hex[0] = '#';
        for (int digit = 0; digit < 6; digit++) {
            hex[1 + digit] = HEX[rgb >> (20 - digit * 4) & 0xF];
        }
        return new String(hex);
    }

    /** Which of {@code §0} to {@code §f} (0 to 15) is closest to {@code rgb}: what the rest of the game is told. */
    public static int nearestLegacy(int rgb) {
        int best = 15;
        int bestDistance = Integer.MAX_VALUE;
        for (int index = 0; index < LEGACY.length; index++) {
            int red = (rgb >> 16 & 0xFF) - (LEGACY[index] >> 16 & 0xFF);
            int green = (rgb >> 8 & 0xFF) - (LEGACY[index] >> 8 & 0xFF);
            int blue = (rgb & 0xFF) - (LEGACY[index] & 0xFF);
            int distance = red * red + green * green + blue * blue;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = index;
            }
        }
        return best;
    }

    /**
     * The codes in force at the end of {@code text}, to open the next line of wrapped text with: the
     * last colour (an RGB code whole) and the styles after it.
     */
    public static String formatAtEnd(String text) {
        String format = "";
        int length = text.length();
        for (int index = text.indexOf(SECTION); index >= 0 && index < length - 1; index = text.indexOf(SECTION, index + 1)) {
            if (colorAt(text, index) >= 0) {
                format = text.substring(index, index + CODE_LENGTH);
                index += CODE_LENGTH - 1;
                continue;
            }
            char code = Character.toLowerCase(text.charAt(index + 1));
            if (code >= '0' && code <= '9' || code >= 'a' && code <= 'f') {
                format = "" + SECTION + text.charAt(index + 1);
            } else if (code >= 'k' && code <= 'o' || code == 'r') {
                format = format + SECTION + text.charAt(index + 1);
            }
        }
        return format;
    }

    /** {@code text} without its RGB codes' {@code §x}, which {@code §[0-9a-fk-or]} stripping leaves behind. */
    public static String stripMarkers(String text) {
        if (text == null || text.indexOf(SECTION) < 0) {
            return text;
        }
        return text.replace(SECTION + "x", "").replace(SECTION + "X", "");
    }
}
