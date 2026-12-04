package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.DhTexturesSupport;
import io.github.douira.glsl_transformer.ast.node.TranslationUnit;
import io.github.douira.glsl_transformer.ast.query.Root;
import io.github.douira.glsl_transformer.ast.transform.ASTInjectionPoint;
import io.github.douira.glsl_transformer.ast.transform.ASTParser;
import net.irisshaders.iris.gl.shader.ShaderType;
import net.irisshaders.iris.pipeline.transform.parameter.Parameters;
import net.irisshaders.iris.pipeline.transform.transformer.DHTerrainTransformer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DHTerrainTransformer.class)
public class DHTerrainTransformerMixin {
    @Inject(method = "transform", at = @At("TAIL"), remap = false)
    private static void retroiris$injectDhBlockTextures(ASTParser parser, TranslationUnit tree, Root root, Parameters parameters, CallbackInfo ci) {
        if (!DhTexturesSupport.isActive()) {
            return;
        }
        ShaderType shaderType = parameters.type.glShaderType;
        if (shaderType == ShaderType.VERTEX) {
            if (!root.identifierIndex.has("iris_vBlockPos")) {
                tree.parseAndInjectNodes(
                        parser,
                        ASTInjectionPoint.BEFORE_DECLARATIONS,
                        "out vec3 iris_vBlockPos;",
                        "flat out uvec2 iris_TexId;"
                );
                // 使用顶点网格坐标 vPosition.xyz 避免叠加含小数偏移的 modelOffset 导致纹理随相机漂移
                tree.appendMainFunctionBody(
                        parser,
                        "iris_vBlockPos = vec3(vPosition.xyz); iris_TexId = uvec2(irisExtra.z | (irisExtra.w << 8u), irisExtra.y);"
                );
            }
        } else if (shaderType == ShaderType.FRAGMENT) {
            if (!root.identifierIndex.has("dhBlockAtlas")) {
                tree.parseAndInjectNodes(
                        parser,
                        ASTInjectionPoint.BEFORE_DECLARATIONS,
                        "in vec3 iris_vBlockPos;",
                        "flat in uvec2 iris_TexId;",
                        "uniform sampler2D dhBlockAtlas;"
                );
            }
            if (!root.identifierIndex.has("dh_hasTexture")) {
                tree.parseAndInjectNodes(
                        parser,
                        ASTInjectionPoint.BEFORE_FUNCTIONS,
                        "bool dh_hasTexture() { return iris_TexId.x != 0u && textureSize(dhBlockAtlas, 0).x > 1; }",
                        """
                        vec2 _retroiris_dhRawUv() {
                            uint face = iris_TexId.y;
                            if (face < 2u) {
                                return iris_vBlockPos.xz;
                            } else if (face < 4u) {
                                return vec2(iris_vBlockPos.x, -iris_vBlockPos.y);
                            } else {
                                return vec2(iris_vBlockPos.z, -iris_vBlockPos.y);
                            }
                        }
                        """,
                        "vec2 dh_blockFaceUv() { return fract(_retroiris_dhRawUv()); }",
                        """
                        vec4 dh_sampleTexture() {
                            if (!dh_hasTexture()) {
                                return vec4(1.0);
                            }
                            ivec2 atlasSize = textureSize(dhBlockAtlas, 0);
                            int tilesPerRow = max(atlasSize.x >> 4, 1);
                            int tileIdx = max(int(iris_TexId.x) - 1, 0);
                            vec2 rawUv = _retroiris_dhRawUv();
                            vec2 tileOrigin = vec2(float(tileIdx % tilesPerRow), float(tileIdx / tilesPerRow)) * 16.0;
                            vec2 invAtlas = 1.0 / vec2(atlasSize);
                            vec2 uv = (tileOrigin + fract(rawUv) * 16.0) * invAtlas;
                            vec2 dx = dFdx(rawUv) * (16.0 * invAtlas);
                            vec2 dy = dFdy(rawUv) * (16.0 * invAtlas);
                            vec4 sampled = textureGrad(dhBlockAtlas, uv, dx, dy);
                            return vec4(sampled.rgb * 2.0, sampled.a);
                        }
                        """
                );
            }
        }
    }
}
