package de.ionnetwork.client.game;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** {@link IonItemPhysics} for the dropped items of 1.8.9. */
public final class ItemPhysicsGame {

    private static final Map<IBakedModel, IonItemPhysics.Box> BOXES = new WeakHashMap<IBakedModel, IonItemPhysics.Box>();

    private ItemPhysicsGame() {
    }

    /** Whether the item is drawn our way. One that rides something is a server's display and keeps floating. */
    public static boolean applies(EntityItem item) {
        return IonItemPhysics.active() && item.ridingEntity == null;
    }

    public static void advance(EntityItem item, IBakedModel model, float partialTicks) {
        IonItemPhysics.Body body = IonItemPhysics.body(item);
        float speed = MathHelper.sqrt_double(item.motionX * item.motionX + item.motionY * item.motionY + item.motionZ * item.motionZ);
        body.advance(item.ticksExisted + partialTicks, item.getEntityId(), item.onGround || item.isInWater(), speed, !model.isGui3d());
        if (body.looksBelow()) {
            float top = 0.0F;
            for (EntityItem other : item.worldObj.getEntitiesWithinAABB(EntityItem.class,
                    item.getEntityBoundingBox().expand(IonItemPhysics.REACH, 0.1, IonItemPhysics.REACH))) {
                if (other.getEntityId() < item.getEntityId() && other.onGround && other.ridingEntity == null
                        && Math.abs(other.posX - item.posX) < IonItemPhysics.REACH
                        && Math.abs(other.posZ - item.posZ) < IonItemPhysics.REACH
                        && Math.abs(other.posY - item.posY) < 0.1) {
                    top = Math.max(top, IonItemPhysics.body(other).top());
                }
            }
            body.restOn(top);
        }
    }

    /** Moves to where a copy is drawn; the game then scales and draws it as it always does. */
    public static void place(EntityItem item, IBakedModel model, int count, int index) {
        IonItemPhysics.Box box = BOXES.get(model);
        if (box == null) {
            box = measure(model);
            BOXES.put(model, box);
        }
        IonItemPhysics.Pose pose = IonItemPhysics.body(item).pose(box, item.getEntityId(), !model.isGui3d(), count, index);
        GlStateManager.translate(pose.x, pose.y, pose.z);
        GlStateManager.rotate(pose.yaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(pose.tilt, 1.0F, 0.0F, 0.0F);
        GlStateManager.translate(-box.centerX(), -box.centerY(), -box.centerZ());
    }

    private static IonItemPhysics.Box measure(IBakedModel model) {
        IonItemPhysics.Box box = new IonItemPhysics.Box();
        ItemTransformVec3f ground = model.getItemCameraTransforms().getTransform(ItemCameraTransforms.TransformType.GROUND);
        float outer = model.isGui3d() ? 0.5F : 1.0F;
        include(box, model.getGeneralQuads(), ground, outer);
        for (EnumFacing side : EnumFacing.values()) {
            include(box, model.getFaceQuads(side), ground, outer);
        }
        if (box.isEmpty()) {
            // Chests, heads and banners are not made of quads.
            include(box, 0.0F, 0.0F, 0.0F, ground, outer);
            include(box, 1.0F, 1.0F, 1.0F, ground, outer);
        }
        return box;
    }

    private static void include(IonItemPhysics.Box box, List<BakedQuad> quads, ItemTransformVec3f ground, float outer) {
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertexData();
            int size = data.length / 4;
            for (int i = 0; i < data.length; i += size) {
                include(box, Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]), Float.intBitsToFloat(data[i + 2]),
                        ground, outer);
            }
        }
    }

    /** What the game does to a corner of the model on the way to the screen, after {@link #place}. */
    private static void include(IonItemPhysics.Box box, float x, float y, float z, ItemTransformVec3f ground, float outer) {
        box.include(outer * (ground.translation.x + ground.scale.x * (x - 0.5F) * 0.5F),
                outer * (ground.translation.y + ground.scale.y * (y - 0.5F) * 0.5F),
                outer * (ground.translation.z + ground.scale.z * (z - 0.5F) * 0.5F));
    }
}
