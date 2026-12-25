package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonGameInfo;

import java.util.Arrays;
import java.util.List;

/**
 * The resource widget: which items it counts. The server names them for rounds that are played for
 * something (Bedwars, PirateCraft); each version counts the player's inventory and draws them.
 */
public final class ResourceCounter {

    private static final List<String> SAMPLE = Arrays.asList("minecraft:brick", "minecraft:iron_ingot", "minecraft:gold_ingot");
    private static final int[] SAMPLE_COUNTS = {48, 12, 3};

    private ResourceCounter() {
    }

    /** The items to count; in the layout editor there is always something to see. */
    public static List<String> items(boolean editing) {
        List<String> items = IonGameInfo.resources();
        return items.isEmpty() && editing ? SAMPLE : items;
    }

    /** What to write for the {@code index}th item when the player has {@code carried} of it. */
    public static int count(int index, int carried) {
        return IonGameInfo.resources().isEmpty() ? SAMPLE_COUNTS[index] : carried;
    }
}
