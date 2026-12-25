package de.ionnetwork.client.game;

import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** {@link IonItemPhysics} for the dropped items of 1.8.9. */
public final class ItemPhysicsGame {

    private static final int GL_MODELVIEW_MATRIX = 0x0BA6;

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
        float[] ground = ground(model);
        include(box, model.getGeneralQuads(), ground);
        for (EnumFacing side : EnumFacing.values()) {
            include(box, model.getFaceQuads(side), ground);
        }
        if (box.isEmpty()) {
            // Chests, heads and banners are not made of quads.
            include(box, 0.0F, 0.0F, 0.0F, ground);
            include(box, 1.0F, 1.0F, 1.0F, ground);
        }
        return box;
    }

    /**
     * What the game does to the model on the way to the screen, after {@link #place}, as OpenGL's
     * column by column matrix. The game applies the model's transform itself: under LWJGL3 the fields
     * of ItemTransformVec3f do not have the names a mod is compiled against, and reading them crashes.
     */
    private static float[] ground(IBakedModel model) {
        FloatBuffer buffer = GLAllocation.createDirectFloatBuffer(16);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        if (model.isGui3d()) {
            GlStateManager.scale(0.5F, 0.5F, 0.5F);
        }
        model.getItemCameraTransforms().applyTransform(ItemCameraTransforms.TransformType.GROUND);
        GlStateManager.scale(0.5F, 0.5F, 0.5F);
        GlStateManager.translate(-0.5F, -0.5F, -0.5F);
        GlStateManager.getFloat(GL_MODELVIEW_MATRIX, buffer);
        GlStateManager.popMatrix();
        float[] matrix = new float[16];
        for (int i = 0; i < matrix.length; i++) {
            matrix[i] = buffer.get(i);
        }
        return matrix;
    }

    private static void include(IonItemPhysics.Box box, List<BakedQuad> quads, float[] ground) {
        if (quads == null) {
            // The game's model for what it draws in code (heads, chests, banners) has no lists at all.
            return;
        }
        for (BakedQuad quad : quads) {
            int[] data = quad.getVertexData();
            int size = data.length / 4;
            for (int i = 0; i < data.length; i += size) {
                include(box, Float.intBitsToFloat(data[i]), Float.intBitsToFloat(data[i + 1]), Float.intBitsToFloat(data[i + 2]), ground);
            }
        }
    }

    private static void include(IonItemPhysics.Box box, float x, float y, float z, float[] m) {
        box.include(m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14]);
    }
}
