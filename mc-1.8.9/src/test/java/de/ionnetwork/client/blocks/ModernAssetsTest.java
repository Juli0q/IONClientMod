package de.ionnetwork.client.blocks;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Reads the real modern client jar, so it needs one: {@code -Dionclient.modernTextures.jar=<path>},
 * or the copy the dev run keeps. Skipped without it.
 */
public class ModernAssetsTest {

    private static ModernAssets assets;

    @BeforeClass
    public static void open() throws IOException {
        String path = System.getProperty("ionclient.modernTextures.jar", "run/client/ionclient/modern-textures/client-26.3.jar");
        File jar = new File(path);
        Assume.assumeTrue("no modern client jar at " + jar.getAbsolutePath(), jar.isFile());
        assets = new ModernAssets(jar);
    }

    @AfterClass
    public static void close() throws IOException {
        if (assets != null) {
            assets.close();
        }
    }

    private static List<List<ModernAssets.Choice>> parts(String state) {
        return assets.parts(new ModernStateName(state));
    }

    /** Turning the block and then looking from the usual corner has to show what the modern inventory shows. */
    @Test
    public void turnsItemsTheWayTheInventoryDoes() {
        for (int inventoryTurn : new int[]{45, 135, 225, 315}) {
            ModernAssets.Model model = new ModernAssets.Model(false, true, new ArrayList<ModernAssets.Element>(),
                    new java.util.HashMap<String, String>(), inventoryTurn);
            // Where east ends up, as an angle that grows the way the inventory turns; block states turn against it.
            int shown = (ModernAssets.USUAL_TURN - model.itemTurn() + 360) % 360;
            assertEquals(inventoryTurn, shown);
        }
    }

    @Test
    public void picksTheVariantOfAState() {
        List<List<ModernAssets.Choice>> stairs = parts("minecraft:cherry_stairs[facing=south,half=top,shape=straight,waterlogged=false]");
        assertEquals(1, stairs.size());
        ModernAssets.Choice choice = stairs.get(0).get(0);
        assertEquals("block/cherry_stairs", choice.model);
        assertEquals(180, choice.x);
        assertEquals(90, choice.y);
        assertTrue(choice.uvLock);
        assertEquals("block/cherry_planks", assets.model(choice.model).textures.get("side"));
    }

    @Test
    public void putsMultipartBlocksTogether() {
        assertEquals(1, parts("minecraft:cherry_fence[east=false,north=false,south=false,waterlogged=false,west=false]").size());
        assertEquals(3, parts("minecraft:cherry_fence[east=true,north=true,south=false,waterlogged=false,west=false]").size());
        assertEquals(3, parts("minecraft:tuff_wall[east=low,north=tall,south=none,up=true,waterlogged=false,west=none]").size());
    }

    @Test
    public void knowsWhatItCannotDraw() {
        assertNull(parts("minecraft:not_a_block"));
        assertNull(parts("minecraft:cherry_stairs[facing=up]"));
        assertTrue(parts("minecraft:decorated_pot[cracked=false,facing=north,waterlogged=false]").isEmpty());
        assertTrue(parts("minecraft:light[level=15,waterlogged=false]").isEmpty());
    }

    @Test
    public void takesTheLayerFromTheTextures() {
        assertEquals(ModernAssets.OPAQUE, assets.alpha("block/cherry_planks"));
        assertEquals(ModernAssets.HOLES, assets.alpha("block/cherry_leaves"));
        assertEquals(ModernAssets.BLENDED, assets.alpha("block/honey_block_top"));
    }

    @Test
    public void followsParentsToTheElements() {
        ModernAssets.Model planks = assets.model("block/cherry_planks");
        assertEquals(1, planks.elements.size());
        assertTrue(planks.elements.get(0).isWholeBlock());
        assertEquals("block/cherry_planks", planks.elements.get(0).faces[2].texture);
        assertTrue(assets.model("item/cherry_sign").flat);
        assertNull(assets.model("block/nothing"));
    }

