package de.ionnetwork.client.blocks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.textures.ModernTexturePack;

import java.awt.image.BufferedImage;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads block states, models and textures from the modern client jar the texture pack is built from.
 *
 * <p>This is the modern format, not 1.8.9's: multipart block states, elements turned by any angle,
 * and no render layer anywhere, which modern Minecraft takes from the textures' transparency and so
 * does {@link #alpha}. Files are read when a block first needs them. Safe to use from the chunk
 * workers. No Minecraft classes, so the tests can run it over the whole jar.
 */
public final class ModernAssets implements Closeable {

    /** What a texture's pixels need: nothing special, holes, or blending. */
    public static final int OPAQUE = 0;
    public static final int HOLES = 1;
    public static final int BLENDED = 2;

    private static final String ROOT = "assets/minecraft/";
    private static final int MAX_PARENTS = 32;
    static final int USUAL_TURN = 225;
    private static final String[] ARMOR = {"_helmet", "_chestplate", "_leggings", "_boots"};

    private final ZipFile jar;
    private final Map<String, Model> models = new ConcurrentHashMap<String, Model>();
    private final Map<String, Integer> alphas = new ConcurrentHashMap<String, Integer>();

    public ModernAssets(File jar) throws IOException {
        this.jar = new ZipFile(jar);
    }

    /** One way to draw a part of a block: a model and how it is turned. */
    public static final class Choice {
        public final String model;
        public final int x;
        public final int y;
        public final boolean uvLock;
        public final int weight;

        Choice(String model, int x, int y, boolean uvLock, int weight) {
            this.model = model;
            this.x = x;
            this.y = y;
            this.uvLock = uvLock;
            this.weight = weight;
        }
    }

    /** A model with its parents' elements and textures filled in. */
    public static final class Model {
        /** The parent chain ends in one of the flat item models, drawn from its layer textures. */
        public final boolean flat;
        public final boolean ambientOcclusion;
        public final List<Element> elements;
        /** Texture variables, resolved to texture names without a namespace ({@code block/stone}). */
        public final Map<String, String> textures;
        /** How far the inventory turns the model about y; most blocks are seen at {@link #USUAL_TURN}. */
        public final int inventoryTurn;

        /** The flat model it comes from ({@code item/handheld}), which says how the item is held; else null. */
        public final String held;

        Model(boolean flat, boolean ambientOcclusion, List<Element> elements, Map<String, String> textures, int inventoryTurn) {
            this(flat, ambientOcclusion, elements, textures, inventoryTurn, null);
        }

        Model(boolean flat, boolean ambientOcclusion, List<Element> elements, Map<String, String> textures, int inventoryTurn,
              String held) {
            this.held = held;
            this.inventoryTurn = inventoryTurn;
            this.flat = flat;
            this.ambientOcclusion = ambientOcclusion;
            this.elements = elements;
            this.textures = textures;
        }

        /**
         * The block state turn about y that shows the model in 1.8.9's inventory, which looks at every block
         * from {@link #USUAL_TURN}, as the modern one does. Block states turn the other way round than the
         * inventory: 90 takes east to south.
         */
        int itemTurn() {
            return (USUAL_TURN - inventoryTurn + 360) % 360 / 90 * 90;
        }
    }

    /** One box of a model. Coordinates are in sixteenths of a block. */
    public static final class Element {
        public final float[] from;
        public final float[] to;
        public final boolean shade;
        /** 0 x, 1 y, 2 z, or -1 for a box that is not turned. */
        public final int axis;
        public final float angle;
        public final float[] origin;
        public final boolean rescale;
        /** By 1.8.9's EnumFacing index: down, up, north, south, west, east. Null where there is no face. */
        public final Face[] faces;

        Element(float[] from, float[] to, boolean shade, int axis, float angle, float[] origin, boolean rescale, Face[] faces) {
            this.from = from;
            this.to = to;
            this.shade = shade;
            this.axis = axis;
            this.angle = angle;
            this.origin = origin;
            this.rescale = rescale;
            this.faces = faces;
        }

        boolean isInsideBlock() {
            for (int i = 0; i < 3; i++) {
                if (from[i] < 0 || to[i] > 16) {
                    return false;
                }
            }
            return true;
        }

        boolean isWholeBlock() {
            return axis < 0 && from[0] <= 0 && from[1] <= 0 && from[2] <= 0 && to[0] >= 16 && to[1] >= 16 && to[2] >= 16;
        }
    }

    public static final class Face {
        /** Texture name without a namespace ({@code block/stone}). */
        public final String texture;
        public final boolean blended;
        public final float[] uv;
        public final int rotation;
        /** The side a solid neighbour hides this face from, or -1. */
        public final int cull;
        public final int tint;

        Face(String texture, boolean blended, float[] uv, int rotation, int cull, int tint) {
            this.texture = texture;
            this.blended = blended;
            this.uv = uv;
            this.rotation = rotation;
            this.cull = cull;
            this.tint = tint;
        }
    }

    // Block states

    /**
     * The parts {@code state} is drawn from, each with the choices the game picks from by position.
     * Null when the jar does not know the block or the state, and empty when there is nothing to
     * draw, as for blocks the game draws with special code.
     */
    public List<List<Choice>> parts(ModernStateName state) {
        List<List<Choice>> special = SpecialModels.parts(state);
        if (special != null) {
            return special;
        }
        JsonObject json = json("blockstates/" + state.block + ".json");
        if (json == null) {
            return null;
        }
        List<List<Choice>> parts = new ArrayList<List<Choice>>();
        if (json.has("variants")) {
            boolean known = false;
            for (Map.Entry<String, JsonElement> variant : json.getAsJsonObject("variants").entrySet()) {
                if (matchesKey(variant.getKey(), state)) {
                    add(parts, variant.getValue());
                    known = true;
                    break;
                }
            }
            if (!known) {
                return null;
            }
        } else if (json.has("multipart")) {
            for (JsonElement part : json.getAsJsonArray("multipart")) {
                JsonObject entry = part.getAsJsonObject();
                if (!entry.has("when") || matches(entry.getAsJsonObject("when"), state)) {
                    add(parts, entry.get("apply"));
                }
            }
        }
        return parts;
    }

    private void add(List<List<Choice>> parts, JsonElement apply) {
        List<Choice> choices = new ArrayList<Choice>();
        if (apply.isJsonArray()) {
            for (JsonElement choice : apply.getAsJsonArray()) {
                choices.add(choice(choice.getAsJsonObject()));
            }
        } else {
            choices.add(choice(apply.getAsJsonObject()));
        }
        boolean draws = false;
        for (Choice choice : choices) {
            Model model = model(choice.model);
            draws |= model != null && !model.elements.isEmpty();
        }
        if (draws) {
            parts.add(choices);
        }
    }

    private static Choice choice(JsonObject json) {
        return new Choice(path(json.get("model").getAsString()), integer(json, "x", 0), integer(json, "y", 0),
                json.has("uvlock") && json.get("uvlock").getAsBoolean(), Math.max(1, integer(json, "weight", 1)));
    }

    /** {@code facing=east,half=top}; the empty key matches everything. */
    private static boolean matchesKey(String key, ModernStateName state) {
        if (key.isEmpty()) {
            return true;
        }
        for (String condition : key.split(",")) {
            int equals = condition.indexOf('=');
            if (equals < 0 || !condition.substring(equals + 1).equals(state.property(condition.substring(0, equals)))) {
                return false;
            }
        }
        return true;
    }

    private static boolean matches(JsonObject when, ModernStateName state) {
        for (Map.Entry<String, JsonElement> condition : when.entrySet()) {
            String key = condition.getKey();
            boolean ok;
            if (key.equals("AND") || key.equals("OR")) {
                boolean all = key.equals("AND");
                ok = all;
                for (JsonElement inner : condition.getValue().getAsJsonArray()) {
                    boolean match = matches(inner.getAsJsonObject(), state);
                    ok = all ? ok && match : ok || match;
                }
            } else {
                String value = state.property(key);
                ok = false;
                for (String option : condition.getValue().getAsString().split("\\|")) {
                    ok |= option.equals(value);
                }
            }
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    // Models

    /** The model called {@code name} ({@code block/cherry_planks}), or null when there is none. */
    public Model model(String name) {
        Model model = models.get(name);
        if (model == null) {
            model = SpecialModels.isSpecial(name) ? SpecialModels.model(name) : readModel(name);
            if (model == null) {
                return null;
            }
            models.put(name, model);
        }
        return model;
    }

    private Model readModel(String name) {
        Map<String, JsonElement> textures = new HashMap<String, JsonElement>();
        JsonArray elements = null;
        Boolean ambientOcclusion = null;
        boolean flat = false;
        int inventoryTurn = -1;
        String held = null;
        String next = name;
        for (int depth = 0; next != null && depth < MAX_PARENTS; depth++) {
            if (next.equals("builtin/generated")) {
                flat = true;
                break;
            }
            if (held == null && (next.startsWith("item/handheld") || next.equals("item/crossbow"))) {
                held = next;
            }
            JsonObject json = json("models/" + next + ".json");
            if (json == null) {
                if (depth == 0) {
                    return null;
                }
                break;
            }
            if (json.has("textures")) {
                for (Map.Entry<String, JsonElement> texture : json.getAsJsonObject("textures").entrySet()) {
                    if (!textures.containsKey(texture.getKey())) {
                        textures.put(texture.getKey(), texture.getValue());
                    }
                }
            }
            if (elements == null && json.has("elements")) {
                elements = json.getAsJsonArray("elements");
            }
            if (ambientOcclusion == null && json.has("ambientocclusion")) {
                ambientOcclusion = json.get("ambientocclusion").getAsBoolean();
            }
            if (inventoryTurn < 0 && json.has("display") && json.getAsJsonObject("display").has("gui")) {
                JsonObject gui = json.getAsJsonObject("display").getAsJsonObject("gui");
                inventoryTurn = gui.has("rotation") ? gui.getAsJsonArray("rotation").get(1).getAsInt() : 0;
            }
            next = json.has("parent") ? path(json.get("parent").getAsString()) : null;
        }
        Map<String, String> resolved = new HashMap<String, String>();
        for (String key : textures.keySet()) {
            JsonElement texture = texture(textures, "#" + key);
            if (texture != null) {
                resolved.put(key, spriteOf(texture));
            }
        }
        List<Element> boxes = new ArrayList<Element>();
        if (elements != null) {
            for (JsonElement element : elements) {
                boxes.add(element(element.getAsJsonObject(), textures));
            }
        }
        return new Model(flat, ambientOcclusion == null || ambientOcclusion, Collections.unmodifiableList(boxes), resolved,
                inventoryTurn < 0 ? USUAL_TURN : inventoryTurn, held);
    }

    /** Follows {@code #name} references to the texture they end at: a name, or an object with a "sprite". */
    private static JsonElement texture(Map<String, JsonElement> textures, String reference) {
        String key = reference;
        for (int depth = 0; depth < MAX_PARENTS; depth++) {
            JsonElement value = textures.get(key.startsWith("#") ? key.substring(1) : key);
            if (value == null) {
                return null;
            }
            if (!value.isJsonPrimitive() || !value.getAsString().startsWith("#")) {
                return value;
            }
            key = value.getAsString();
        }
        return null;
    }

    private static String spriteOf(JsonElement texture) {
        return path(texture.isJsonObject() ? texture.getAsJsonObject().get("sprite").getAsString() : texture.getAsString());
    }

    private static Element element(JsonObject json, Map<String, JsonElement> textures) {
        float[] from = floats(json.getAsJsonArray("from"));
        float[] to = floats(json.getAsJsonArray("to"));
        int axis = -1;
        float angle = 0;
        float[] origin = {8, 8, 8};
        boolean rescale = false;
        if (json.has("rotation")) {
            JsonObject rotation = json.getAsJsonObject("rotation");
            origin = rotation.has("origin") ? floats(rotation.getAsJsonArray("origin")) : origin;
            rescale = rotation.has("rescale") && rotation.get("rescale").getAsBoolean();
            if (rotation.has("axis")) {
                axis = "xyz".indexOf(rotation.get("axis").getAsString());
                angle = rotation.get("angle").getAsFloat();
            } else {
                float x = number(rotation, "x");
                float y = number(rotation, "y");
                float z = number(rotation, "z");
                if (Math.abs(x) == 180 && Math.abs(z) == 180) {
                    // Half turns about x and z together are one about y, so this is a turn about y alone.
                    axis = 1;
                    angle = 180 - y;
                } else {
                    axis = x != 0 ? 0 : z != 0 ? 2 : 1;
                    angle = x != 0 ? x : z != 0 ? z : y;
                }
            }
            if (angle == 0) {
                axis = -1;
            }
        }
        boolean shade = !json.has("shade_direction_override") && !(json.has("shade") && !json.get("shade").getAsBoolean());
        Face[] faces = new Face[6];
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("faces").entrySet()) {
            int side = side(entry.getKey());
            JsonObject face = entry.getValue().getAsJsonObject();
            JsonElement texture = texture(textures, face.get("texture").getAsString());
            if (side < 0 || texture == null) {
                continue;
            }
            boolean blended = texture.isJsonObject() && texture.getAsJsonObject().has("force_translucent")
                    && texture.getAsJsonObject().get("force_translucent").getAsBoolean();
            faces[side] = new Face(spriteOf(texture), blended,
                    face.has("uv") ? floats(face.getAsJsonArray("uv")) : defaultUv(side, from, to),
                    integer(face, "rotation", 0), face.has("cullface") ? side(face.get("cullface").getAsString()) : -1,
                    integer(face, "tintindex", -1));
        }
        return new Element(from, to, shade, axis, angle, origin, rescale, faces);
    }

    /** What a face shows without "uv": the part of the texture it covers. 1.8.9 mirrors some sides. */
    static float[] defaultUv(int side, float[] from, float[] to) {
        switch (side) {
            case 0:
                return new float[]{from[0], 16 - to[2], to[0], 16 - from[2]};
            case 1:
                return new float[]{from[0], from[2], to[0], to[2]};
            case 2:
                return new float[]{16 - to[0], 16 - to[1], 16 - from[0], 16 - from[1]};
            case 3:
                return new float[]{from[0], 16 - to[1], to[0], 16 - from[1]};
            case 4:
                return new float[]{from[2], 16 - to[1], to[2], 16 - from[1]};
            default:
                return new float[]{16 - to[2], 16 - to[1], 16 - from[2], 16 - from[1]};
        }
    }

    private static int side(String name) {
        switch (name) {
            case "down":
            case "bottom":
                return 0;
            case "up":
                return 1;
            case "north":
                return 2;
            case "south":
                return 3;
            case "west":
                return 4;
            case "east":
                return 5;
            default:
                return -1;
        }
    }

    // Items

    /** The model of the item {@code name}, or null when the game draws it with special code. */
    public String itemModel(String name) {
        JsonObject model = plainModel(name);
        return model == null ? SpecialModels.itemModel(name) : path(model.get("model").getAsString());
    }

    /** The colours the game gives the layers of the item {@code name} when nothing dyes it; -1 is white. */
    public int[] itemTints(String name) {
        JsonObject model = plainModel(name);
        JsonArray tints = model != null && model.has("tints") ? model.getAsJsonArray("tints") : new JsonArray();
        int[] colors = new int[tints.size()];
        for (int i = 0; i < colors.length; i++) {
            JsonObject tint = tints.get(i).getAsJsonObject();
            JsonElement color = tint.has("default") ? tint.get("default") : tint.get("value");
            colors[i] = color != null && color.isJsonPrimitive() ? color.getAsInt() : -1;
        }
        return colors;
    }

    private JsonObject plainModel(String name) {
        JsonObject json = json("items/" + name + ".json");
        JsonElement model = json == null ? null : json.get("model");
        // A choice by some property of the item (or several models at once): the plain one is good enough.
        for (int depth = 0; model != null && model.isJsonObject() && depth < MAX_PARENTS; depth++) {
            JsonObject object = model.getAsJsonObject();
            String type = object.has("type") ? path(object.get("type").getAsString()) : "";
            if (type.equals("model")) {
                return object;
            }
            if (type.equals("composite")) {
                model = object.getAsJsonArray("models").get(0);
            } else if (type.equals("select") && path(object.get("property").getAsString()).equals("display_context")) {
                // The picture of the inventory: what is held instead (spears, the trident) is drawn for the modern hand.
                model = object.getAsJsonArray("cases").get(0).getAsJsonObject().get("model");
            } else if (type.equals("range_dispatch") && !object.has("fallback")) {
                model = object.getAsJsonArray("entries").get(0).getAsJsonObject().get("model");
            } else {
                model = object.has("fallback") ? object.get("fallback") : object.get("on_false");
            }
        }
        return null;
    }

    /**
     * The texture of the armor {@code item} on a body ({@code entity/equipment/humanoid/netherite}), or null
     * when it is no armor for people.
     */
    public String armorTexture(String item) {
        String material = item.equals("turtle_helmet") ? "turtle_scute" : null;
        for (String piece : ARMOR) {
            if (material == null && item.endsWith(piece)) {
                material = item.substring(0, item.length() - piece.length());
            }
        }
        if (material == null) {
            return null;
        }
        String texture = "entity/equipment/humanoid" + (item.endsWith("_leggings") ? "_leggings/" : "/") + material;
        return hasTexture(texture) ? texture : null;
    }

    /** The jar's English names, by translation key; the other languages are not in the client jar. */
    public Map<String, String> names() {
        Map<String, String> names = new HashMap<String, String>();
        JsonObject json = json("lang/en_us.json");
        if (json != null) {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                if ((entry.getKey().startsWith("block.minecraft.") || entry.getKey().startsWith("item.minecraft.")) && entry.getValue().isJsonPrimitive()) {
                    names.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        }
        return names;
    }

    // Textures

    /** Every block texture in the jar ({@code block/stone}), plus those of the special models. */
    public List<String> blockTextures() {
        List<String> names = new ArrayList<String>(SpecialModels.TEXTURES);
        String prefix = ROOT + "textures/block/";
        for (Enumeration<? extends ZipEntry> entries = jar.entries(); entries.hasMoreElements(); ) {
            String name = entries.nextElement().getName();
            if (name.startsWith(prefix) && name.endsWith(".png")) {
                names.add(name.substring((ROOT + "textures/").length(), name.length() - ".png".length()));
            }
        }
        return names;
    }

    /** Whether there is a block of this name; not every item is one. */
    public boolean isBlock(String name) {
        return jar.getEntry(ROOT + "blockstates/" + name + ".json") != null;
    }

    public boolean hasTexture(String name) {
        return jar.getEntry(ROOT + "textures/" + name + ".png") != null;
    }

    /** {@link #OPAQUE}, {@link #HOLES} or {@link #BLENDED}. */
    public int alpha(String texture) {
        Integer known = alphas.get(texture);
        if (known == null) {
            known = readAlpha(texture);
            alphas.put(texture, known);
        }
        return known;
    }

    private int readAlpha(String texture) {
        BufferedImage image;
        try {
            image = image(texture);
        } catch (IOException e) {
            IonClient.LOGGER.warn("Cannot read the texture {}", texture, e);
            return OPAQUE;
        }
        int alpha = OPAQUE;
        if (image != null) {
            for (int argb : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
                int a = argb >>> 24;
                if (a > 0 && a < 255) {
                    return BLENDED;
                }
                if (a == 0) {
                    alpha = HOLES;
                }
            }
        }
        return alpha;
    }

    /** The texture as the modern game shows it (see {@link ModernTexturePack#readImage}), or null. */
    private BufferedImage image(String texture) throws IOException {
        return ModernTexturePack.readImage(jar, texture);
    }

    /** The same as a PNG file, or null. */
    byte[] png(String texture) throws IOException {
        return ModernTexturePack.readPng(jar, texture);
    }

    /** The "animation" part of the texture's .mcmeta file, or null. */
    JsonObject animation(String texture) {
        JsonObject json = json("textures/" + texture + ".png.mcmeta");
        return json != null && json.has("animation") ? json.getAsJsonObject("animation") : null;
    }

    // Reading

    private JsonObject json(String path) {
        ZipEntry entry = jar.getEntry(ROOT + path);
        if (entry == null) {
            return null;
        }
        try (Reader reader = new InputStreamReader(jar.getInputStream(entry), StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            IonClient.LOGGER.warn("Cannot read {} from the modern client jar", path, e);
            return null;
        }
    }

    static String path(String name) {
        return name.substring(name.indexOf(':') + 1);
    }

    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }

    private static int integer(JsonObject json, String key, int fallback) {
        return json.has(key) ? json.get(key).getAsInt() : fallback;
    }

    private static float number(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsFloat() : 0;
    }

    @Override
    public void close() throws IOException {
        jar.close();
    }
}
