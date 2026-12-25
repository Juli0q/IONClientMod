package de.ionnetwork.client.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** {@link IonItemPhysics} for the dropped items of 1.21.1. */
public final class ItemPhysicsGame {

    private static final ModelResourceLocation TRIDENT = ModelResourceLocation.inventory(ResourceLocation.withDefaultNamespace("trident"));
    private static final ModelResourceLocation SPYGLASS = ModelResourceLocation.inventory(ResourceLocation.withDefaultNamespace("spyglass"));

    private static final Map<BakedModel, IonItemPhysics.Box> BOXES = new WeakHashMap<>();

    private ItemPhysicsGame() {
    }

    /** Whether the item is drawn our way. One that rides something or has no weight is a server's display and keeps floating. */
    public static boolean applies(ItemEntity item) {
        return IonItemPhysics.active() && !item.isPassenger() && !item.isNoGravity() && !item.getItem().isEmpty();
    }

    /** The model that is drawn on the ground, which for two items is not the one in the hand. */
    public static BakedModel groundModel(ItemStack stack, BakedModel model) {
        if (stack.is(Items.TRIDENT)) {
            return Minecraft.getInstance().getModelManager().getModel(TRIDENT);
        }
        return stack.is(Items.SPYGLASS) ? Minecraft.getInstance().getModelManager().getModel(SPYGLASS) : model;
    }

    public static boolean flat(ItemStack stack, BakedModel model) {
        return !model.isGui3d() || stack.is(Items.SHIELD);
    }

    public static void advance(ItemEntity item, boolean flat, float partialTick) {
        IonItemPhysics.Body body = IonItemPhysics.body(item);
        body.advance(item.tickCount + partialTick, item.getId(), item.onGround() || item.isInWater(),
                (float) item.getDeltaMovement().length(), flat);
        if (body.looksBelow()) {
            float top = 0.0F;
            for (ItemEntity other : item.level().getEntitiesOfClass(ItemEntity.class,
                    item.getBoundingBox().inflate(IonItemPhysics.REACH, 0.1, IonItemPhysics.REACH))) {
                if (other.getId() < item.getId() && other.onGround() && applies(other)
                        && Math.abs(other.getX() - item.getX()) < IonItemPhysics.REACH
                        && Math.abs(other.getZ() - item.getZ()) < IonItemPhysics.REACH
                        && Math.abs(other.getY() - item.getY()) < 0.1) {
                    top = Math.max(top, IonItemPhysics.body(other).top());
                }
            }
            body.restOn(top);
        }
    }

    /** Moves to where a copy is drawn. */
    public static void place(PoseStack poseStack, ItemEntity item, BakedModel model, boolean flat, int count, int index) {
        IonItemPhysics.Box box = BOXES.computeIfAbsent(model, m -> measure(m, item.getItem().is(Items.SHIELD)));
        IonItemPhysics.Pose pose = IonItemPhysics.body(item).pose(box, item.getId(), flat, count, index);
        poseStack.translate(pose.x, pose.y, pose.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(pose.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pose.tilt));
        poseStack.translate(-box.centerX(), -box.centerY(), -box.centerZ());
    }

    private static IonItemPhysics.Box measure(BakedModel model, boolean shield) {
        PoseStack poseStack = new PoseStack();
        model.getTransforms().getTransform(ItemDisplayContext.GROUND).apply(false, poseStack);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        Matrix4f ground = poseStack.last().pose();
        IonItemPhysics.Box box = new IonItemPhysics.Box();
        if (shield) {
            // The plate and the handle of the game's ShieldModel, drawn upside down and back to front.
            include(box, ground, -0.375F, -0.6875F, -0.3125F);
            include(box, ground, 0.375F, 0.6875F, 0.125F);
            return box;
        }
        if (!model.isCustomRenderer()) {
            RandomSource random = RandomSource.create(42L);
            include(box, ground, model.getQuads(null, null, random));
            for (Direction side : Direction.values()) {
                include(box, ground, model.getQuads(null, side, random));
            }
        }
        if (box.isEmpty()) {
            // Chests, heads and banners are not made of quads.
            include(box, ground, 0.0F, 0.0F, 0.0F);
            include(box, ground, 1.0F, 1.0F, 1.0F);
        }
        return box;
    }

    private static void include(IonItemPhysics.Box box, Matrix4f ground, List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertices();
            int size = data.length / 4;
            for (int i = 0; i < data.length; i += size) {
                include(box, ground, Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]), Float.intBitsToFloat(data[i + 2]));
            }
        }
    }

    private static void include(IonItemPhysics.Box box, Matrix4f ground, float x, float y, float z) {
        Vector3f corner = ground.transformPosition(new Vector3f(x, y, z));
        box.include(corner.x, corner.y, corner.z);
    }
}