    @Test
    public void drawsShulkerBoxesAndCopperChests() {
        assertEquals(2, assets.model(parts("minecraft:lime_shulker_box[facing=east]").get(0).get(0).model).elements.size());
        for (String type : Arrays.asList("single", "left", "right")) {
            ModernAssets.Choice chest = parts("minecraft:waxed_weathered_copper_chest[facing=north,type=" + type + ",waterlogged=false]").get(0).get(0);
            assertEquals(3, assets.model(chest.model).elements.size());
            assertTrue(assets.hasTexture(assets.model(chest.model).textures.get("particle")));
        }
        for (String texture : SpecialModels.TEXTURES) {
            assertTrue(texture, assets.hasTexture(texture));
        }
    }

    /** Every item offered in the creative inventory has a name, and a picture or a known excuse. */
    @Test
    public void everyListedItemCanBeShown() throws IOException {
        java.util.Map<String, String> names = assets.names();
        List<String> without = new ArrayList<String>();
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/assets/ionclient/modern_blocks/items.txt"), "UTF-8"))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("#")) {
                    continue;
                }
                String name = line.split(" ")[0];
                count++;
                assertTrue(name, names.containsKey("block.minecraft." + name) || names.containsKey("item.minecraft." + name));
                String modelName = assets.itemModel(name);
                ModernAssets.Model model = modelName == null ? null : assets.model(modelName);
                if (model == null || !model.flat && model.elements.isEmpty()) {
                    without.add(name);
                } else if (model.flat) {
                    assertTrue(name, assets.hasTexture(model.textures.get("layer0")));
                    assertTrue(name, !model.textures.containsKey("layer1") || assets.hasTexture(model.textures.get("layer1")));
                } else {
                    for (ModernAssets.Element element : model.elements) {
                        for (ModernAssets.Face face : element.faces) {
                            assertTrue(name, face == null || assets.hasTexture(face.texture));
                        }
                    }
                }
            }
        }
        assertTrue(count > 1000);
        System.out.println("items that keep the 1.8 icon: " + without);
        assertFalse("too many without a picture: " + without, without.size() > 40);
    }

    @Test
    public void picksThePlainPictureOfAnItem() {
        assertEquals("item/netherite_helmet", assets.itemModel("netherite_helmet"));
        assertEquals("item/netherite_spear", assets.itemModel("netherite_spear"));
        assertEquals("item/trident", assets.itemModel("trident"));
        assertEquals("item/red_bundle", assets.itemModel("red_bundle"));
        assertEquals("item/recovery_compass_16", assets.itemModel("recovery_compass"));
        assertEquals(2, assets.model(assets.itemModel("shield")).elements.size());
        assertEquals("item/handheld", assets.model("item/netherite_sword").held);
        assertNull(assets.model("item/netherite_ingot").held);
        assertEquals(0, assets.itemTints("netherite_sword").length);
        assertEquals(1, assets.itemTints("leather_horse_armor").length);
    }

    /** Whatever 1.8 has no armor for has to be found among the modern textures. */
    @Test
    public void findsTheArmorOnABody() {
        assertEquals("entity/equipment/humanoid/netherite", assets.armorTexture("netherite_helmet"));
        assertEquals("entity/equipment/humanoid_leggings/copper", assets.armorTexture("copper_leggings"));
        assertEquals("entity/equipment/humanoid/turtle_scute", assets.armorTexture("turtle_helmet"));
        assertNull(assets.armorTexture("elytra"));
        assertNull(assets.armorTexture("netherite_sword"));
        assertTrue(assets.hasTexture("entity/equipment/wings/elytra"));
    }

    @Test
    public void namesComeFromTheJar() {
        assertEquals("Cherry Planks", assets.names().get("block.minecraft.cherry_planks"));
        assertNotNull(assets.animation("block/magma"));
        assertNull(assets.animation("block/cherry_planks"));
    }
}
