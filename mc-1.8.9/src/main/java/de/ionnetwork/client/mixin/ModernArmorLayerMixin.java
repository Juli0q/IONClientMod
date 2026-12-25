package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernElytra;
import de.ionnetwork.client.blocks.ModernItems;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Armor newer than 1.8 on players, mobs and armor stands. */
@Mixin(LayerArmorBase.class)
public abstract class ModernArmorLayerMixin {

    @Shadow
    public abstract ItemStack getCurrentArmor(EntityLivingBase entity, int slot);

    /** Forge's own method, so it has the same name everywhere. */
    @Inject(method = "getArmorResource(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;ILjava/lang/String;)Lnet/minecraft/util/ResourceLocation;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void ionclient$modernArmor(Entity entity, ItemStack stack, int slot, String type, CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation texture = ModernItems.armorTexture(stack);
        if (texture != null) {
            cir.setReturnValue(texture);
        }
    }

    /** The elytra's stand-in is a leather chestplate. */
    @Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true)
    private void ionclient$elytra(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTicks, float age,
                                  float headYaw, float headPitch, float scale, int slot, CallbackInfo ci) {
        if (slot == 3 && ModernItems.isElytra(getCurrentArmor(entity, slot))) {
            ModernElytra.render(entity, scale);
            ci.cancel();
        }
    }
}
