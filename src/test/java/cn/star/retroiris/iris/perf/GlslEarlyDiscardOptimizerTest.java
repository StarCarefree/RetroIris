package cn.star.retroiris.iris.perf;

import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.blending.AlphaTestFunction;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlslEarlyDiscardOptimizerTest {
    private static final AlphaTest GREATER_ALPHA = new AlphaTest(AlphaTestFunction.GREATER, 0.1f);
    private static final AlphaTest GEQUAL_ALPHA = new AlphaTest(AlphaTestFunction.GEQUAL, 0.5f);

    private static String bslTerrainVertex() {
        return """
                #version 330 compatibility
                in vec3 a_PosId;
                out vec2 texCoord;
                out vec4 color;
                void main() {
                    texCoord = vec2(0.0);
                    color = vec4(1.0);
                    gl_Position = vec4(a_PosId, 1.0);
                }
                """;
    }

    private static String bslTerrainFragment(boolean advancedPuddle, boolean withDhDiscard, boolean withShadowTex) {
        String shadowDecl = withShadowTex ? "uniform sampler2D shadowtex0;\n" : "";
        String dhDiscard = withDhDiscard ? "\tif (length(viewPos) > 128.0) { discard; }\n" : "";
        String puddle = advancedPuddle
                ? "\tApplyPuddleToMaterial(0.5, albedo, smoothness, f0, porosity);\n"
                : "\tvec3 lit = albedo.rgb * 0.8 + vec3(0.1) + vec3(0.05) + vec3(0.02) + vec3(0.01);\n"
                  + "\tfloat shade = dot(lit, vec3(0.3, 0.6, 0.1));\n"
                  + "\talbedo.rgb = vec3(shade) * lightmap.x + vec3(0.03) + vec3(0.02) + vec3(0.01);\n"
                  + "\talbedo.rgb = sqrt(max(albedo.rgb, vec3(0.0)));\n";
        return "#version 330 compatibility\n"
                + "uniform sampler2D gtexture;\n"
                + shadowDecl
                + "uniform float iris_currentAlphaTest;\n"
                + "in vec2 texCoord, lmCoord;\n"
                + "in float mat, recolor;\n"
                + "in vec4 color;\n"
                + "out vec4 iris_FragData0;\n"
                + "void main() {\n"
                + "\tvec4 albedo = texture2D(gtexture, texCoord) * vec4(color.rgb, 1.0);\n"
                + "\tvec2 lightmap = vec2(1.0);\n"
                + "\tvec3 viewPos = vec3(0.0, 0.0, -4.0);\n"
                + dhDiscard
                + puddle
                + "\tiris_FragData0 = albedo;\n"
                + "\tif (!(iris_FragData0.a > iris_currentAlphaTest)) {\n\t\tdiscard;\n\t}\n"
                + "}\n";
    }

    @Test
    void hoistsEarlyDiscardForBslCutoutAndIsIdempotent() {
        String vert = bslTerrainVertex();
        String frag = bslTerrainFragment(false, false, true);

        Map<PatchShaderType, String> input = new EnumMap<>(PatchShaderType.class);
        input.put(PatchShaderType.VERTEX, vert);
        input.put(PatchShaderType.FRAGMENT, frag);

        Map<PatchShaderType, String> out = GlslEarlyDiscardOptimizer.optimizeSodiumShaders(
                "gbuffers_terrain_cutout", input, GREATER_ALPHA, true, true
        );
        String outFrag = out.get(PatchShaderType.FRAGMENT);
        String outVert = out.get(PatchShaderType.VERTEX);

        assertTrue(outFrag.contains(GlslEarlyDiscardOptimizer.OPTIMIZED_MARKER));
        int earlyPos = outFrag.indexOf("if (!(albedo.a > iris_currentAlphaTest)) { discard; }");
        int litPos = outFrag.indexOf("vec3 lit =");
        assertTrue(earlyPos > 0 && earlyPos < litPos, "Early alpha discard must execute before lighting");
        assertTrue(outVert.contains("invariant gl_Position;"));

        Map<PatchShaderType, String> second = GlslEarlyDiscardOptimizer.optimizeSodiumShaders(
                "gbuffers_terrain_cutout", out, GREATER_ALPHA, true, true
        );
        assertSame(out, second, "Re-running optimizer must be idempotent");
    }

    @Test
    void skipsEarlyDiscardWhenAlphaMutatedOrSideEffectsPresent() {
        // 1. BSL ADVANCED_MATERIALS (albedo 传入函数可能改写 alpha)
        assertNull(GlslEarlyDiscardOptimizer.hoistEarlyAlphaDiscard(
                bslTerrainFragment(true, false, true), GREATER_ALPHA));

        // 2. 直接改写 albedo.a
        String mutatedAlpha = bslTerrainFragment(false, false, true)
                .replace("vec2 lightmap = vec2(1.0);", "vec2 lightmap = vec2(1.0);\n\talbedo.a = 1.0;");
        assertNull(GlslEarlyDiscardOptimizer.hoistEarlyAlphaDiscard(mutatedAlpha, GREATER_ALPHA));

        // 3. 含 imageStore 副作用
        String sideEffect = bslTerrainFragment(false, false, true)
                .replace("vec2 lightmap = vec2(1.0);", "imageStore(voxelimg, ivec3(0), uvec4(1));\n\tvec2 lightmap = vec2(1.0);");
        assertNull(GlslEarlyDiscardOptimizer.hoistEarlyAlphaDiscard(sideEffect, GREATER_ALPHA));

        // 4. Complementary / MakeUp 已有早退 discard
        String alreadyEarly = """
                #version 330 compatibility
                uniform sampler2D gtexture;
                uniform float iris_currentAlphaTest;
                in vec2 texCoord;
                out vec4 iris_FragData0;
                void main() {
                    vec4 color = texture2D(gtexture, texCoord);
                    if (color.a <= 0.5) discard;
                    float paddingWork = dot(color.rgb, vec3(0.3)) + dot(color.rgb, vec3(0.4)) + dot(color.rgb, vec3(0.5)) + dot(color.rgb, vec3(0.6)) + dot(color.rgb, vec3(0.7));
                    color.rgb *= paddingWork;
                    iris_FragData0 = color;
                    if (!(iris_FragData0.a > iris_currentAlphaTest)) { discard; }
                }
                """;
        assertNull(GlslEarlyDiscardOptimizer.hoistEarlyAlphaDiscard(alreadyEarly, GREATER_ALPHA));
    }

    @Test
    void handlesGequalAlphaTestFunction() {
        String frag = bslTerrainFragment(false, false, true)
                .replace("iris_FragData0.a > iris_currentAlphaTest", "iris_FragData0.a >= iris_currentAlphaTest");
        String hoisted = GlslEarlyDiscardOptimizer.hoistEarlyAlphaDiscard(frag, GEQUAL_ALPHA);
        assertNotNull(hoisted);
        assertTrue(hoisted.contains("if (!(albedo.a >= iris_currentAlphaTest)) { discard; }"));
    }

    @Test
    void hoistsShadowWaterDiscardInBslAndMakeUpButSkipsCausticsMcblComplementary() {
        String bslShadowVert = """
                #version 330 compatibility
                out float mat;
                void main() {
                    mat = 2.0;
                    gl_Position = vec4(0.0, 0.0, 0.0, 1.0);
                }
                """;
        String bslShadowFragDefault = """
                #version 330 compatibility
                in float mat;
                out vec4 iris_FragData0;
                void main() {
                    float premult = float(mat > 0.98 && mat < 1.02);
                    float water = float(mat > 1.98 && mat < 2.02);
                    float disable = float(mat > 2.98 && mat < 3.02);
                    if (water > 0.5) {
                        discard;
                    }
                    iris_FragData0 = vec4(1.0);
                }
                """;
        String outBsl = GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", bslShadowVert, bslShadowFragDefault);
        assertNotNull(outBsl);
        assertTrue(outBsl.contains("if (mat > 1.98 && mat < 2.02) { gl_Position = vec4(-1.0); return; }"));
        // 幂等校验
        assertNull(GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", outBsl, bslShadowFragDefault));

        // BSL 开启 WATER_CAUSTICS 时不再对水体执行纯 discard
        String bslShadowFragCaustics = """
                #version 330 compatibility
                in float mat;
                out vec4 iris_FragData0;
                void main() {
                    float water = float(mat > 1.98 && mat < 2.02);
                    if (water > 0.5) {
                        iris_FragData0 = vec4(0.5);
                    }
                    iris_FragData0 = vec4(1.0);
                }
                """;
        assertNull(GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", bslShadowVert, bslShadowFragCaustics));

        // BSL 开启 MCBL 体素化含 imageStore
        String bslShadowVertMcbl = """
                #version 330 compatibility
                out float mat;
                void main() {
                    mat = 2.0;
                    imageStore(voxelimg, ivec3(0), uvec4(1));
                    gl_Position = vec4(0.0, 0.0, 0.0, 1.0);
                }
                """;
        assertNull(GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", bslShadowVertMcbl, bslShadowFragDefault));

        // MakeUp shadow
        String makeupShadowVert = """
                #version 330 compatibility
                varying float is_water;
                void main() {
                    is_water = 1.0;
                    gl_Position = vec4(0.0, 0.0, 0.0, 1.0);
                }
                """;
        String makeupShadowFrag = """
                #version 330 compatibility
                varying float is_water;
                void main() {
                    if (is_water > 0.98) discard;
                    gl_FragData[0] = vec4(1.0);
                }
                """;
        String outMakeup = GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("world0/shadow", makeupShadowVert, makeupShadowFrag);
        assertNotNull(outMakeup);
        assertTrue(outMakeup.contains("if (is_water > 0.98) { gl_Position = vec4(-1.0); return; }"));

        // Complementary shadow 不应命中
        String compShadowFrag = """
                #version 330 compatibility
                in float mat;
                void main() {
                    if (mat == 32000.0) {
                        vec4 color1 = vec4(0.3, 0.6, 1.0, 0.5);
                        gl_FragData[1] = color1;
                    }
                }
                """;
        assertNull(GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", bslShadowVert, compShadowFrag));
    }

    @Test
    void buildsCutoutZPrepassOnlyForSafeForwardLitShaders() {
        String vert = bslTerrainVertex();

        // 1. 前向 BSL cutout（含 shadowtex0，无额外 discard / gl_FragDepth）成功生成
        String safeFrag = bslTerrainFragment(false, false, true);
        String prepass = GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(vert, safeFrag, GREATER_ALPHA);
        assertNotNull(prepass);
        assertTrue(prepass.contains("uniform sampler2D gtexture;"));
        assertTrue(prepass.contains("uniform float iris_currentAlphaTest;"));
        assertTrue(prepass.contains("if (!(albedo.a > iris_currentAlphaTest)) { discard; }"));
        assertFalse(prepass.contains("iris_FragData0"));
        assertFalse(prepass.contains("vec3 lit"));

        // 2. 延迟光影（无 shadowtex）安全返回 null
        String deferredFrag = bslTerrainFragment(false, false, false);
        assertNull(GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(vert, deferredFrag, GREATER_ALPHA));

        // 3. 含 gl_FragDepth 安全返回 null
        String depthFrag = safeFrag.replace("vec2 lightmap = vec2(1.0);", "gl_FragDepth = 0.5;\n\tvec2 lightmap = vec2(1.0);");
        assertNull(GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(vert, depthFrag, GREATER_ALPHA));

        // 4. 含第二处非 alpha discard（DH dither）安全返回 null
        String dhFrag = bslTerrainFragment(false, true, true);
        assertNull(GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(vert, dhFrag, GREATER_ALPHA));

        // 5. MakeUp 风格逗号声明与默认 alpha test
        String makeupFrag = """
                #version 330 compatibility
                uniform sampler2D tex;
                uniform sampler2DShadow shadowtex1;
                uniform float iris_currentAlphaTest;
                in vec2 texcoord, lmcoord;
                in vec4 tintColor;
                out vec4 iris_FragData0;
                void main() {
                    vec4 blockColor = texture2D(tex, texcoord) * tintColor;
                    vec3 shadowCol = vec3(texture(shadowtex1, vec3(0.5)).r);
                    iris_FragData0 = vec4(blockColor.rgb * shadowCol, blockColor.a);
                    if (!(iris_FragData0.a > iris_currentAlphaTest)) {
                        discard;
                    }
                }
                """;
        String makeupPrepass = GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(vert, makeupFrag, GREATER_ALPHA);
        assertNotNull(makeupPrepass);
        assertTrue(makeupPrepass.contains("vec4 blockColor = texture2D(tex, texcoord) * tintColor;"));
        assertTrue(makeupPrepass.contains("if (!(blockColor.a > iris_currentAlphaTest)) { discard; }"));
    }

    @Test
    void handlesGlslTransformerFloatSuffixesAndCombinedShadowConditions() {
        String bslPatchedVert = """
                #version 410 core
                out float mat;
                void main() {
                    mat = 2.0f;
                    gl_Position = vec4(0.0f, 0.0f, 0.0f, 1.0f);
                }
                """;
        String bslPatchedFrag = """
                #version 410 core
                in float mat;
                out vec4 iris_FragData0;
                void main() {
                    float premult = float(mat > 0.98f && mat < 1.02f);
                    float water = float(mat > 1.98f && mat < 2.02f);
                    float disable = float(mat > 2.98f && mat < 3.02f);
                    if (disable > 0.5f) discard;
                    if (water > 0.5f) {
                    discard;
                    }
                    iris_FragData0 = vec4(1.0f);
                }
                """;
        String outBsl = GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", bslPatchedVert, bslPatchedFrag);
        assertNotNull(outBsl);
        assertTrue(outBsl.contains("(mat > 2.98f && mat < 3.02f) || (mat > 1.98f && mat < 2.02f)"),
                "Both disable and water conditions with f-suffix must be combined");

        String makeupPatchedVert = """
                #version 410 core
                out float is_water;
                void main() {
                    is_water = 1.0f;
                    gl_Position = vec4(0.0f);
                }
                """;
        String makeupPatchedFrag = """
                #version 410 core
                in float is_water;
                out vec4 iris_FragData0;
                void main() {
                    if (is_water > 0.98f) discard;
                    iris_FragData0 = vec4(1.0f);
                }
                """;
        String outMakeupShadow = GlslEarlyDiscardOptimizer.hoistShadowWaterVertexDiscard("shadow", makeupPatchedVert, makeupPatchedFrag);
        assertNotNull(outMakeupShadow);
        assertTrue(outMakeupShadow.contains("if (is_water > 0.98f) { gl_Position = vec4(-1.0); return; }"));

        String makeupExplicitCutoutFrag = """
                #version 410 core
                uniform sampler2D gtexture;
                uniform sampler2DShadow shadowtex0;
                in vec2 texCoord;
                out vec4 iris_FragData0;
                void main() {
                    vec4 albedo = texture(gtexture, texCoord);
                    if (albedo.a < 0.1f) discard;
                    iris_FragData0 = albedo;
                }
                """;
        String outPrepass = GlslEarlyDiscardOptimizer.buildCutoutZPrepassFragment(bslTerrainVertex(), makeupExplicitCutoutFrag, GREATER_ALPHA);
        assertNotNull(outPrepass);
        assertTrue(outPrepass.contains("if (albedo.a < 0.1f) { discard; }"));
    }

    @Test
    void buildsSolidZPrepassAndRespectsSafetyGuards() {
        String vert = bslTerrainVertex();
        String safeSolidFrag = """
                #version 330 compatibility
                #extension GL_ARB_shader_texture_lod : enable
                uniform sampler2D gtexture;
                uniform sampler2DShadow shadowtex0;
                in vec2 texCoord;
                out vec4 iris_FragData0;
                void main() {
                    vec4 albedo = texture2D(gtexture, texCoord);
                    float s = texture(shadowtex0, vec3(0.5)).r;
                    iris_FragData0 = vec4(albedo.rgb * s, 1.0);
                }
                """;
        String solidPrepass = GlslEarlyDiscardOptimizer.buildSolidZPrepassFragment(vert, safeSolidFrag);
        assertNotNull(solidPrepass);
        assertTrue(solidPrepass.contains("#version 330 compatibility"));
        assertTrue(solidPrepass.contains("#extension GL_ARB_shader_texture_lod : enable"));
        assertTrue(solidPrepass.contains("void main() {}"));
        assertFalse(solidPrepass.contains("shadowtex0"));

        Map<PatchShaderType, String> solidInput = new EnumMap<>(PatchShaderType.class);
        solidInput.put(PatchShaderType.VERTEX, vert);
        solidInput.put(PatchShaderType.FRAGMENT, safeSolidFrag);
        Map<PatchShaderType, String> solidOpt = GlslEarlyDiscardOptimizer.optimizeSodiumShaders(
                "gbuffers_terrain", solidInput, net.irisshaders.iris.gl.blending.AlphaTest.ALWAYS,
                false, false, true, false
        );
        assertTrue(solidOpt.get(PatchShaderType.VERTEX).contains("invariant gl_Position;"));

        // gbuffers_water 不得走 solid prepass
        Map<PatchShaderType, String> waterOpt = GlslEarlyDiscardOptimizer.optimizeSodiumShaders(
                "gbuffers_water", solidInput, net.irisshaders.iris.gl.blending.AlphaTest.ALWAYS,
                false, false, true, false
        );
        assertSame(solidInput, waterOpt);

        // 含 discard / gl_FragDepth / imageStore / 无 shadowtex 必须返回 null
        assertNull(GlslEarlyDiscardOptimizer.buildSolidZPrepassFragment(vert,
                safeSolidFrag.replace("float s =", "if (albedo.a < 0.1) discard;\nfloat s =")));
        assertNull(GlslEarlyDiscardOptimizer.buildSolidZPrepassFragment(vert,
                safeSolidFrag.replace("float s =", "gl_FragDepth = 0.5;\nfloat s =")));
        assertNull(GlslEarlyDiscardOptimizer.buildSolidZPrepassFragment(vert,
                safeSolidFrag.replace("float s =", "imageStore(voxelimg, ivec3(0), uvec4(1));\nfloat s =")));
        assertNull(GlslEarlyDiscardOptimizer.buildSolidZPrepassFragment(vert,
                safeSolidFrag.replace("uniform sampler2DShadow shadowtex0;\n", "").replace("texture(shadowtex0, vec3(0.5)).r", "1.0")));
    }

    @Test
    void guardsZeroContributionSkyReflectionInWaterAndTranslucentShaders() {
        String bslWaterOverworld = """
                #version 330 compatibility
                uniform int isEyeInWater;
                uniform vec3 cameraPosition;
                in vec2 lmCoord;
                out vec4 iris_FragData0;
                vec3 GetSkyColor(vec3 pos, bool ref) { return pos; }
                vec4 DrawCloudVolumetric(vec3 vp, vec3 cp, float z, float d, vec3 lc, vec3 ac, inout float len, bool fade) {
                    len = 1.0f;
                    return vec4(vp, 0.5f);
                }
                vec3 GetReflectedCameraPos(vec3 wp, vec3 n) { return wp + n; }
                void main() {
                    vec2 lightmap = clamp(lmCoord, vec2(0.0f), vec2(1.0f));
                    vec4 albedo = vec4(1.0f);
                    vec4 reflection = vec4(0.0f);
                    vec3 skyReflection = vec3(0.0f);
                    vec3 viewPos = vec3(0.0f, 0.0f, -4.0f);
                    vec3 newNormal = vec3(0.0f, 1.0f, 0.0f);
                    vec3 worldPos = vec3(0.0f);
                    vec3 lightCol = vec3(1.0f);
                    vec3 ambientCol = vec3(0.2f);
                    float dither = 0.5f;
                    if (reflection.a < 1.0f) {
                        vec3 skyRefPos = reflect(normalize(viewPos), newNormal);
                        skyReflection = GetSkyColor(skyRefPos, true);
                        vec3 cameraPos = GetReflectedCameraPos(worldPos, newNormal);
                        float cloudViewLength = 0.0f;
                        vec4 cloud = DrawCloudVolumetric(skyRefPos * 8192.0f, cameraPos, 1.0f, dither, lightCol, ambientCol, cloudViewLength, true);
                        skyReflection = mix(skyReflection, cloud.rgb, cloud.a);
                        float waterSkyOcclusion = lightmap.y;
                        waterSkyOcclusion = clamp(1.0f - (1.0f - waterSkyOcclusion) * 2.0f, 0.0f, 1.0f);
                        waterSkyOcclusion *= waterSkyOcclusion;
                        skyReflection *= waterSkyOcclusion;
                        skyReflection *= clamp(1.0f - isEyeInWater, 0.0f, 1.0f);
                    }
                    iris_FragData0 = vec4(skyReflection, albedo.a);
                }
                """;
        String guarded = GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("gbuffers_water", bslWaterOverworld);
        assertNotNull(guarded);
        assertTrue(guarded.contains(GlslEarlyDiscardOptimizer.WATER_REFLECTION_GUARD_MARKER));
        assertTrue(guarded.contains("if (reflection.a < 1.0 && lightmap.y > 0.0 && isEyeInWater < 1.0) {"));
        assertNull(GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("gbuffers_water", guarded),
                "Guard pass must be idempotent");

        // Nether 场景仅乘以 isEyeInWater，不依赖 lightmap.y，绝不可错误注入 lightmap.y > 0.0
        String bslWaterNether = bslWaterOverworld
                .replace("float waterSkyOcclusion = lightmap.y;", "")
                .replace("waterSkyOcclusion = clamp(1.0f - (1.0f - waterSkyOcclusion) * 2.0f, 0.0f, 1.0f);", "")
                .replace("waterSkyOcclusion *= waterSkyOcclusion;", "")
                .replace("skyReflection *= waterSkyOcclusion;", "");
        String guardedNether = GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("gbuffers_water", bslWaterNether);
        assertNotNull(guardedNether);
        assertTrue(guardedNether.contains("if (reflection.a < 1.0 && isEyeInWater < 1.0) {"));
        assertFalse(guardedNether.contains("lightmap.y > 0.0"));

        // 块内写入外部变量时必须拒绝
        String externalWrite = bslWaterOverworld.replace("vec4 cloud = DrawCloudVolumetric", "albedo.r = 0.5f;\n        vec4 cloud = DrawCloudVolumetric");
        assertNull(GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("gbuffers_water", externalWrite));

        // 传入未知函数（可能含 out 参数）或已知 out 参数为外部变量时必须拒绝
        String outParamLeak = bslWaterOverworld.replace(
                "inout float len", "inout float len"
        ).replace(
                "cloudViewLength, true);", "albedo.r, true);"
        );
        assertNull(GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("gbuffers_water", outParamLeak));

        // 非水/半透明 shader 不改写
        assertNull(GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("gbuffers_terrain", bslWaterOverworld));
        assertNull(GlslEarlyDiscardOptimizer.guardZeroContributionSkyReflection("shadow", bslWaterOverworld));
    }
}
