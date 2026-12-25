package de.ionnetwork.client.capes;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class IonCapeSourceTest {

    private static final UUID NOTCH = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");

    @Test
    public void optifineIsAskedByName() {
        assertEquals("http://s.optifine.net/capes/Notch.png", IonCapeSource.OPTIFINE.url(NOTCH, "Notch"));
    }

    @Test
    public void labyModIsAskedByDashedUuid() {
        assertEquals("https://dl.labymod.net/capes/069a79f4-44e9-4726-a5be-fca90e38aaf5", IonCapeSource.LABYMOD.url(NOTCH, "Notch"));
    }

    @Test
    public void minecraftCapesIsAskedByBareUuid() {
        assertEquals("https://api.minecraftcapes.net/profile/069a79f444e94726a5befca90e38aaf5",
                IonCapeSource.MINECRAFT_CAPES.url(NOTCH, "Notch"));
    }

    // The answers below are trimmed copies of what api.minecraftcapes.net sent in December 2026.

    @Test
    public void minecraftCapesProfileNamesItsCape() {
        String json = "{\"animatedCape\":false,\"capeGlint\":false,\"upsideDown\":false,\"animated_cape_url\":null,"
                + "\"cape_url\":\"https://textures.minecraftcapes.net/capes/d1dc.png\",\"ear_url\":null,"
                + "\"textures\":{\"cape\":\"iVBORw0KGgo\",\"ears\":null}}";

        assertEquals("https://textures.minecraftcapes.net/capes/d1dc.png", IonCapeSource.minecraftCapesImage(json));
    }

    @Test
    public void minecraftCapesProfileWithoutACape() {
        String json = "{\"animatedCape\":false,\"animated_cape_url\":null,\"cape_url\":null,\"ear_url\":null,"
                + "\"textures\":{\"cape\":null,\"ears\":null}}";

        assertNull(IonCapeSource.minecraftCapesImage(json));
    }

    @Test
    public void minecraftCapesFallsBackToTheAnimatedCape() {
        String json = "{\"animatedCape\":true,\"animated_cape_url\":\"https://textures.minecraftcapes.net/capes/anim.png\","
                + "\"cape_url\":null}";

        assertEquals("https://textures.minecraftcapes.net/capes/anim.png", IonCapeSource.minecraftCapesImage(json));
    }

    @Test
    public void minecraftCapesImageMustComeFromMinecraftCapes() {
        // The address is whatever the profile says, so it is only followed on the service's own domain.
        assertNull(IonCapeSource.minecraftCapesImage("{\"cape_url\":\"https://example.com/cape.png\"}"));
        assertNull(IonCapeSource.minecraftCapesImage("{\"cape_url\":\"http://textures.minecraftcapes.net/capes/a.png\"}"));
        assertNull(IonCapeSource.minecraftCapesImage("{\"cape_url\":\"https://minecraftcapes.net.example.com/a.png\"}"));
        assertNull(IonCapeSource.minecraftCapesImage("{\"cape_url\":\"file:///etc/passwd\"}"));
    }

    @Test
    public void minecraftCapesAnswerThatIsNotAProfile() {
        assertNull(IonCapeSource.minecraftCapesImage("[]"));
        assertNull(IonCapeSource.minecraftCapesImage("<html>"));
        assertNull(IonCapeSource.minecraftCapesImage(""));
    }
}
