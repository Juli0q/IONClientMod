package de.ionnetwork.client.blocks;

import net.minecraft.block.Block;
import net.minecraft.util.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeColorHelper;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** The colour of a block's tinted faces, which modern Minecraft keeps in code rather than in the models. */
enum ModernTint {

    NONE(0xFFFFFF),
    GRASS(0x91BD59),
    FOLIAGE(0x77AB2F),
    DRY_FOLIAGE(0xA37546),
    BIRCH(0x80A755),
    SPRUCE(0x619961),
    LILY_PAD(0x208030),
    WATER(0x3F76E4),
    STEM(0xE0C71C);

    private static final Set<String> GRASSY = set("grass_block", "short_grass", "tall_grass", "fern", "large_fern",
            "potted_fern", "bush", "sugar_cane", "pink_petals", "wildflowers");

    /** Plants the game moves off the middle of their block, so a row of them does not look like a grid. */
    private static final Set<String> SHIFTED = set("cornflower", "lily_of_the_valley", "wither_rose", "torchflower",
            "open_eyeblossom", "closed_eyeblossom", "bamboo", "bamboo_sapling", "hanging_roots", "mangrove_propagule",
            "crimson_roots", "warped_roots", "nether_sprouts", "seagrass", "tall_seagrass", "small_dripleaf",
            "pointed_dripstone", "pitcher_plant", "bush", "short_dry_grass", "tall_dry_grass", "firefly_bush");
    private static final Set<String> SHIFTED_AND_SUNK = set("short_grass", "fern");

    final int plain;

    ModernTint(int plain) {
        this.plain = plain;
    }

    static ModernTint of(ModernStateName state) {
        String block = state.block;
        if (GRASSY.contains(block)) {
            return GRASS;
        }
        switch (block) {
            case "birch_leaves":
                return BIRCH;
            case "spruce_leaves":
                return SPRUCE;
            case "leaf_litter":
                return DRY_FOLIAGE;
            case "lily_pad":
                return LILY_PAD;
            case "water_cauldron":
                return WATER;
            case "attached_melon_stem":
            case "attached_pumpkin_stem":
                return STEM;
            default:
                return block.endsWith("_leaves") || block.equals("vine") ? FOLIAGE : NONE;
        }
    }

    static Block.EnumOffsetType offsetOf(String block) {
        return SHIFTED.contains(block) ? Block.EnumOffsetType.XZ
                : SHIFTED_AND_SUNK.contains(block) ? Block.EnumOffsetType.XYZ : Block.EnumOffsetType.NONE;
    }

    int at(IBlockAccess world, BlockPos pos) {
        return this == GRASS ? BiomeColorHelper.getGrassColorAtPos(world, pos)
                : this == FOLIAGE ? BiomeColorHelper.getFoliageColorAtPos(world, pos) : plain;
    }

    private static Set<String> set(String... names) {
        return new HashSet<String>(Arrays.asList(names));
    }
}
