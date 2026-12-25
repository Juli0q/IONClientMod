package de.ionnetwork.client.blocks;

import de.ionnetwork.client.mixin.ModelBakeryAccessor;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockPart;
import net.minecraft.client.renderer.block.model.BlockPartFace;
import net.minecraft.client.renderer.block.model.BlockPartRotation;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelRotation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import org.lwjgl.util.vector.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Turns the parts of a modern block into the quads 1.8.9 draws. */
final class ModernBaker {

    /**
     * Not the FaceBakery behind it: its methods and BlockPart's corners have LWJGL's vector type in their
     * signatures. With the LWJGL 3 runtime on Java 21 that type is renamed before Forge gives the members
     * their names, so they cannot be found from here.
     */
    private static final ModelBakeryAccessor BAKERY = (ModelBakeryAccessor) new ModelBakery(null, null, null);

    /** Tint index of the water around a block; no modern model uses it. */
    static final int WATER_TINT = 0x1057;

    /** How many mixes are baked for a block with more than one part to pick for. */
    private static final int MIXES = 8;
    private static final float WATER_HEIGHT = 14.2F;
    private static final EnumFacing[] SIDES = EnumFacing.values();

    private ModernBaker() {
    }

    /** The baked models of one block; {@link #generation} says for which stitching of the atlas. */
    static final class Baked {
        final int generation;
        private final IBakedModel[] models;
        /** Running totals of the models' weights. */
        private final int[] weights;
        private final IBakedModel[] water = new IBakedModel[2];

        Baked(int generation, IBakedModel[] models, int[] weights) {
            this.generation = generation;
            this.models = models;
            this.weights = weights;
        }

        IBakedModel first() {
            return models[0];
        }

        IBakedModel at(BlockPos pos) {
            if (models.length == 1) {
                return models[0];
            }
            int total = weights[weights.length - 1];
            int pick = (int) ((MathHelper.getPositionRandom(pos) >> 16 & 0x7FFFFFFFL) % total);
            int index = 0;
            while (weights[index] <= pick) {
                index++;
            }
            return models[index];
        }

        /** The water in the block, together with {@code block} when that is drawn in the same go. */
        IBakedModel inWater(IBakedModel block, boolean covered) {
            int index = covered ? 1 : 0;
            IBakedModel model = water[index];
            if (model == null) {
                Quads quads = new Quads();
                quads.addWater(covered ? 16 : WATER_HEIGHT);
                model = quads.build(true, quads.lastSprite, ItemCameraTransforms.DEFAULT, true);
                water[index] = model;
            }
            if (block == null) {
                return model;
            }
            Quads both = new Quads();
            both.addAll(block);
            both.addAll(model);
            return both.build(block.isAmbientOcclusion(), block.getParticleTexture(), ItemCameraTransforms.DEFAULT, true);
        }
    }

    static Baked bake(ModernBlock block) {
        int generation = ModernBlocks.generation();
        ModernAssets assets = ModernBlocks.assets();
        List<List<ModernAssets.Choice>> parts = block.parts;
        IBakedModel[] models;
        int[] weights;
        if (parts.size() == 1) {
            List<ModernAssets.Choice> choices = parts.get(0);
            models = new IBakedModel[choices.size()];
            weights = new int[models.length];
            int total = 0;
            for (int i = 0; i < models.length; i++) {
                Quads quads = new Quads();
                quads.add(assets, choices.get(i));
                models[i] = quads.build(ItemCameraTransforms.DEFAULT);
                total += choices.get(i).weight;
                weights[i] = total;
            }
        } else {
            boolean mixed = false;
            for (List<ModernAssets.Choice> part : parts) {
                mixed |= part.size() > 1;
            }
            models = new IBakedModel[mixed ? MIXES : 1];
            weights = new int[models.length];
            for (int i = 0; i < models.length; i++) {
                Quads quads = new Quads();
                for (int part = 0; part < parts.size(); part++) {
                    quads.add(assets, pick(parts.get(part), i * 31 + part * 17));
                }
                models[i] = quads.build(ItemCameraTransforms.DEFAULT);
                weights[i] = i + 1;
            }
        }
        return new Baked(generation, models, weights);
    }

    private static ModernAssets.Choice pick(List<ModernAssets.Choice> choices, int seed) {
        int total = 0;
        for (ModernAssets.Choice choice : choices) {
            total += choice.weight;
        }
        int pick = seed % total;
        for (ModernAssets.Choice choice : choices) {
            pick -= choice.weight;
            if (pick < 0) {
                return choice;
            }
        }
        return choices.get(0);
    }

    /** An item's model from a block model, seen the way 1.8.9 shows block items. */
    static IBakedModel bakeItem(ModernAssets assets, String model, ItemCameraTransforms transforms) {
        Quads quads = new Quads();
        // 1.8.9 looks at every block item from the same corner; the modern game turns some of them.
        int turn = (assets.model(model).inventoryTurn - ModernAssets.USUAL_TURN + 360) % 360 / 90 * 90;
        quads.add(assets, new ModernAssets.Choice(model, 0, turn, false, 1));
        return quads.build(transforms);
    }

