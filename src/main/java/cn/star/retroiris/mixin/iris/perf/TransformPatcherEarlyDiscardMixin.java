package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.GlslEarlyDiscardOptimizer;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.state.ShaderAttributeInputs;
import net.irisshaders.iris.gl.texture.TextureType;
import net.irisshaders.iris.helpers.Tri;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import net.irisshaders.iris.pipeline.transform.TransformPatcher;
import net.irisshaders.iris.shaderpack.texture.TextureStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(TransformPatcher.class)
public class TransformPatcherEarlyDiscardMixin {
    @ModifyReturnValue(
            method = "patchSodium(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lnet/irisshaders/iris/gl/blending/AlphaTest;Lnet/irisshaders/iris/gl/state/ShaderAttributeInputs;Lit/unimi/dsi/fastutil/objects/Object2ObjectMap;)Ljava/util/Map;",
            at = @At("RETURN"),
            remap = false
    )
    private static Map<PatchShaderType, String> retroiris$optimizeSodiumShaders(
            Map<PatchShaderType, String> original,
            String name,
            String vertex,
            String geometry,
            String tessControl,
            String tessEval,
            String fragment,
            AlphaTest alpha,
            ShaderAttributeInputs inputs,
            Object2ObjectMap<Tri<String, TextureType, TextureStage>, String> textureMap
    ) {
        boolean earlyDiscard = RetroIrisConfig.IrisPerf.GLSL_EARLY_DISCARD_OPTIMIZATION.get();
        boolean cutoutPrepass = RetroIrisConfig.IrisPerf.CUTOUT_DEPTH_PREPASS.get();
        boolean solidPrepass = RetroIrisConfig.IrisPerf.SOLID_DEPTH_PREPASS.get();
        boolean reflectionEarlyOut = RetroIrisConfig.IrisPerf.GLSL_TRANSLUCENT_REFLECTION_EARLY_OUT.get();
        if (!earlyDiscard && !cutoutPrepass && !solidPrepass && !reflectionEarlyOut) {
            return original;
        }
        try {
            return GlslEarlyDiscardOptimizer.optimizeSodiumShaders(
                    name, original, alpha, earlyDiscard, cutoutPrepass, solidPrepass, reflectionEarlyOut
            );
        } catch (Throwable t) {
            return original;
        }
    }
}
