package de.ionnetwork.client.blocks;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** A modern block state as the server names it: {@code minecraft:cherry_stairs[facing=east,half=top]}. */
public final class ModernStateName {

    /** The block's name without {@code minecraft:}. */
    public final String block;
    private final Map<String, String> properties = new LinkedHashMap<String, String>();
    private final String full;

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
        StringBuilder name = new StringBuilder("minecraft:").append(block);
        char separator = '[';
        for (Map.Entry<String, String> property : new TreeMap<String, String>(properties).entrySet()) {
            name.append(separator).append(property.getKey()).append('=').append(property.getValue());
            separator = ',';
        }
        full = separator == '[' ? name.toString() : name.append(']').toString();
    }

    /** The state with its properties in alphabetical order, however the server ordered them. */
    public String full() {
        return full;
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
