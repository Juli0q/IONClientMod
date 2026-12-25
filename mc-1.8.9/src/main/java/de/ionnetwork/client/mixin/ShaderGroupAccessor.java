package de.ionnetwork.client.mixin;

import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** Menu Blur sets its passes' radius to fit the window's size. */
@Mixin(ShaderGroup.class)
public interface ShaderGroupAccessor {

    @Accessor("listShaders")
    List<Shader> ionclient$passes();
}