    static TextureAtlasSprite sprite(String texture) {
        return ModernBlocks.atlas().getAtlasSprite(ModernBlockResources.sprite(texture).toString());
    }

    /** Collects quads by the side that can hide them. */
    static final class Quads {
        private final List<BakedQuad> general = new ArrayList<BakedQuad>();
        private final List<List<BakedQuad>> bySide = new ArrayList<List<BakedQuad>>();
        private boolean ambientOcclusion = true;
        private TextureAtlasSprite lastSprite;
        private TextureAtlasSprite particle;

        Quads() {
            for (int i = 0; i < SIDES.length; i++) {
                bySide.add(new ArrayList<BakedQuad>());
            }
        }

        void add(ModernAssets assets, ModernAssets.Choice choice) {
            ModernAssets.Model model = assets.model(choice.model);
            if (model == null) {
                return;
            }
            ambientOcclusion &= model.ambientOcclusion;
            if (particle == null && model.textures.containsKey("particle")) {
                particle = sprite(model.textures.get("particle"));
            }
            ModelRotation turn = ModelRotation.getModelRotation(choice.x, choice.y);
            for (ModernAssets.Element element : model.elements) {
                // OptiFine and Ionium run out of light on a face that sticks out of the block, like a campfire's flame.
                ambientOcclusion &= element.isInsideBlock();
                BlockPartRotation rotation = element.axis < 0 ? null : new BlockPartRotation(
                        new Vector3f(element.origin[0] / 16, element.origin[1] / 16, element.origin[2] / 16),
                        EnumFacing.Axis.values()[element.axis], element.angle, element.rescale);
                for (int side = 0; side < element.faces.length; side++) {
                    ModernAssets.Face face = element.faces[side];
                    if (face != null) {
                        add(element.from, element.to, SIDES[side], face.uv, face.rotation, face.cull, face.tint,
                                sprite(face.texture), turn, rotation, choice.uvLock, element.shade);
                    }
                }
            }
        }

        /** A face of one of the game's own models. */
        void addVanilla(BlockPart part, EnumFacing side, BlockPartFace face, TextureAtlasSprite sprite, ModelRotation turn) {
            general.add(BAKERY.ionclient$bakeQuad(part, face, sprite, side, turn, false));
        }

        void addWater(float height) {
            TextureAtlasSprite still = ModernBlocks.atlas().getAtlasSprite("minecraft:blocks/water_still");
            float[] from = {0, 0, 0};
            float[] to = {16, height, 16};
            for (int side = 0; side < SIDES.length; side++) {
                // Open water has its surface below the edge of the block, so nothing above can hide it.
                int cull = side == 1 && height < 16 ? -1 : side;
                add(from, to, SIDES[side], ModernAssets.defaultUv(side, from, to), 0, cull, WATER_TINT, still,
                        ModelRotation.X0_Y0, null, false, true);
            }
        }

        private void add(float[] from, float[] to, EnumFacing side, float[] uv, int uvTurn, int cull, int tint,
                         TextureAtlasSprite sprite, ModelRotation turn, BlockPartRotation rotation, boolean uvLock, boolean shade) {
            lastSprite = sprite;
            EnumFacing hiddenFrom = cull < 0 ? null : SIDES[cull];
            BlockPartFace face = new BlockPartFace(hiddenFrom, tint, "", new BlockFaceUV(uv.clone(), uvTurn));
            Map<EnumFacing, BlockPartFace> faces = new EnumMap<EnumFacing, BlockPartFace>(EnumFacing.class);
            faces.put(side, face);
            BlockPart part = new BlockPart(new Vector3f(from[0], from[1], from[2]), new Vector3f(to[0], to[1], to[2]),
                    faces, rotation, shade);
            BakedQuad quad = BAKERY.ionclient$bakeQuad(part, face, sprite, side, turn, uvLock);
            (hiddenFrom == null ? general : bySide.get(turn.rotateFace(hiddenFrom).ordinal())).add(quad);
        }

        void addAll(IBakedModel model) {
            general.addAll(model.getGeneralQuads());
            for (EnumFacing side : SIDES) {
                bySide.get(side.ordinal()).addAll(model.getFaceQuads(side));
            }
        }

        IBakedModel build(ItemCameraTransforms transforms) {
            return build(ambientOcclusion, particle != null ? particle : lastSprite, transforms, true);
        }

        IBakedModel build(boolean ambientOcclusion, TextureAtlasSprite particle, ItemCameraTransforms transforms, boolean solid) {
            return new SimpleBakedModel(general, bySide, ambientOcclusion, solid,
                    particle != null ? particle : ModernBlocks.atlas().getMissingSprite(), transforms);
        }
    }
}
