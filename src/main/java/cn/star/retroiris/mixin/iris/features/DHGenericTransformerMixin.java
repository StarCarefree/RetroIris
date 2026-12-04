package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.DhTexturesSupport;
import io.github.douira.glsl_transformer.ast.node.TranslationUnit;
import io.github.douira.glsl_transformer.ast.query.Root;
import io.github.douira.glsl_transformer.ast.transform.ASTInjectionPoint;
import io.github.douira.glsl_transformer.ast.transform.ASTParser;
import net.irisshaders.iris.gl.shader.ShaderType;
import net.irisshaders.iris.pipeline.transform.parameter.Parameters;
import net.irisshaders.iris.pipeline.transform.transformer.DHGenericTransformer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DHGenericTransformer.class)
public class DHGenericTransformerMixin {
    @Inject(method = "transform", at = @At("TAIL"), remap = false)
    private static void retroiris$injectDhGenericFallbacks(ASTParser parser, TranslationUnit tree, Root root, Parameters parameters, CallbackInfo ci) {
        if (!DhTexturesSupport.isActive() || parameters.type.glShaderType != ShaderType.FRAGMENT) {
            return;
        }
        if (!root.identifierIndex.has("dh_hasTexture")) {
            tree.parseAndInjectNodes(
                    parser,
                    ASTInjectionPoint.BEFORE_FUNCTIONS,
                    "bool dh_hasTexture() { return false; }",
                    "vec4 dh_sampleTexture() { return vec4(1.0); }"
            );
        }
    }
}
