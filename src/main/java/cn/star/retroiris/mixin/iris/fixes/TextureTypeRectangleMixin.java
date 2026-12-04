package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.gl.texture.TextureType;
import org.lwjgl.opengl.GL32C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TextureType.class)
public class TextureTypeRectangleMixin {
    @ModifyReturnValue(method = "getGlType", at = @At("RETURN"), remap = false)
    private int retroiris$fixTextureRectangleGlType(int original) {
        return (Object) this == TextureType.TEXTURE_RECTANGLE ? GL32C.GL_TEXTURE_RECTANGLE : original;
    }
}
