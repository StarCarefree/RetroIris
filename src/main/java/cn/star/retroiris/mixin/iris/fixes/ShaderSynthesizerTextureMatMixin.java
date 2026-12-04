package cn.star.retroiris.mixin.iris.fixes;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.pipeline.fallback.ShaderSynthesizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShaderSynthesizer.class)
public class ShaderSynthesizerTextureMatMixin {
    @ModifyReturnValue(method = "vsh", at = @At("RETURN"), remap = false)
    private static String retroiris$applyTextureMatrix(String original) {
        if (original != null && original.contains("in vec2 UV0;\n") && !original.contains("TextureMat")) {
            return original
                    .replace("in vec2 UV0;\n", "uniform mat4 TextureMat;\nin vec2 UV0;\n")
                    .replace("    texCoord = UV0;\n", "    texCoord = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;\n");
        }
        return original;
    }
}
