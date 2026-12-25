package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonBlocksProtocol;
import de.ionnetwork.client.IonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BlockPart;
import net.minecraft.client.renderer.block.model.BlockPartFace;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelRotation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The block items newer than 1.8. In the player's hands each is a 1.8 item with the modern id in its
 * tag ({@link IonBlocksProtocol#ITEM_TAG}): the server reads the tag, and here it decides the icon.
 */
public final class ModernItems {

    private static final String LIST = "/assets/ionclient/modern_blocks/items.txt";

    private static final class Entry {
        final String name;
        final String tab;
        final int item;
        final int data;
        final int protocol;

        Entry(String[] fields) {
            name = fields[0];
            tab = fields[1];
            item = Integer.parseInt(fields[2]);
            data = Integer.parseInt(fields[3]);
            protocol = fields.length > 4 ? Integer.parseInt(fields[4]) : 0;
        }
    }

    private static Map<String, Entry> entries;
    private static Map<String, String> names;
    /** The game's item names by their lower case. */
    private static Map<String, String> vanillaNames;
    /** Never 1.8 itself: a server's own item may well be called "1.8 ...". */
    private static final Pattern VIA_LABEL = Pattern.compile("(?:\u00a7.)*(?:1\\.(?:9|[1-9]\\d)|[2-9]\\d\\.\\d+)(?:\\.\\d+)? (.+?)(?:\u00a7.)*");
    /** Baked for {@link #bakedGeneration}; null for items that keep the 1.8 item's look. */
    private static final Map<String, IBakedModel> MODELS = new HashMap<String, IBakedModel>();
    private static int bakedGeneration = -1;

    private ModernItems() {
    }

    private static synchronized Map<String, Entry> entries() {
        if (entries == null) {
            Map<String, Entry> read = new LinkedHashMap<String, Entry>();
            try (InputStream in = ModernItems.class.getResourceAsStream(LIST);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        Entry entry = new Entry(line.split(" "));
                        read.put(entry.name, entry);
                    }
                }
            } catch (IOException | RuntimeException e) {
                IonClient.LOGGER.warn("Cannot read the list of modern block items", e);
            }
            entries = read;
        }
        return entries;
    }

    /** The textures the flat items need besides the blocks' own. */
    static List<String> textures(ModernAssets assets) {
        List<String> textures = new ArrayList<String>();
        for (String name : entries().keySet()) {
            String modelName = assets.itemModel(name);
            ModernAssets.Model model = modelName == null ? null : assets.model(modelName);
            if (model != null && model.flat) {
                for (String texture : model.textures.values()) {
                    if (texture.startsWith("item/") && !textures.contains(texture) && assets.hasTexture(texture)) {
                        textures.add(texture);
                    }
                }
            }
        }
        return textures;
    }

    /** The items of a creative tab; every item for the search tab. */
    public static List<ItemStack> of(CreativeTabs tab) {
        if (!BlockView.listsModern()) {
            return Collections.emptyList();
        }
        List<ItemStack> stacks = new ArrayList<ItemStack>();
        for (Entry entry : entries().values()) {
            if ((tab == CreativeTabs.tabAllSearch || tab.getTabLabel().equals(entry.tab)) && entry.protocol <= BlockView.protocol()) {
                stacks.add(stack(entry));
            }
        }
        return stacks;
    }

    /** The item for a modern block, as pick block gives it, or null when it has none. */
    public static ItemStack ofBlock(ModernBlockState state) {
        String name = state.block.name.block;
        Entry entry = entries().get(name);
        if (entry == null) {
            // Things on a wall: cherry_wall_sign, soul_wall_torch.
            entry = entries().get(name.replace("_wall_", "_"));
        }
        return entry == null || entry.protocol > BlockView.protocol() ? null : stack(entry);
    }

    private static ItemStack stack(Entry entry) {
        Item item = Item.getItemById(entry.item);
        ItemStack stack = new ItemStack(item == null ? Item.getItemFromBlock(Blocks.stone) : item, 1, item == null ? 0 : entry.data);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(IonBlocksProtocol.ITEM_TAG, "minecraft:" + entry.name);
        stack.setTagCompound(tag);
        // Without the reset the game sets custom names in italics.
        stack.setStackDisplayName("\u00a7r" + displayName(entry.name));
        return stack;
    }

    private static Map<String, String> names() {
        if (names == null) {
            names = ModernBlocks.assets().names();
        }
        return names;
    }

    /**
     * The game's own name for an item that ViaVersion labelled with the version it comes from ("1.19.4
     * Cherry Planks"), or null when {@code shown} is not such a label. The rest has to be the name of an
     * item, so that what a player or a server called it stays.
     */
    public static String vanillaName(ItemStack stack, String shown) {
        if (shown == null || !stack.hasTagCompound() || ModernBlocks.assets() == null) {
            return null;
        }
        Matcher label = VIA_LABEL.matcher(shown);
        if (!label.matches()) {
            return null;
        }
        if (vanillaNames == null) {
            Map<String, String> read = new HashMap<String, String>();
            for (String name : names().values()) {
                read.put(name.toLowerCase(Locale.ROOT), name);
            }
            // Where ViaVersion spells it its own way.
            read.put("red nether brick", "Red Nether Bricks");
            read.put("endstone bricks", "End Stone Bricks");
            read.put("grass path", "Dirt Path");
            read.put("dragons breath", "Dragon's Breath");
            vanillaNames = read;
        }
        String known = vanillaNames.get(label.group(1).toLowerCase(Locale.ROOT));
        // Without the reset the game sets custom names in italics.
        return known == null ? null : "\u00a7r" + known;
    }

    private static String displayName(String name) {
        String known = names().get("block.minecraft." + name);
        return known != null ? known : name.replace('_', ' ');
    }

    /** The modern id an item stands for ({@code cherry_planks}), or null. */
    public static String nameOf(ItemStack stack) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        return tag != null && tag.hasKey(IonBlocksProtocol.ITEM_TAG, 8)
                ? ModernAssets.path(tag.getString(IonBlocksProtocol.ITEM_TAG)) : null;
    }

    /** The look of an item that stands for a modern block, or null for the item's own. */
    public static IBakedModel modelOf(ItemStack stack) {
        String name = stack.hasTagCompound() && BlockView.shown() ? nameOf(stack) : null;
        if (name == null) {
            return null;
        }
        if (bakedGeneration != ModernBlocks.generation()) {
            MODELS.clear();
            bakedGeneration = ModernBlocks.generation();
        }
        if (!MODELS.containsKey(name)) {
            IBakedModel model = null;
            try {
                model = bake(name);
            } catch (RuntimeException e) {
                IonClient.LOGGER.warn("Cannot draw the item {}", name, e);
            }
            MODELS.put(name, model);
        }
        return MODELS.get(name);
    }

    /** The colour of the tinted parts of an item that stands for a modern block, or {@code other}. */
    public static int tintOf(ItemStack stack, int other) {
        String name = stack != null && stack.hasTagCompound() && BlockView.shown() ? nameOf(stack) : null;
        return name == null ? other : ModernTint.of(new ModernStateName(name)).plain;
    }

    private static IBakedModel bake(String name) {
        ModernAssets assets = ModernBlocks.assets();
        String modelName = assets.itemModel(name);
        ModernAssets.Model model = modelName == null ? null : assets.model(modelName);
        if (model == null) {
            return null;
        }
        if (model.flat) {
            return bakeFlat(model.textures.get("layer0"));
        }
        if (model.elements.isEmpty()) {
            return null;
        }
        if (name.endsWith("_stairs")) {
            // 1.8 has the same model for its stairs but turns it its own way; the new ones are to match those beside them.
            return ModernBaker.bakeItem(assets, modelName, 0, transformsOf(new ItemStack(Blocks.oak_stairs)));
        }
        return ModernBaker.bakeItem(assets, modelName, model.itemTurn(), transformsOf(new ItemStack(Blocks.stone)));
    }

    /** The texture as a thin plate, the way the game shows its own flat items. */
    private static IBakedModel bakeFlat(String texture) {
        if (texture == null) {
            return null;
        }
        TextureAtlasSprite sprite = ModernBaker.sprite(texture);
        ModelBlock plate = new ItemModelGenerator().makeItemModel(ModernBlocks.atlas(), ModelBlock.deserialize(
                "{\"parent\":\"builtin/generated\",\"textures\":{\"layer0\":\"" + ModernBlockResources.sprite(texture) + "\"}}"));
        if (plate == null) {
            return null;
        }
        ModernBaker.Quads quads = new ModernBaker.Quads();
        for (BlockPart part : plate.getElements()) {
            for (Map.Entry<EnumFacing, BlockPartFace> face : part.mapFaces.entrySet()) {
                quads.addVanilla(part, face.getKey(), face.getValue(), sprite, ModelRotation.X0_Y0);
            }
        }
        return quads.build(false, sprite, transformsOf(new ItemStack(Items.diamond)), false);
    }

    private static ItemCameraTransforms transformsOf(ItemStack like) {
        return Minecraft.getMinecraft().getRenderItem().getItemModelMesher().getItemModel(like).getItemCameraTransforms();
    }
}
