package de.ionnetwork.client;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class IonRgbTextTest {

    private static final String ORANGE = "\u00a7x\u00a7f\u00a7f\u00a7a\u00a7a\u00a70\u00a70";

    @Test
    public void aColourIsWrittenAsSpigotWritesIt() {
        assertEquals(ORANGE, IonRgbText.code(0xFFAA00));
        assertEquals(IonRgbText.CODE_LENGTH, ORANGE.length());
    }

    @Test
    public void aCodeIsReadWhereItStartsAndNowhereElse() {
        String text = "ab" + ORANGE + "cd";
        assertEquals(0xFFAA00, IonRgbText.colorAt(text, 2));
        assertEquals(-1, IonRgbText.colorAt(text, 0));
        assertEquals(-1, IonRgbText.colorAt(text, 4));
        assertEquals(2, IonRgbText.next(text, 0));
        assertEquals(-1, IonRgbText.next(text, 3));
        assertEquals(0x00FFAA, IonRgbText.colorAt("\u00a7X\u00a70\u00a70\u00a7F\u00a7F\u00a7A\u00a7a", 0));
    }

    @Test
    public void aCodeCutShortOrWithOtherLettersIsNotOne() {
        assertEquals(-1, IonRgbText.next(ORANGE.substring(0, 13), 0));
        assertEquals(-1, IonRgbText.next("\u00a7x\u00a7f\u00a7f\u00a7g\u00a7a\u00a70\u00a70", 0));
        assertEquals(-1, IonRgbText.next("\u00a7x\u00a7ff\u00a7a\u00a7a\u00a70\u00a70\u00a70", 0));
        assertEquals(-1, IonRgbText.next("no codes at all", 0));
    }

    @Test
    public void theSecondOfTwoCodesIsFoundAfterTheFirst() {
        String text = ORANGE + "a" + IonRgbText.code(0x123456) + "b";
        assertEquals(0, IonRgbText.next(text, 0));
        assertEquals(15, IonRgbText.next(text, 14));
        assertEquals(0x123456, IonRgbText.colorAt(text, 15));
    }

    @Test
    public void theShadowIsAQuarterOfTheColour() {
        assertEquals(0x3F2A00, IonRgbText.shadow(0xFFAA00));
        assertEquals(0x3F3F3F, IonRgbText.shadow(0xFFFFFF));
    }

    @Test
    public void componentColoursAreSixHexDigitsAfterAHash() {
        assertEquals(0xFFAA00, IonRgbText.parseHex("#ffaa00"));
        assertEquals(0xFFAA00, IonRgbText.parseHex("#FFAA00"));
        assertEquals(-1, IonRgbText.parseHex("gold"));
        assertEquals(-1, IonRgbText.parseHex("#ffaa0"));
        assertEquals(-1, IonRgbText.parseHex("#ffaa0g"));
        assertEquals(-1, IonRgbText.parseHex(null));
        assertEquals("#00b7ec", IonRgbText.toHex(0x00B7EC));
    }

    @Test
    public void theNearestOfTheSixteenIsTheObviousOne() {
        assertEquals(6, IonRgbText.nearestLegacy(0xFFAA00));
        assertEquals(6, IonRgbText.nearestLegacy(0xF5A623));
        assertEquals(0, IonRgbText.nearestLegacy(0x050505));
        assertEquals(15, IonRgbText.nearestLegacy(0xFAFAFA));
        assertEquals(9, IonRgbText.nearestLegacy(0x6070FF));
    }

    @Test
    public void wrappedTextCarriesAnRgbCodeWhole() {
        assertEquals(ORANGE, IonRgbText.formatAtEnd("a" + ORANGE + "b"));
        assertEquals(ORANGE + "\u00a7l", IonRgbText.formatAtEnd("\u00a7c" + ORANGE + "\u00a7lbold"));
        // One of the sixteen after it replaces it, styles and all.
        assertEquals("\u00a7c", IonRgbText.formatAtEnd(ORANGE + "\u00a7la\u00a7cb"));
        // Without an RGB code it is what the game answers: the last colour, then every style after it.
        assertEquals("\u00a7a\u00a7l\u00a7o", IonRgbText.formatAtEnd("\u00a7c\u00a7lx\u00a7a\u00a7ly\u00a7oz"));
        assertEquals("", IonRgbText.formatAtEnd("plain"));
    }

    @Test
    public void strippingTakesTheMarkerTheGameLeavesBehind() {
        // The game's own pattern removes the six digits and leaves the x.
        assertEquals("ab", IonRgbText.stripMarkers("a\u00a7xb"));
        assertEquals("plain", IonRgbText.stripMarkers("plain"));
    }
}
