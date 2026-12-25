package de.ionnetwork.client.blocks;

import java.util.LinkedHashMap;
import java.util.Map;

/** A modern block state as the server names it: {@code minecraft:cherry_stairs[facing=east,half=top]}. */
public final class ModernStateName {

    /** The block's name without {@code minecraft:}. */
    public final String block;
    private final Map<String, String> properties = new LinkedHashMap<String, String>();

    public ModernStateName(String state) {
        int bracket = state.indexOf('[');
        block = ModernAssets.path(bracket < 0 ? state : state.substring(0, bracket));
        if (bracket >= 0 && state.endsWith("]")) {
            for (String property : state.substring(bracket + 1, state.length() - 1).split(",")) {
                int equals = property.indexOf('=');
                if (equals > 0) {
                    properties.put(property.substring(0, equals).trim(), property.substring(equals + 1).trim());
                }
            }
        }
    }

    /** The property's value, or null when the state does not have it. */
    public String property(String name) {
        return properties.get(name);
    }

    public boolean is(String name, String value) {
        return value.equals(properties.get(name));
    }

    /** Whether water stands in the block: by its property, or because the plant only lives in water. */
    public boolean inWater() {
        return is("waterlogged", "true") || block.equals("kelp") || block.equals("kelp_plant")
                || block.equals("seagrass") || block.equals("tall_seagrass");
    }

    @Override
    public String toString() {
        return block + properties;
    }
}
