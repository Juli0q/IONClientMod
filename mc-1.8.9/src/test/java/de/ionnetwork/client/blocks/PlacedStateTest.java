package de.ionnetwork.client.blocks;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class PlacedStateTest {

    private static Map<String, String> standIn(String... pairs) {
        Map<String, String> map = new HashMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    /** Placed on the ground by a player looking north and a little down. */
    private static String onGround(String item, String... standIn) {
        return PlacedState.placed(item, standIn(standIn), "up", "north", "south", false);
    }

    @Test
    public void takesOverTheShapeOfTheStandIn() {
        assertEquals("minecraft:cherry_planks", onGround("cherry_planks", "variant", "acacia"));
        assertEquals("minecraft:cherry_stairs[facing=north,half=top,shape=straight,waterlogged=false]",
                onGround("cherry_stairs", "facing", "north", "half", "top", "shape", "straight"));
        assertEquals("minecraft:cherry_slab[type=top,waterlogged=false]", onGround("cherry_slab", "variant", "acacia", "half", "top"));
        assertEquals("minecraft:cherry_slab[type=double,waterlogged=false]", onGround("cherry_slab", "type", "double"));
        assertEquals("minecraft:cherry_door[facing=west,half=upper,hinge=right,open=false,powered=false]",
                onGround("cherry_door", "facing", "west", "half", "upper", "hinge", "right", "open", "false", "powered", "false"));
        assertEquals("minecraft:tuff_wall[east=low,north=none,south=none,up=true,waterlogged=false,west=none]",
                onGround("tuff_wall", "east", "true", "north", "false", "up", "true", "variant", "cobblestone"));
    }

    @Test
    public void followsTheClickWhereTheStandInHasNoDirection() {
        assertEquals("minecraft:iron_chain[axis=x,waterlogged=true]",
                PlacedState.placed("iron_chain", standIn(), "east", "west", "east", true));
        assertEquals("minecraft:lantern[hanging=true,waterlogged=false]",
                PlacedState.placed("lantern", standIn(), "down", "west", "east", false));
        assertEquals("minecraft:lime_shulker_box[facing=down]",
                PlacedState.placed("lime_shulker_box", standIn(), "down", "west", "east", false));
        assertEquals("minecraft:barrel[facing=up,open=false]", PlacedState.placed("barrel", standIn(), "up", "west", "up", false));
        assertEquals("minecraft:loom[facing=east]", PlacedState.placed("loom", standIn(), "up", "west", "up", false));
    }

    @Test
    public void goesOnWalls() {
        assertEquals("minecraft:cherry_wall_sign[facing=east,waterlogged=false]",
                PlacedState.placed("cherry_sign", standIn("facing", "east"), "east", "west", "east", false));
        assertEquals("minecraft:soul_wall_torch[facing=east]",
                PlacedState.placed("soul_torch", standIn("facing", "east"), "east", "west", "east", false));
        assertEquals("minecraft:soul_torch", PlacedState.placed("soul_torch", standIn("facing", "up"), "east", "west", "east", false));
        assertEquals("minecraft:cherry_button[face=floor,facing=west,powered=false]",
                PlacedState.placed("cherry_button", standIn("facing", "up", "powered", "false"), "up", "west", "east", false));
    }

    @Test
    public void keepsWhatTheStandInDoesNotKnow() {
        assertEquals("minecraft:cherry_trapdoor[facing=south,half=top,open=true,powered=false,waterlogged=true]", PlacedState.changed(
                new ModernStateName("minecraft:cherry_trapdoor[facing=south,half=top,open=false,powered=false,waterlogged=true]"),
                standIn("facing", "south", "half", "top", "open", "true")));
    }
}
