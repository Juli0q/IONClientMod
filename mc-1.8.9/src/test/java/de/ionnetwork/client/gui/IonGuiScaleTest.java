package de.ionnetwork.client.gui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class IonGuiScaleTest {

    @Test
    public void theLastStepIsTheLargestScaleThatFits() {
        assertEquals(1, IonGuiScale.lastSetting(300, 200, 1.0));
        assertEquals(2, IonGuiScale.lastSetting(854, 480, 1.0));
        assertEquals(4, IonGuiScale.lastSetting(1920, 1080, 1.0));
        assertEquals(6, IonGuiScale.lastSetting(2560, 1440, 1.0));
        assertEquals(9, IonGuiScale.lastSetting(3840, 2160, 1.0));
    }

    @Test
    public void desktopScaleEndsTheListEarlierAndKeepsItRising() {
        // The steps are 1x, 3x, 4x and 6x at 1.45, and 6x already fills a 1440p window.
        assertEquals(4, IonGuiScale.lastSetting(2560, 1440, 1.45));
        assertEquals(0, IonGuiScale.onDesktop(0, 1.45));
        assertEquals(4, IonGuiScale.onDesktop(3, 1.45));
        for (double scale = 1.0; scale <= 3.0; scale += 0.05) {
            for (int setting = 1; setting < 12; setting++) {
                assertTrue(IonGuiScale.onDesktop(setting + 1, scale) > IonGuiScale.onDesktop(setting, scale));
            }
        }
    }

    @Test
    public void clicksGoThroughEveryStepAndBackToAuto() {
        int setting = 0;
        for (int expected : new int[]{1, 2, 3, 4, 5, 6, 0, 1}) {
            setting = IonGuiScale.step(setting, 1, 6);
            assertEquals(expected, setting);
        }
        assertEquals(6, IonGuiScale.step(0, -1, 6));
    }

    @Test
    public void aSettingThatNoLongerFitsGoesToAuto() {
        assertEquals(0, IonGuiScale.step(6, 1, 4));
        assertEquals(1, IonGuiScale.step(-5, 1, 4));
    }
}
