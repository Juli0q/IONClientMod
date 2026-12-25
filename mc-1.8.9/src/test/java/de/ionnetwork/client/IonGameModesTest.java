package de.ionnetwork.client;

import com.google.gson.JsonObject;
import de.ionnetwork.client.game.IonGameModes;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IonGameModesTest {

    @After
    public void restore() {
        IonGameModes.setKitBar(true);
        IonGameModes.setFlawlessHearts(true);
        IonGameModes.setHitMarker(true);
        IonGameModes.setDamageDirection(true);
    }

    @Test
    public void thePageSwitchesEachOnItsOwnAndAllAreOnAtFirst() {
        for (IonSettingsMenu.Section section : IonSettingsMenu.page(IonSettingsMenu.PAGE_GAME_MODES, true, true)) {
            for (IonSettingsMenu.Item item : section.items) {
                IonSettingsMenu.Choice choice = (IonSettingsMenu.Choice) item;
                assertEquals(item.label, 0, choice.selected());
                choice.cycle(false);
            }
        }
        assertFalse(IonGameModes.kitBar());
        assertFalse(IonGameModes.flawlessHearts());
        assertFalse(IonGameModes.hitMarker());
        assertFalse(IonGameModes.damageDirection());
        assertEquals("Game Modes", IonSettingsMenu.pageTitle(IonSettingsMenu.PAGE_GAME_MODES));
    }

    @Test
    public void theyAreKeptInTheSettingsFile() {
        IonGameModes.setHitMarker(false);
        JsonObject json = new JsonObject();
        IonGameModes.write(json);
        IonGameModes.setHitMarker(true);
        IonGameModes.setKitBar(false);
        IonGameModes.read(json);
        assertFalse(IonGameModes.hitMarker());
        assertTrue(IonGameModes.kitBar());
    }

    @Test
    public void aFileWithoutThemChangesNothing() {
        IonGameModes.setHitMarker(false);
        IonGameModes.read(new JsonObject());
        assertFalse(IonGameModes.hitMarker());
    }
}
