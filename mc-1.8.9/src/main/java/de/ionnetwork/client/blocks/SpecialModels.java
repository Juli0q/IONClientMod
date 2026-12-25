package de.ionnetwork.client.blocks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Models for shulker boxes, copper chests and the shield, which the modern game draws with code instead of
 * model files. The boxes and texture layout are the closed block's.
 */
final class SpecialModels {

    private static final String PREFIX = "special/";
    private static final String[] COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
    private static final String[] AGES = {"", "_exposed", "_weathered", "_oxidized"};
    private static final int TEXTURE_SIZE = 64;
    private static final String SHIELD = "entity/shield/shield_base_nopattern";

    static final List<String> TEXTURES;

    static {
        List<String> textures = new ArrayList<String>();
        textures.add("entity/shulker/shulker");
        for (String color : COLORS) {
            textures.add("entity/shulker/shulker_" + color);
        }
        for (String age : AGES) {
            for (String half : new String[]{"", "_left", "_right"}) {
                textures.add("entity/chest/copper" + age + half);
            }
        }
        textures.add(SHIELD);
        TEXTURES = Collections.unmodifiableList(textures);
    }

    private SpecialModels() {
    }

    static boolean isSpecial(String model) {
        return model.startsWith(PREFIX);
    }

    /** The parts of a block this class draws, or null for any other block. */
    static List<List<ModernAssets.Choice>> parts(ModernStateName state) {
        String facing = state.property("facing");
        if (state.block.endsWith("shulker_box")) {
            int x = "up".equals(facing) || facing == null ? 0 : "down".equals(facing) ? 180 : 90;
            int y = "east".equals(facing) ? 90 : "south".equals(facing) ? 180 : "west".equals(facing) ? 270 : 0;
            return part(PREFIX + shulkerTexture(state.block), x, y);
        }
        if (state.block.endsWith("copper_chest")) {
            String type = state.property("type");
            int y = "west".equals(facing) ? 90 : "north".equals(facing) ? 180 : "east".equals(facing) ? 270 : 0;
            return part(PREFIX + chestTexture(state.block) + (type == null || type.equals("single") ? "" : "_" + type), 0, y);
        }
        return null;
    }

    static String itemModel(String item) {
        return item.equals("shield") ? PREFIX + SHIELD : item.endsWith("shulker_box") ? PREFIX + shulkerTexture(item)
                : item.endsWith("copper_chest") ? PREFIX + chestTexture(item) : null;
    }

    private static List<List<ModernAssets.Choice>> part(String model, int x, int y) {
        return Collections.singletonList(Collections.singletonList(new ModernAssets.Choice(model, x, y, false, 1)));
    }

    private static String shulkerTexture(String block) {
        return "entity/shulker/shulker" + (block.equals("shulker_box") ? "" : "_" + block.substring(0, block.length() - "_shulker_box".length()));
    }

    /** {@code waxed_exposed_copper_chest} wears {@code copper_exposed}. */
    private static String chestTexture(String block) {
        for (String age : AGES) {
            if (!age.isEmpty() && block.contains(age.substring(1))) {
                return "entity/chest/copper" + age;
            }
        }
        return "entity/chest/copper";
    }

    static ModernAssets.Model model(String name) {
        String texture = name.substring(PREFIX.length());
        List<ModernAssets.Element> boxes;
        if (texture.startsWith("entity/shulker/")) {
            boxes = Arrays.asList(
                    box(texture, 0, 28, 0, 0, 0, 16, 8, 16, true),
                    box(texture, 0, 0, 0, 4, 0, 16, 12, 16, true));
        } else if (texture.equals(SHIELD)) {
            // The plate and the grip behind it.
            boxes = Arrays.asList(
                    shrunk(box(texture, 0, 0, 2, -3, 9, 12, 22, 1, true)),
                    shrunk(box(texture, 26, 0, 7, 5, 3, 2, 6, 6, true)));
        } else if (texture.endsWith("_left")) {
            boxes = Arrays.asList(
                    box(texture, 0, 19, 0, 0, 1, 15, 10, 14, false),
                    box(texture, 0, 0, 0, 9, 1, 15, 5, 14, false),
                    box(texture, 0, 0, 0, 7, 15, 1, 4, 1, false));
        } else if (texture.endsWith("_right")) {
            boxes = Arrays.asList(
                    box(texture, 0, 19, 1, 0, 1, 15, 10, 14, false),
                    box(texture, 0, 0, 1, 9, 1, 15, 5, 14, false),
                    box(texture, 0, 0, 15, 7, 15, 1, 4, 1, false));
        } else {
            boxes = Arrays.asList(
                    box(texture, 0, 19, 1, 0, 1, 14, 10, 14, false),
                    box(texture, 0, 0, 1, 9, 1, 14, 5, 14, false),
                    box(texture, 0, 0, 7, 7, 15, 2, 4, 1, false));
        }
        Map<String, String> textures = new HashMap<String, String>();
        textures.put("particle", texture);
        return new ModernAssets.Model(false, false, boxes, textures, texture.startsWith("entity/chest/") ? 45 : ModernAssets.USUAL_TURN);
    }

    /** The shield is taller than a block; this makes it fit an inventory slot. */
    private static ModernAssets.Element shrunk(ModernAssets.Element box) {
        float[][] corners = {box.from.clone(), box.to.clone()};
        for (float[] corner : corners) {
            for (int i = 0; i < 3; i++) {
                corner[i] = 8 + (corner[i] - 8) * 0.7F;
            }
        }
        return new ModernAssets.Element(corners[0], corners[1], box.shade, box.axis, box.angle, box.origin, box.rescale, box.faces);
    }

    /**
     * A box with an entity texture's layout: the sides in a row, top and bottom above them. Entity
     * models stand on their head; the shulker box is turned back over when drawn ({@code turned}), the
     * chest instead has its texture upside down.
     */
    private static ModernAssets.Element box(String texture, int u, int v, float x, float y, float z, float w, float h, float d,
                                            boolean turned) {
        float a = u + d;
        float b = a + w;
        float top = v + d;
        float bottom = top + h;
        ModernAssets.Face[] faces = new ModernAssets.Face[6];
        if (turned) {
            faces[0] = face(texture, b, top, b + w, v);
            faces[1] = face(texture, a, v, b, top);
            faces[2] = face(texture, b + d, top, b + d + w, bottom);
            faces[3] = face(texture, a, top, b, bottom);
            faces[4] = face(texture, u, top, a, bottom);
            faces[5] = face(texture, b, top, b + d, bottom);
        } else {
            faces[0] = face(texture, a, v, b, top);
            faces[1] = face(texture, b, top, b + w, v);
            faces[2] = face(texture, b, bottom, a, top);
            faces[3] = face(texture, b + d + w, bottom, b + d, top);
            faces[4] = face(texture, a, bottom, u, top);
            faces[5] = face(texture, b + d, bottom, b, top);
        }
        return new ModernAssets.Element(new float[]{x, y, z}, new float[]{x + w, y + h, z + d}, true, -1, 0,
                new float[]{8, 8, 8}, false, faces);
    }

    private static ModernAssets.Face face(String texture, float u1, float v1, float u2, float v2) {
        float scale = 16F / TEXTURE_SIZE;
        return new ModernAssets.Face(texture, false, new float[]{u1 * scale, v1 * scale, u2 * scale, v2 * scale}, 0, -1, -1);
    }
}
