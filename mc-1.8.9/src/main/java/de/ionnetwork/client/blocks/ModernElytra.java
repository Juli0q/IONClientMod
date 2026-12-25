package de.ionnetwork.client.blocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

/** The folded wings of an elytra on somebody's back. */
public final class ModernElytra extends ModelBase {

    private static final ResourceLocation TEXTURE = ModernBlockResources.file("entity/equipment/wings/elytra");
    private static final float FOLDED = (float) Math.toRadians(15);

    private static ModernElytra model;

    private final ModelRenderer left = wing(false);
    private final ModelRenderer right = wing(true);

    private ModelRenderer wing(boolean mirrored) {
        ModelRenderer wing = new ModelRenderer(this, 22, 0);
        wing.mirror = mirrored;
        wing.addBox(mirrored ? 0 : -10, 0, 0, 10, 20, 2, 1);
        wing.setRotationPoint(mirrored ? -5 : 5, 0, 0);
        wing.rotateAngleX = FOLDED;
        wing.rotateAngleZ = mirrored ? FOLDED : -FOLDED;
        return wing;
    }

    public static void render(EntityLivingBase entity, float scale) {
        if (model == null) {
            model = new ModernElytra();
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.pushMatrix();
        // As the game's own body model does it.
        if (entity.isChild()) {
            GlStateManager.scale(0.5F, 0.5F, 0.5F);
            GlStateManager.translate(0, 24 * scale, 0);
        } else if (entity.isSneaking()) {
            GlStateManager.translate(0, 0.2F, 0);
        }
        GlStateManager.translate(0, 0, 0.125F);
        model.left.render(scale);
        model.right.render(scale);
        GlStateManager.popMatrix();
    }
}
