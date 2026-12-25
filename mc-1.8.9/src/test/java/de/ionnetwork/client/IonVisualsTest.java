package de.ionnetwork.client;

import com.google.gson.JsonObject;
import de.ionnetwork.client.game.IonVisuals;
import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The Visuals page: what it saves, what a damaged file does to it, and which options each version shows. */
public class IonVisualsTest {

    @After
    public void defaults() {
        IonVisuals.read(settings(new JsonObject()));
        IonVisuals.setMenuBlur(false);
        IonVisuals.setMinimalBobbing(false);
        IonVisuals.setDynamicFov(true);
        IonVisuals.setFovStrength(100);
        IonVisuals.setDamageTilt(true);
        IonVisuals.setLowFire(false);
        IonVisuals.setOwnNameTag(false);
        IonVisuals.setItemPhysics(false);
        IonVisuals.setClearWeather(false);
        IonVisuals.setTime(IonVisuals.TIME_SERVER);
    }

    @Test
    public void savedSettingsComeBack() {
        IonVisuals.setMenuBlur(true);
        IonVisuals.setMinimalBobbing(true);
        IonVisuals.setDynamicFov(false);
        IonVisuals.setFovStrength(40);
        IonVisuals.setDamageTilt(false);
        IonVisuals.setLowFire(true);
        IonVisuals.setOwnNameTag(true);
        IonVisuals.setItemPhysics(true);
        IonVisuals.setClearWeather(true);
        IonVisuals.setTime(IonVisuals.TIME_SUNSET);
        JsonObject saved = new JsonObject();
        IonVisuals.write(saved);

        defaults();
        IonVisuals.read(saved);

        assertTrue(IonVisuals.menuBlur());
        assertTrue(IonVisuals.minimalBobbing());
        assertFalse(IonVisuals.dynamicFov());
        assertEquals(40, IonVisuals.fovStrength());
        assertFalse(IonVisuals.damageTilt());
        assertTrue(IonVisuals.lowFire());
        assertTrue(IonVisuals.itemPhysics());
        assertTrue(IonVisuals.ownNameTag());
        assertTrue(IonVisuals.clearWeather());
        assertEquals(IonVisuals.TIME_SUNSET, IonVisuals.time());
    }

    @Test
    public void aFileWithoutThemKeepsTheGameAsItIs() {
        IonVisuals.read(new JsonObject());

        assertFalse(IonVisuals.menuBlur());
        assertFalse(IonVisuals.minimalBobbing());
        assertTrue(IonVisuals.dynamicFov());
        assertEquals(100, IonVisuals.fovStrength());
        assertTrue(IonVisuals.damageTilt());
        assertFalse(IonVisuals.lowFire());
        assertFalse(IonVisuals.ownNameTag());
        assertFalse(IonVisuals.itemPhysics());
        assertFalse(IonVisuals.clearWeather());
        assertEquals(-1L, IonVisuals.fixedTime());
    }

    @Test
    public void wrongValuesAreLeftOut() {
        JsonObject visuals = new JsonObject();
        visuals.addProperty("lowFire", "yes");
        visuals.addProperty("time", "teatime");
        visuals.addProperty("fovStrength", 900);
        visuals.addProperty("ownNameTag", true);
        IonVisuals.read(settings(visuals));

        assertFalse(IonVisuals.lowFire());
        assertEquals(100, IonVisuals.fovStrength());
        assertEquals(IonVisuals.TIME_SERVER, IonVisuals.time());
        assertTrue(IonVisuals.ownNameTag());
    }

    @Test
    public void fovStrengthScalesMovementButNotTheBow() {
        assertEquals(1.5F, IonVisuals.fovModifier(1.5F, 1.0F), 0.0F);
        IonVisuals.setFovStrength(50);
        assertEquals(1.25F, IonVisuals.fovModifier(1.5F, 1.0F), 1.0E-5F);
        assertEquals(0.85F, IonVisuals.fovModifier(0.85F, 0.85F), 1.0E-5F);
        assertEquals(1.25F * 0.85F, IonVisuals.fovModifier(1.5F * 0.85F, 0.85F), 1.0E-5F);
        IonVisuals.setDynamicFov(false);
        assertEquals(0.85F, IonVisuals.fovModifier(1.5F * 0.85F, 0.85F), 0.0F);
    }

    @Test
    public void everyTimeIsATickOfTheDay() {
        for (String time : IonVisuals.TIMES) {
            IonVisuals.setTime(time);
            long ticks = IonVisuals.fixedTime();
            if (IonVisuals.TIME_SERVER.equals(time)) {
                assertEquals(-1L, ticks);
            } else {
                assertTrue(time, ticks >= 0 && ticks < 24000);
            }
        }
    }

    @Test
    public void legacyGetsWhatLaterVersionsHaveInVanilla() {
        List<String> legacy = labels(true);
        List<String> modern = labels(false);

        assertTrue(legacy.containsAll(modern));
        legacy.removeAll(modern);
        assertEquals(4, legacy.size());
        assertTrue(legacy.contains("Menu Blur"));
        assertTrue(legacy.contains("Dynamic FOV"));
        assertTrue(legacy.contains("FOV Strength"));
        assertTrue(legacy.contains("Damage Tilt"));
        assertTrue(modern.contains("Minimal Bobbing"));
        assertTrue(modern.contains("Time of Day"));
    }

    @Test
    public void theButtonsChangeTheSettings() {
        for (IonSettingsMenu.Section section : IonSettingsMenu.page(IonSettingsMenu.PAGE_VISUALS, true, true)) {
            for (IonSettingsMenu.Item item : section.items) {
                IonSettingsMenu.Choice choice = (IonSettingsMenu.Choice) item;
                int before = choice.selected();
                choice.cycle(false);
                assertEquals(item.label, (before + 1) % choice.values().size(), choice.selected());
            }
        }
        // Each one a step on from its default.
        assertTrue(IonVisuals.menuBlur());
        assertTrue(IonVisuals.minimalBobbing());
        assertFalse(IonVisuals.dynamicFov());
        assertEquals(90, IonVisuals.fovStrength());
        assertFalse(IonVisuals.damageTilt());
        assertTrue(IonVisuals.lowFire());
        assertTrue(IonVisuals.itemPhysics());
        assertTrue(IonVisuals.ownNameTag());
        assertTrue(IonVisuals.clearWeather());
        assertEquals(IonVisuals.TIME_SUNRISE, IonVisuals.time());
        assertEquals("Visuals", IonSettingsMenu.pageTitle(IonSettingsMenu.PAGE_VISUALS));
    }

    private static List<String> labels(boolean legacy) {
        List<String> labels = new ArrayList<>();
        for (IonSettingsMenu.Section section : IonSettingsMenu.page(IonSettingsMenu.PAGE_VISUALS, legacy, true)) {
            for (IonSettingsMenu.Item item : section.items) {
                labels.add(item.label);
            }
        }
        return labels;
    }

    private static JsonObject settings(JsonObject visuals) {
        JsonObject settings = new JsonObject();
        settings.add("visuals", visuals);
        return settings;
    }
}
