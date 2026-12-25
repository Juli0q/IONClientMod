package de.ionnetwork.client;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IonSettingsTest {

    @Rule
    public final TemporaryFolder config = new TemporaryFolder();

    @After
    public void restore() {
        IonSettings.setOptifineCapes(true);
        IonSettings.setLabyModCapes(true);
        IonSettings.setMinecraftCapes(true);
    }

    @Test
    public void capeSourcesAreOnUntilTurnedOff() {
        assertTrue(IonSettings.optifineCapes());
        assertTrue(IonSettings.labyModCapes());
        assertTrue(IonSettings.minecraftCapes());
    }

    @Test
    public void capeSourcesSurviveARestart() throws Exception {
        IonSettings.load(config.getRoot());
        IonSettings.setOptifineCapes(false);
        IonSettings.setMinecraftCapes(false);
        IonSettings.save();
        IonSettings.setOptifineCapes(true);
        IonSettings.setMinecraftCapes(true);

        IonSettings.load(config.getRoot());

        assertFalse(IonSettings.optifineCapes());
        assertTrue(IonSettings.labyModCapes());
        assertFalse(IonSettings.minecraftCapes());
    }

    @Test
    public void settingsFromBeforeCapesKeepThemOn() throws Exception {
        File file = new File(config.getRoot(), IonSettings.FILE_NAME);
        Files.write(file.toPath(), "{\"showCoins\": false}".getBytes(StandardCharsets.UTF_8));

        IonSettings.load(config.getRoot());

        assertTrue(IonSettings.labyModCapes());
        IonSettings.setShowCoins(true);
    }
}
