package cn.star.retroiris.mixin.iris.uniforms;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.mojang.blaze3d.platform.GlStateManager$TextureState")
public interface TextureStateAccessor {
    @Accessor("binding")
    int retroiris$getBinding();
}
