package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonClient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Guesses the state of a modern block from what 1.8 made of its stand-in, which mostly is a block of
 * the same shape: stairs, a door, a log. Directions are given by name ({@code north}, {@code up}).
 */
final class PlacedState {

    private static final String LIST = "/assets/ionclient/modern_blocks/states.txt";

    /** Of each block its properties, and of each property its values, the default first. */
    private static Map<String, Map<String, List<String>>> known;

    private PlacedState() {
    }

    private static synchronized Map<String, List<String>> propertiesOf(String block) {
        if (known == null) {
            Map<String, Map<String, List<String>>> read = new HashMap<String, Map<String, List<String>>>();
            try (InputStream in = PlacedState.class.getResourceAsStream(LIST);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    String[] fields = line.split(" ");
                    Map<String, List<String>> properties = new TreeMap<String, List<String>>();
                    for (int i = 1; i < fields.length; i++) {
                        int equals = fields[i].indexOf('=');
                        properties.put(fields[i].substring(0, equals), Arrays.asList(fields[i].substring(equals + 1).split(",")));
                    }
                    read.put(fields[0], properties);
                }
            } catch (IOException | RuntimeException e) {
                IonClient.LOGGER.warn("Cannot read the list of modern block states", e);
            }
            known = read;
        }
        return known.get(block);
    }

    /**
     * The state of a block that was just placed.
     *
     * @param item       the item's name ({@code cherry_sign})
     * @param standIn    the stand-in's properties, with {@code type=double} for a double slab
     * @param clicked    the side of the block it was placed against
     * @param horizontal where the player looks, up and down aside
     * @param towards    the direction from the block to the player
     * @param inWater    whether it replaced still water
     */
    static String placed(String item, Map<String, String> standIn, String clicked, String horizontal, String towards, boolean inWater) {
        boolean onWall = !clicked.equals("up") && !clicked.equals("down");
        String block = item;
        if (onWall && !"up".equals(standIn.get("facing"))) {
            String wall = item.endsWith("torch") ? item.replaceFirst("torch$", "wall_torch")
                    : item.replaceFirst("_(hanging_sign|sign|fan|banner|head|skull)$", "_wall_$1");
            if (!wall.equals(item) && propertiesOf(wall) != null) {
                block = wall;
            }
        }
        Map<String, List<String>> properties = propertiesOf(block);
        if (properties == null) {
            return "minecraft:" + block;
        }
        Map<String, String> state = new TreeMap<String, String>();
        for (Map.Entry<String, List<String>> property : properties.entrySet()) {
            state.put(property.getKey(), property.getValue().get(0));
        }
        put(properties, state, "axis", clicked.equals("up") || clicked.equals("down") ? "y"
                : clicked.equals("east") || clicked.equals("west") ? "x" : "z");
        put(properties, state, "hanging", String.valueOf(clicked.equals("down")));
        put(properties, state, "vertical_direction", clicked);
        put(properties, state, "waterlogged", String.valueOf(inWater));
        boolean followsSide = block.endsWith("_rod") || block.endsWith("shulker_box") || block.startsWith("wall_")
                || block.contains("_wall_") || block.endsWith("amethyst_bud") || block.equals("amethyst_cluster");
        // Of up and down only blocks that can face there take notice.
        put(properties, state, "facing", opposite(horizontal));
        put(properties, state, "facing", followsSide ? clicked : block.equals("observer") ? opposite(towards) : towards);
        if (properties.containsKey("face")) {
            put(properties, state, "face", onWall ? "wall" : clicked.equals("up") ? "floor" : "ceiling");
            put(properties, state, "facing", onWall ? clicked : horizontal);
        }
        copy(standIn, properties, state);
        return name(block, state);
    }

    /** The state {@code before} after its stand-in changed to {@code standIn}: a door that was opened. */
    static String changed(ModernStateName before, Map<String, String> standIn) {
        Map<String, List<String>> properties = propertiesOf(before.block);
        if (properties == null) {
            return "minecraft:" + before.block;
        }
        Map<String, String> state = new TreeMap<String, String>();
        for (Map.Entry<String, List<String>> property : properties.entrySet()) {
            String value = before.property(property.getKey());
            state.put(property.getKey(), value == null ? property.getValue().get(0) : value);
        }
        copy(standIn, properties, state);
        return name(before.block, state);
    }

    /** What the stand-in says goes, as far as the block has the same property. */
    private static void copy(Map<String, String> standIn, Map<String, List<String>> properties, Map<String, String> state) {
        for (Map.Entry<String, String> property : standIn.entrySet()) {
            String name = property.getKey();
            String value = property.getValue();
            if (name.equals("half") && !properties.containsKey("half")) {
                // Slabs.
                name = "type";
            } else if (properties.containsKey(name) && properties.get(name).contains("low")) {
                // The sides of a wall have a height since 1.16.
                value = value.equals("true") ? "low" : value.equals("false") ? "none" : value;
            }
            put(properties, state, name, value);
        }
    }

    private static void put(Map<String, List<String>> properties, Map<String, String> state, String name, String value) {
        List<String> values = properties.get(name);
        if (values != null && values.contains(value)) {
            state.put(name, value);
        }
    }

    private static String name(String block, Map<String, String> state) {
        StringBuilder text = new StringBuilder("minecraft:").append(block);
        char before = '[';
        for (Map.Entry<String, String> property : state.entrySet()) {
            text.append(before).append(property.getKey()).append('=').append(property.getValue());
            before = ',';
        }
        return text.append(']').toString();
    }

    private static String opposite(String direction) {
        switch (direction) {
            case "north": return "south";
            case "south": return "north";
            case "east": return "west";
            case "west": return "east";
            case "up": return "down";
            default: return "up";
        }
    }
}
