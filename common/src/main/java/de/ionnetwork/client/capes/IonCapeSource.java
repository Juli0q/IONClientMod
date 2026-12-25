package de.ionnetwork.client.capes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ionnetwork.client.IonSettings;

import java.net.URI;
import java.util.Locale;
import java.util.UUID;

/**
 * The services a player's cape is looked up at, in the order they are asked: the first one that has
 * a cape for the player decides, and it goes over the player's Minecraft cape.
 *
 * <p>None of the three has a documented API; these are the addresses their own mods use, as they
 * answered in December 2026. OptiFine and LabyMod send the image itself (404 without a cape),
 * MinecraftCapes a profile that names it.
 */
public enum IonCapeSource {

    OPTIFINE("OptiFine") {
        @Override
        public String url(UUID id, String name) {
            return "http://s.optifine.net/capes/" + name + ".png";
        }

        @Override
        boolean on() {
            return IonSettings.optifineCapes();
        }
    },

    LABYMOD("LabyMod") {
        @Override
        public String url(UUID id, String name) {
            return "https://dl.labymod.net/capes/" + id;
        }

        @Override
        boolean on() {
            return IonSettings.labyModCapes();
        }
    },

    MINECRAFT_CAPES("MinecraftCapes") {
        @Override
        public String url(UUID id, String name) {
            return "https://api.minecraftcapes.net/profile/" + id.toString().replace("-", "");
        }

        @Override
        boolean on() {
            return IonSettings.minecraftCapes();
        }
    };

    private static final String MINECRAFT_CAPES_DOMAIN = "minecraftcapes.net";

    /** The service's name as its own users know it. */
    public final String displayName;

    IonCapeSource(String displayName) {
        this.displayName = displayName;
    }

    /** Where this service is asked about a player. */
    public abstract String url(UUID id, String name);

    abstract boolean on();

    /** Whether ION Client asks this service: switched on, and not already drawn by another mod. */
    public boolean enabled() {
        return on() && !IonCapes.shownByGame(this);
    }

    /**
     * The address of the cape in a MinecraftCapes profile, or null when the profile has none. An
     * animated cape counts as its first frame (see {@link IonCapeImage#fit}).
     *
     * <p>The address is the profile's to choose, so only an https one on MinecraftCapes' own domain
     * is followed.
     */
    public static String minecraftCapesImage(String profileJson) {
        try {
            JsonElement parsed = new JsonParser().parse(profileJson);
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonObject profile = parsed.getAsJsonObject();
            String url = string(profile, "cape_url");
            if (url == null) {
                url = string(profile, "animated_cape_url");
            }
            if (url == null) {
                return null;
            }
            URI uri = new URI(url);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean ours = host.equals(MINECRAFT_CAPES_DOMAIN) || host.endsWith("." + MINECRAFT_CAPES_DOMAIN);
            return "https".equalsIgnoreCase(uri.getScheme()) && ours ? url : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String string(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
    }
}
