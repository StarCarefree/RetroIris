package cn.star.retroiris.iris.perf;

import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.blending.AlphaTestFunction;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GlslEarlyDiscardOptimizer {
    public static final String OPTIMIZED_MARKER = "// retroiris:early-discard";
    public static final String SHADOW_WATER_MARKER = "// retroiris:shadow-water-discard";
    public static final String WATER_REFLECTION_GUARD_MARKER = "// retroiris:water-reflection-guard";

    private static final int MIN_EARLY_DISCARD_SPAN_CHARS = 200;

    private static final Pattern SIDE_EFFECT_PATTERN = Pattern.compile(
            "\\b(?:imageStore|imageAtomic\\w*|atomic\\w+)\\s*\\(|^\\s*layout\\b[^;\\n]*\\bbuffer\\b",
            Pattern.MULTILINE
    );
    private static final Pattern MAIN_DECL_PATTERN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void)?\\s*\\)\\s*\\{");
    private static final Pattern TAIL_IRIS_ALPHA_PATTERN = Pattern.compile(
            "if\\s*\\(\\s*!\\s*\\(\\s*iris_FragData0\\.a\\s*(>=|>)\\s*iris_currentAlphaTest\\s*\\)\\s*\\)\\s*(?:\\{\\s*discard\\s*;\\s*\\}|discard\\s*;)"
    );
    private static final Pattern OUTPUT_ASSIGN_PATTERN = Pattern.compile(
            "\\biris_FragData0\\s*=\\s*([A-Za-z_]\\w*)\\s*;"
    );
    private static final Pattern ANY_FRAGDATA0_WRITE_PATTERN = Pattern.compile(
            "\\biris_FragData0(?:\\.[rgbaaxyzw]+|\\s*\\[[^\\]]+\\])?\\s*(?:[+\\-*/%&|^]?=(?!=)|\\+\\+|--)"
    );
    private static final String FLOAT_LITERAL = "[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)[fF]?";
    private static final Pattern EXPLICIT_ALPHA_DISCARD_PATTERN = Pattern.compile(
            "if\\s*\\(\\s*([A-Za-z_]\\w*)\\.(?:a|w)\\s*(<=|<)\\s*(" + FLOAT_LITERAL + ")\\s*\\)\\s*(?:\\{\\s*discard\\s*;\\s*\\}|discard\\s*;)"
    );
    private static final Pattern DISCARD_STMT_PATTERN = Pattern.compile("\\bdiscard\\s*;");
    private static final Pattern SHADOW_DIRECT_WATER_PATTERN = Pattern.compile(
            "if\\s*\\(\\s*(([A-Za-z_]\\w*)\\s*>\\s*" + FLOAT_LITERAL + ")\\s*\\)\\s*(?:\\{\\s*discard\\s*;\\s*\\}|discard\\s*;)"
    );
    private static final Pattern SHADOW_FLAG_IF_PATTERN = Pattern.compile(
            "if\\s*\\(\\s*([A-Za-z_]\\w*)\\s*>\\s*0?\\.5[fF]?\\s*\\)\\s*(?:\\{\\s*discard\\s*;\\s*\\}|discard\\s*;)"
    );
    private static final Pattern HEADER_LINE_PATTERN = Pattern.compile(
            "^(?:(?:#version|#extension|precision)\\b.*|(?:layout\\s*\\([^)]*\\)\\s*)?(?:(?:flat|smooth|noperspective|centroid|sample|invariant|highp|mediump|lowp)\\s+)*(?:in|varying|uniform)\\s+[^;{]+;)$"
    );
    private static final Pattern DECL_PREFIX_PATTERN = Pattern.compile(
            "^(?:layout\\s*\\([^)]*\\)\\s*)?(?:(?:flat|smooth|noperspective|centroid|sample|invariant|highp|mediump|lowp|in|varying|uniform)\\s+)+[A-Za-z_]\\w*\\s+"
    );
    private static final Pattern LEADING_IDENT_PATTERN = Pattern.compile("^([A-Za-z_]\\w*)");
    private static final Pattern INVARIANT_GL_POSITION_PATTERN = Pattern.compile(
            "\\binvariant\\s+gl_Position\\s*;"
    );
    private static final Pattern DIRECTIVE_PREFIX_LINE_PATTERN = Pattern.compile(
            "^\\s*#(?:version|extension)\\b.*$"
    );
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b([A-Za-z_]\\w*)\\b");
    private static final Pattern SKY_REFLECTION_IF_PATTERN = Pattern.compile(
            "if\\s*\\(\\s*([A-Za-z_]\\w*)\\.a\\s*<\\s*1(?:\\.0+)?[fF]?\\s*\\)\\s*\\{"
    );
    private static final Pattern HEAVY_REFLECTION_CALL_PATTERN = Pattern.compile(
            "\\b(?:DrawCloudVolumetric|DrawCloudSkybox|DrawAurora)\\s*\\("
    );
    private static final Pattern FORBIDDEN_BLOCK_KEYWORDS_PATTERN = Pattern.compile(
            "\\b(?:discard|return|gl_FragDepth|gl_FragData|iris_FragData\\w*|imageStore|imageAtomic\\w*|atomic\\w*)\\b"
    );
    private static final Pattern UNEXPANDED_COND_DIRECTIVE_PATTERN = Pattern.compile(
            "^\\s*#\\s*(?:if|ifdef|ifndef|elif|else|endif)\\b",
            Pattern.MULTILINE
    );
    private static final Pattern EYE_IN_WATER_CLAMP_PATTERN = Pattern.compile(
            "([A-Za-z_]\\w*)\\s*\\*=\\s*clamp\\s*\\(\\s*1(?:\\.0+)?[fF]?\\s*-\\s*isEyeInWater\\s*,\\s*0(?:\\.0+)?[fF]?\\s*,\\s*1(?:\\.0+)?[fF]?\\s*\\)\\s*;"
    );
    private static final Pattern LIGHTMAP_OCC_INIT_PATTERN = Pattern.compile(
            "\\bfloat\\s+([A-Za-z_]\\w*)\\s*=\\s*lightmap\\.y\\s*;"
    );
    private static final Pattern LOCAL_DECL_STMT_PATTERN = Pattern.compile(
            "^\\s*(?:const\\s+)?(?:highp|mediump|lowp\\s+)?(?:float|int|uint|bool|vec2|vec3|vec4|ivec2|ivec3|ivec4|uvec2|uvec3|uvec4|mat2|mat3|mat4)\\s+(.+)$"
    );
    private static final Pattern ASSIGNMENT_LVALUE_PATTERN = Pattern.compile(
            "^\\s*([A-Za-z_]\\w*)(?:\\.[rgbaaxyzwstpq]+|\\s*\\[[^\\]]+\\])*\\s*(?:[+\\-*/%&|^]?=(?!=)|\\+\\+|--)"
    );
    private static final Pattern INC_DEC_PREFIX_PATTERN = Pattern.compile(
            "^\\s*(?:\\+\\+|--)\\s*([A-Za-z_]\\w*)"
    );
    private static final Pattern FUNC_DEF_PATTERN = Pattern.compile(
            "(?:^|\\n)\\s*(?:void|float|int|uint|bool|vec2|vec3|vec4|ivec2|ivec3|ivec4|uvec2|uvec3|uvec4|mat2|mat3|mat4)\\s+([A-Za-z_]\\w*)\\s*\\(([^)]*)\\)\\s*(?:\\{|;)"
    );
    private static final Pattern FUNC_CALL_PATTERN = Pattern.compile(
            "\\b([A-Za-z_]\\w*)\\s*\\("
    );
    private static final Set<String> SAFE_BUILTINS = Set.of(
            "texture2D", "texture", "textureLod", "texture2DLod",
            "vec2", "vec3", "vec4", "float", "int",
            "clamp", "min", "max", "mix", "dot", "length"
    );
    private static final Set<String> PURE_GLSL_CALLS = Set.of(
            "vec2", "vec3", "vec4", "ivec2", "ivec3", "ivec4", "uvec2", "uvec3", "uvec4",
            "mat2", "mat3", "mat4", "float", "int", "uint", "bool",
            "clamp", "min", "max", "mix", "dot", "cross", "length", "distance", "normalize",
            "reflect", "refract", "pow", "exp", "exp2", "log", "log2", "sqrt", "inversesqrt",
            "abs", "sign", "floor", "ceil", "fract", "mod", "step", "smoothstep",
            "sin", "cos", "tan", "asin", "acos", "atan", "radians", "degrees",
            "texture", "texture2D", "textureLod", "texture2DLod", "textureGrad", "texture2DGradARB"
    );

    private GlslEarlyDiscardOptimizer() {
    }

    public static Map<PatchShaderType, String> optimizeSodiumShaders(
            String name,
            Map<PatchShaderType, String> transformed,
            AlphaTest alpha,
            boolean enableEarlyDiscard,
            boolean enableCutoutPrepassInvariant
    ) {
        return optimizeSodiumShaders(
                name,
                transformed,
                alpha,
                enableEarlyDiscard,
                enableCutoutPrepassInvariant,
                false,
                false
        );
    }

    public static Map<PatchShaderType, String> optimizeSodiumShaders(
            String name,
            Map<PatchShaderType, String> transformed,
            AlphaTest alpha,
            boolean enableEarlyDiscard,
            boolean enableCutoutPrepassInvariant,
            boolean enableSolidPrepassInvariant,
            boolean enableTranslucentReflectionEarlyOut
    ) {
        if (transformed == null || transformed.isEmpty()) {
            return transformed;
        }

        String vert = transformed.get(PatchShaderType.VERTEX);
        String frag = transformed.get(PatchShaderType.FRAGMENT);
        boolean changed = false;
        String newVert = vert;
        String newFrag = frag;

        if (enableEarlyDiscard) {
            if (newFrag != null && !newFrag.contains(OPTIMIZED_MARKER)) {
                String hoisted = hoistEarlyAlphaDiscard(newFrag, alpha);
                if (hoisted != null) {
                    newFrag = hoisted;
                    changed = true;
                }
            }
            if (name != null && (name.equals("shadow") || name.endsWith("/shadow"))
                    && newVert != null && newFrag != null) {
                String hoistedVert = hoistShadowWaterVertexDiscard(name, newVert, newFrag);
                if (hoistedVert != null) {
                    newVert = hoistedVert;
                    changed = true;
                }
            }
        }

        if (enableTranslucentReflectionEarlyOut && newFrag != null && !newFrag.contains(WATER_REFLECTION_GUARD_MARKER)) {
            String guardedFrag = guardZeroContributionSkyReflection(name, newFrag);
            if (guardedFrag != null) {
                newFrag = guardedFrag;
                changed = true;
            }
        }

        boolean isShadow = name != null && name.contains("shadow");
        boolean isWaterOrTranslucent = name != null && (name.contains("water") || name.contains("translucent"));
        boolean needsCutoutInvariant = enableCutoutPrepassInvariant
                && alpha != null
                && alpha != AlphaTest.ALWAYS
                && !isShadow
                && newVert != null
                && newFrag != null
                && buildCutoutZPrepassFragment(newVert, newFrag, alpha) != null;
        boolean needsSolidInvariant = enableSolidPrepassInvariant
                && (alpha == null || alpha == AlphaTest.ALWAYS)
                && !isShadow
                && !isWaterOrTranslucent
                && newVert != null
                && newFrag != null
                && buildSolidZPrepassFragment(newVert, newFrag) != null;

        // 仅当 Cutout 或 Solid 可安全走 Z-Prepass 时，在 Vertex 注入 invariant gl_Position 保证双 Pass 深度比特一致
        if (needsCutoutInvariant || needsSolidInvariant) {
            String invVert = ensureInvariantGlPosition(newVert);
            if (!invVert.equals(newVert)) {
                newVert = invVert;
                changed = true;
            }
        }

        if (!changed) {
            return transformed;
        }
        EnumMap<PatchShaderType, String> copy = new EnumMap<>(transformed);
        if (newVert != null) {
            copy.put(PatchShaderType.VERTEX, newVert);
        }
        if (newFrag != null) {
            copy.put(PatchShaderType.FRAGMENT, newFrag);
        }
        return copy;
    }

    public static String hoistEarlyAlphaDiscard(String frag, AlphaTest alpha) {
        if (frag == null || alpha == null || alpha == AlphaTest.ALWAYS || frag.contains(OPTIMIZED_MARKER)) {
            return null;
        }
        AlphaTestFunction fn = alpha.function();
        if (fn != AlphaTestFunction.GREATER && fn != AlphaTestFunction.GEQUAL) {
            return null;
        }
        if (SIDE_EFFECT_PATTERN.matcher(frag).find()) {
            return null;
        }

        int[] mainSpan = findMainBodySpan(frag);
        if (mainSpan == null) {
            return null;
        }
        int bodyStart = mainSpan[0];
        int bodyEnd = mainSpan[1];
        String body = frag.substring(bodyStart, bodyEnd);

        Matcher tailMatcher = TAIL_IRIS_ALPHA_PATTERN.matcher(body);
        int tailStart = -1;
        String op = null;
        while (tailMatcher.find()) {
            tailStart = tailMatcher.start();
            op = tailMatcher.group(1);
        }
        if (tailStart < 0 || op == null) {
            return null;
        }
        if (fn == AlphaTestFunction.GREATER && !">".equals(op)) {
            return null;
        }
        if (fn == AlphaTestFunction.GEQUAL && !">=".equals(op)) {
            return null;
        }

        Matcher outMatcher = OUTPUT_ASSIGN_PATTERN.matcher(body);
        String outVar = null;
        int outPos = -1;
        int outCount = 0;
        while (outMatcher.find()) {
            outVar = outMatcher.group(1);
            outPos = outMatcher.start();
            outCount++;
        }
        if (outCount != 1 || outVar == null || outPos > tailStart) {
            return null;
        }
        if (countMatches(ANY_FRAGDATA0_WRITE_PATTERN, body) != 1) {
            return null;
        }

        TopLevelVec4Init init = findTopLevelVec4TextureInit(body, outVar);
        if (init == null || init.stmtEnd > outPos) {
            return null;
        }
        String middle = body.substring(init.stmtEnd, outPos);
        if (middle.length() < MIN_EARLY_DISCARD_SPAN_CHARS) {
            return null;
        }
        if (hasEarlyAlphaDiscardForVar(middle, outVar)) {
            return null;
        }
        if (isAlphaPotentiallyModified(middle, outVar)) {
            return null;
        }

        String insert = "\n\tif (!(" + outVar + ".a " + op + " iris_currentAlphaTest)) { discard; }";
        int globalInsertPos = bodyStart + init.stmtEnd;
        String updated = frag.substring(0, globalInsertPos) + insert + frag.substring(globalInsertPos);
        return prependMarker(updated, OPTIMIZED_MARKER);
    }

    public static String hoistShadowWaterVertexDiscard(String name, String vert, String frag) {
        if (name == null || (!name.equals("shadow") && !name.endsWith("/shadow"))) {
            return null;
        }
        if (vert == null || frag == null || vert.contains(SHADOW_WATER_MARKER)) {
            return null;
        }
        if (SIDE_EFFECT_PATTERN.matcher(vert).find()) {
            return null;
        }

        int[] fragMain = findMainBodySpan(frag);
        int[] vertMain = findMainBodySpan(vert);
        if (fragMain == null || vertMain == null) {
            return null;
        }
        String fragHeader = frag.substring(0, fragMain[0]);
        String vertHeader = vert.substring(0, vertMain[0]);
        String fragBody = frag.substring(fragMain[0], fragMain[1]);

        Set<String> condExprs = new LinkedHashSet<>();

        Matcher directMatcher = SHADOW_DIRECT_WATER_PATTERN.matcher(fragBody);
        while (directMatcher.find()) {
            int pos = directMatcher.start();
            if (braceDepthAt(fragBody, pos) != 0) {
                continue;
            }
            String candidateVar = directMatcher.group(2);
            if (hasFloatVaryingDecl(fragHeader, candidateVar, true)
                    && hasFloatVaryingDecl(vertHeader, candidateVar, false)
                    && !isScalarPotentiallyModified(fragBody.substring(0, pos), candidateVar)) {
                condExprs.add(directMatcher.group(1));
            }
        }

        Matcher flagIfMatcher = SHADOW_FLAG_IF_PATTERN.matcher(fragBody);
        while (flagIfMatcher.find()) {
            int ifPos = flagIfMatcher.start();
            if (braceDepthAt(fragBody, ifPos) != 0) {
                continue;
            }
            String flagVar = flagIfMatcher.group(1);
            Pattern flagInitPattern = Pattern.compile(
                    "\\bfloat\\s+" + Pattern.quote(flagVar) + "\\s*=\\s*float\\s*\\(\\s*(([A-Za-z_]\\w*)\\s*>\\s*" + FLOAT_LITERAL + "\\s*&&\\s*([A-Za-z_]\\w*)\\s*<\\s*" + FLOAT_LITERAL + ")\\s*\\)\\s*;"
            );
            Matcher initMatcher = flagInitPattern.matcher(fragBody.substring(0, ifPos));
            String matchedCond = null;
            String matchedVarying = null;
            int initEnd = -1;
            while (initMatcher.find()) {
                if (braceDepthAt(fragBody, initMatcher.start()) != 0) {
                    continue;
                }
                String v1 = initMatcher.group(2);
                String v2 = initMatcher.group(3);
                if (v1.equals(v2)) {
                    matchedCond = initMatcher.group(1);
                    matchedVarying = v1;
                    initEnd = initMatcher.end();
                }
            }
            if (matchedCond != null
                    && hasFloatVaryingDecl(fragHeader, matchedVarying, true)
                    && hasFloatVaryingDecl(vertHeader, matchedVarying, false)
                    && !isScalarPotentiallyModified(fragBody.substring(0, initEnd), matchedVarying)
                    && !isScalarPotentiallyModified(fragBody.substring(initEnd, ifPos), flagVar)) {
                condExprs.add(matchedCond);
            }
        }

        if (condExprs.isEmpty()) {
            return null;
        }

        String combinedCond = condExprs.size() == 1
                ? condExprs.iterator().next()
                : "(" + String.join(") || (", condExprs) + ")";
        int vertCloseBrace = vertMain[1];
        String injection = "\n\t" + SHADOW_WATER_MARKER + "\n\tif (" + combinedCond + ") { gl_Position = vec4(-1.0); return; }\n";
        return vert.substring(0, vertCloseBrace) + injection + vert.substring(vertCloseBrace);
    }

    public static String ensureInvariantGlPosition(String vert) {
        if (vert == null || INVARIANT_GL_POSITION_PATTERN.matcher(vert).find()) {
            return vert;
        }
        String[] lines = vert.split("\n", -1);
        int insertAfterLine = -1;
        for (int i = 0; i < lines.length; i++) {
            String trimmed = lines[i].trim();
            if (DIRECTIVE_PREFIX_LINE_PATTERN.matcher(trimmed).matches()) {
                insertAfterLine = i;
            } else if (!trimmed.isEmpty() && !trimmed.startsWith("//")) {
                break;
            }
        }
        StringBuilder sb = new StringBuilder(vert.length() + 32);
        if (insertAfterLine < 0) {
            sb.append("invariant gl_Position;\n").append(vert);
            return sb.toString();
        }
        for (int i = 0; i < lines.length; i++) {
            sb.append(lines[i]).append('\n');
            if (i == insertAfterLine) {
                sb.append("invariant gl_Position;\n");
            }
        }
        if (!vert.endsWith("\n") && sb.length() > 0) {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    public static boolean isForwardLitCutoutSafeForZPrepass(String frag) {
        if (frag == null) {
            return false;
        }
        if (!frag.contains("shadowtex")) {
            return false;
        }
        if (frag.contains("gl_FragDepth")) {
            return false;
        }
        return !SIDE_EFFECT_PATTERN.matcher(frag).find();
    }

    public static boolean isForwardLitSolidSafeForZPrepass(String vert, String frag) {
        if (vert == null || frag == null) {
            return false;
        }
        if (!frag.contains("shadowtex")) {
            return false;
        }
        if (frag.contains("gl_FragDepth")) {
            return false;
        }
        if (DISCARD_STMT_PATTERN.matcher(frag).find()) {
            return false;
        }
        return !SIDE_EFFECT_PATTERN.matcher(vert).find()
                && !SIDE_EFFECT_PATTERN.matcher(frag).find();
    }

    public static String buildSolidZPrepassFragment(String vert, String frag) {
        if (!isForwardLitSolidSafeForZPrepass(vert, frag)) {
            return null;
        }
        int[] mainSpan = findMainBodySpan(frag);
        String header = mainSpan != null ? frag.substring(0, mainSpan[0]) : frag;
        StringBuilder directives = new StringBuilder();
        boolean hasVersion = false;
        for (String rawLine : header.split("\n", -1)) {
            String trimmed = rawLine.trim();
            if (trimmed.startsWith("#version")) {
                hasVersion = true;
                directives.append(trimmed).append('\n');
            } else if (trimmed.startsWith("#extension") || trimmed.startsWith("precision")) {
                directives.append(trimmed).append('\n');
            }
        }
        if (!hasVersion) {
            directives.insert(0, "#version 330 compatibility\n");
        }
        directives.append("\nvoid main() {}\n");
        return directives.toString();
    }

    public static String guardZeroContributionSkyReflection(String name, String frag) {
        if (frag == null || frag.contains(WATER_REFLECTION_GUARD_MARKER)) {
            return null;
        }
        if (name != null && (name.contains("shadow") || (!name.contains("water") && !name.contains("translucent")))) {
            return null;
        }
        if (SIDE_EFFECT_PATTERN.matcher(frag).find()) {
            return null;
        }
        int[] mainSpan = findMainBodySpan(frag);
        if (mainSpan == null) {
            return null;
        }
        String header = frag.substring(0, mainSpan[0]);
        String body = frag.substring(mainSpan[0], mainSpan[1]);
        if (UNEXPANDED_COND_DIRECTIVE_PATTERN.matcher(body).find()) {
            return null;
        }

        Map<String, boolean[]> funcOutParams = parseFunctionOutParams(header);
        Matcher ifMatcher = SKY_REFLECTION_IF_PATTERN.matcher(body);
        StringBuilder outBody = null;
        int lastCopied = 0;

        while (ifMatcher.find()) {
            int ifStart = ifMatcher.start();
            int openBrace = ifMatcher.end() - 1;
            int closeBrace = findMatchingBrace(body, openBrace);
            if (closeBrace < 0) {
                continue;
            }
            String blockBody = body.substring(openBrace + 1, closeBrace);
            String guard = analyzeSkyReflectionBlockGuard(
                    header,
                    body.substring(0, ifStart),
                    blockBody,
                    funcOutParams
            );
            if (guard == null) {
                continue;
            }
            if (outBody == null) {
                outBody = new StringBuilder(body.length() + 64);
            }
            String refVar = ifMatcher.group(1);
            outBody.append(body, lastCopied, ifStart);
            outBody.append("if (").append(refVar).append(".a < 1.0 && ").append(guard).append(") {");
            lastCopied = openBrace + 1;
        }

        if (outBody == null) {
            return null;
        }
        outBody.append(body, lastCopied, body.length());
        String updated = frag.substring(0, mainSpan[0]) + outBody + frag.substring(mainSpan[1]);
        return prependMarker(updated, WATER_REFLECTION_GUARD_MARKER);
    }

    private static String analyzeSkyReflectionBlockGuard(
            String header,
            String precedingBody,
            String blockBody,
            Map<String, boolean[]> funcOutParams
    ) {
        if (!HEAVY_REFLECTION_CALL_PATTERN.matcher(blockBody).find()) {
            return null;
        }
        if (FORBIDDEN_BLOCK_KEYWORDS_PATTERN.matcher(blockBody).find()) {
            return null;
        }

        String skyVar = null;
        int eyeClampEnd = -1;
        Matcher eyeMatcher = EYE_IN_WATER_CLAMP_PATTERN.matcher(blockBody);
        if (eyeMatcher.find()) {
            skyVar = eyeMatcher.group(1);
            eyeClampEnd = eyeMatcher.end();
            if (eyeMatcher.find()) {
                return null;
            }
        }

        String occSkyVar = null;
        int occMulEnd = -1;
        Matcher occInitMatcher = LIGHTMAP_OCC_INIT_PATTERN.matcher(blockBody);
        if (occInitMatcher.find()) {
            String occVar = occInitMatcher.group(1);
            int occInitEnd = occInitMatcher.end();
            String afterOccInit = blockBody.substring(occInitEnd);
            Pattern occSkyMulPattern = Pattern.compile(
                    "\\b([A-Za-z_]\\w*)\\s*\\*=\\s*" + Pattern.quote(occVar) + "\\s*;"
            );
            Matcher occMulMatcher = occSkyMulPattern.matcher(afterOccInit);
            while (occMulMatcher.find()) {
                String candidateSky = occMulMatcher.group(1);
                if (candidateSky.equals(occVar)) {
                    continue;
                }
                String between = afterOccInit.substring(0, occMulMatcher.start());
                if (isSafeZeroPreservingOccupancyOps(between, occVar)) {
                    occSkyVar = candidateSky;
                    occMulEnd = occInitEnd + occMulMatcher.end();
                }
                break;
            }
        }

        if (skyVar == null) {
            skyVar = occSkyVar;
        } else if (occSkyVar != null && !skyVar.equals(occSkyVar)) {
            return null;
        }
        if (skyVar == null) {
            return null;
        }

        if (!hasZeroVec3InitBefore(precedingBody, skyVar)) {
            return null;
        }

        Set<String> blockLocals = new HashSet<>();
        if (!verifyBlockWritesAndCalls(blockBody, skyVar, blockLocals, funcOutParams)) {
            return null;
        }

        int tailEnd = Math.max(eyeClampEnd, occMulEnd);
        String tail = blockBody.substring(tailEnd);
        if (isVarWrittenInBlock(tail, skyVar, eyeClampEnd, occMulEnd, blockBody)) {
            return null;
        }

        boolean hasLightmapGuard = occSkyVar != null
                && !isVarWrittenInText(blockBody, "lightmap")
                && isSymbolVisible(header, precedingBody, "lightmap");
        boolean hasEyeGuard = eyeClampEnd >= 0
                && !isVarWrittenInText(blockBody, "isEyeInWater")
                && isSymbolVisible(header, precedingBody, "isEyeInWater");

        if (!hasLightmapGuard && !hasEyeGuard) {
            return null;
        }
        if (hasLightmapGuard && hasEyeGuard) {
            return "lightmap.y > 0.0 && isEyeInWater < 1.0";
        }
        return hasLightmapGuard ? "lightmap.y > 0.0" : "isEyeInWater < 1.0";
    }

    private static boolean isSafeZeroPreservingOccupancyOps(String between, String occVar) {
        String q = Pattern.quote(occVar);
        String cleaned = stripComments(between).trim();
        if (cleaned.isEmpty()) {
            return true;
        }
        Pattern clampPattern = Pattern.compile(
                "^" + q + "\\s*=\\s*clamp\\s*\\(\\s*1(?:\\.0+)?[fF]?\\s*-\\s*\\(\\s*1(?:\\.0+)?[fF]?\\s*-\\s*"
                        + q + "\\s*\\)\\s*\\*\\s*(" + FLOAT_LITERAL + ")\\s*,\\s*0(?:\\.0+)?[fF]?\\s*,\\s*1(?:\\.0+)?[fF]?\\s*\\)$"
        );
        Pattern sqrPattern = Pattern.compile("^" + q + "\\s*\\*=\\s*" + q + "$");
        for (String rawStmt : cleaned.split(";")) {
            String stmt = rawStmt.trim();
            if (stmt.isEmpty()) {
                continue;
            }
            Matcher cm = clampPattern.matcher(stmt);
            if (cm.matches()) {
                try {
                    if (Float.parseFloat(cm.group(1)) >= 1.0f) {
                        continue;
                    }
                } catch (NumberFormatException ignored) {
                }
                return false;
            }
            if (!sqrPattern.matcher(stmt).matches()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasZeroVec3InitBefore(String precedingBody, String skyVar) {
        String q = Pattern.quote(skyVar);
        Pattern initZero = Pattern.compile(
                "\\bvec3\\s+" + q + "\\s*=\\s*vec3\\s*\\(\\s*0(?:\\.0+)?[fF]?(?:\\s*,\\s*0(?:\\.0+)?[fF]?\\s*,\\s*0(?:\\.0+)?[fF]?)?\\s*\\)\\s*;"
        );
        int lastInitEnd = -1;
        Matcher m = initZero.matcher(precedingBody);
        while (m.find()) {
            lastInitEnd = m.end();
        }
        if (lastInitEnd < 0) {
            return false;
        }
        // 确保从 vec3 skyReflection = vec3(0.0); 到 if (reflection.a < 1.0) 之间没有在同层改写 skyReflection
        String afterInit = precedingBody.substring(lastInitEnd);
        return !isVarWrittenInText(afterInit, skyVar);
    }

    private static boolean verifyBlockWritesAndCalls(
            String blockBody,
            String skyVar,
            Set<String> blockLocals,
            Map<String, boolean[]> funcOutParams
    ) {
        String cleaned = stripComments(blockBody);
        for (String stmt : splitTopLevelStatements(cleaned)) {
            if (stmt.isEmpty() || stmt.startsWith("#")) {
                continue;
            }
            if (stmt.startsWith("if") || stmt.startsWith("for") || stmt.startsWith("while") || stmt.startsWith("switch")) {
                return false;
            }

            Matcher declMatcher = LOCAL_DECL_STMT_PATTERN.matcher(stmt);
            if (declMatcher.matches()) {
                String declRest = declMatcher.group(1);
                if (!collectLocalDeclaredNames(declRest, blockLocals)) {
                    return false;
                }
                if (!checkFunctionCallsInStmt(stmt, skyVar, blockLocals, funcOutParams)) {
                    return false;
                }
                continue;
            }

            Matcher assignMatcher = ASSIGNMENT_LVALUE_PATTERN.matcher(stmt);
            if (assignMatcher.find()) {
                String target = assignMatcher.group(1);
                if (!target.equals(skyVar) && !blockLocals.contains(target)) {
                    return false;
                }
                if (!checkFunctionCallsInStmt(stmt, skyVar, blockLocals, funcOutParams)) {
                    return false;
                }
                continue;
            }

            Matcher incMatcher = INC_DEC_PREFIX_PATTERN.matcher(stmt);
            if (incMatcher.find()) {
                String target = incMatcher.group(1);
                if (!target.equals(skyVar) && !blockLocals.contains(target)) {
                    return false;
                }
                continue;
            }

            if (!checkFunctionCallsInStmt(stmt, skyVar, blockLocals, funcOutParams)) {
                return false;
            }
        }
        return true;
    }

    private static boolean checkFunctionCallsInStmt(
            String stmt,
            String skyVar,
            Set<String> blockLocals,
            Map<String, boolean[]> funcOutParams
    ) {
        Matcher callMatcher = FUNC_CALL_PATTERN.matcher(stmt);
        while (callMatcher.find()) {
            String fnName = callMatcher.group(1);
            if (PURE_GLSL_CALLS.contains(fnName)) {
                continue;
            }
            int openParen = callMatcher.end() - 1;
            int closeParen = findMatchingParen(stmt, openParen);
            if (closeParen < 0) {
                return false;
            }
            boolean[] outFlags = funcOutParams.get(fnName);
            if (outFlags == null) {
                return false;
            }
            String argsStr = stmt.substring(openParen + 1, closeParen);
            List<String> args = splitCommaArgs(argsStr);
            for (int i = 0; i < args.size() && i < outFlags.length; i++) {
                if (outFlags[i]) {
                    String arg = args.get(i).trim();
                    if (!arg.equals(skyVar) && !blockLocals.contains(arg)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isVarWrittenInBlock(
            String tail,
            String skyVar,
            int eyeClampEnd,
            int occMulEnd,
            String blockBody
    ) {
        String strippedTail = stripComments(tail).trim();
        if (!strippedTail.isEmpty() && isVarWrittenInText(strippedTail, skyVar)) {
            return true;
        }
        if (eyeClampEnd >= 0 && occMulEnd >= 0) {
            int firstEnd = Math.min(eyeClampEnd, occMulEnd);
            int secondEnd = Math.max(eyeClampEnd, occMulEnd);
            String between = stripComments(blockBody.substring(firstEnd, secondEnd));
            for (String s : splitTopLevelStatements(between)) {
                if (s.isEmpty()) {
                    continue;
                }
                if (isVarWrittenInText(s, skyVar)
                        && !EYE_IN_WATER_CLAMP_PATTERN.matcher(s + ";").matches()
                        && !s.matches("^" + Pattern.quote(skyVar) + "\\s*\\*=\\s*[A-Za-z_]\\w*$")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isVarWrittenInText(String text, String varName) {
        String q = Pattern.quote(varName);
        Pattern writePat = Pattern.compile(
                "\\b" + q + "(?:\\.[rgbaaxyzwstpq]+|\\s*\\[[^\\]]+\\])*\\s*(?:[+\\-*/%&|^]?=(?!=)|\\+\\+|--)|(?:\\+\\+|--)\\s*" + q + "\\b"
        );
        return writePat.matcher(text).find();
    }

    private static boolean isSymbolVisible(String header, String precedingBody, String symbol) {
        Pattern p = Pattern.compile("\\b" + Pattern.quote(symbol) + "\\b");
        return p.matcher(header).find() || p.matcher(precedingBody).find();
    }

    private static Map<String, boolean[]> parseFunctionOutParams(String header) {
        Map<String, boolean[]> map = new java.util.HashMap<>();
        Matcher m = FUNC_DEF_PATTERN.matcher(stripComments(header));
        while (m.find()) {
            String fnName = m.group(1);
            String paramsStr = m.group(2).trim();
            if (paramsStr.isEmpty() || "void".equals(paramsStr)) {
                map.put(fnName, new boolean[0]);
                continue;
            }
            List<String> params = splitCommaArgs(paramsStr);
            boolean[] flags = new boolean[params.size()];
            for (int i = 0; i < params.size(); i++) {
                String p = params.get(i).trim();
                flags[i] = p.startsWith("out ") || p.startsWith("inout ")
                        || p.contains(" out ") || p.contains(" inout ");
            }
            map.put(fnName, flags);
        }
        return map;
    }

    private static boolean collectLocalDeclaredNames(String declRest, Set<String> out) {
        int parenDepth = 0;
        int bracketDepth = 0;
        int segStart = 0;
        for (int i = 0; i <= declRest.length(); i++) {
            char c = i < declRest.length() ? declRest.charAt(i) : ',';
            if (c == '(') {
                parenDepth++;
            } else if (c == ')') {
                parenDepth--;
            } else if (c == '[') {
                bracketDepth++;
            } else if (c == ']') {
                bracketDepth--;
            } else if (c == ',' && parenDepth == 0 && bracketDepth == 0) {
                String seg = declRest.substring(segStart, i).trim();
                int eqIdx = seg.indexOf('=');
                if (eqIdx >= 0) {
                    seg = seg.substring(0, eqIdx).trim();
                }
                Matcher id = LEADING_IDENT_PATTERN.matcher(seg);
                if (!id.find()) {
                    return false;
                }
                out.add(id.group(1));
                segStart = i + 1;
            }
        }
        return true;
    }

    private static List<String> splitTopLevelStatements(String text) {
        List<String> stmts = new java.util.ArrayList<>();
        int paren = 0;
        int brace = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                paren++;
            } else if (c == ')') {
                paren--;
            } else if (c == '{') {
                brace++;
            } else if (c == '}') {
                brace--;
            } else if (c == ';' && paren == 0 && brace == 0) {
                String s = text.substring(start, i).trim();
                if (!s.isEmpty()) {
                    stmts.add(s);
                }
                start = i + 1;
            }
        }
        String tail = text.substring(start).trim();
        if (!tail.isEmpty()) {
            stmts.add(tail);
        }
        return stmts;
    }

    private static List<String> splitCommaArgs(String text) {
        List<String> args = new java.util.ArrayList<>();
        int paren = 0;
        int bracket = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                paren++;
            } else if (c == ')') {
                paren--;
            } else if (c == '[') {
                bracket++;
            } else if (c == ']') {
                bracket--;
            } else if (c == ',' && paren == 0 && bracket == 0) {
                args.add(text.substring(start, i));
                start = i + 1;
            }
        }
        if (start < text.length()) {
            args.add(text.substring(start));
        }
        return args;
    }

    private static String stripComments(String src) {
        StringBuilder sb = new StringBuilder(src.length());
        int len = src.length();
        for (int i = 0; i < len; i++) {
            char c = src.charAt(i);
            if (c == '/' && i + 1 < len) {
                char next = src.charAt(i + 1);
                if (next == '/') {
                    int nl = src.indexOf('\n', i + 2);
                    if (nl < 0) {
                        break;
                    }
                    sb.append('\n');
                    i = nl;
                    continue;
                }
                if (next == '*') {
                    int end = src.indexOf("*/", i + 2);
                    i = end < 0 ? len - 1 : end + 1;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static int findMatchingBrace(String text, int openBrace) {
        int depth = 1;
        int len = text.length();
        for (int i = openBrace + 1; i < len; i++) {
            char c = text.charAt(i);
            if (c == '/' && i + 1 < len) {
                char next = text.charAt(i + 1);
                if (next == '/') {
                    int nl = text.indexOf('\n', i + 2);
                    i = nl < 0 ? len - 1 : nl;
                    continue;
                }
                if (next == '*') {
                    int end = text.indexOf("*/", i + 2);
                    i = end < 0 ? len - 1 : end + 1;
                    continue;
                }
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static int findMatchingParen(String text, int openParen) {
        int depth = 1;
        for (int i = openParen + 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static String buildCutoutZPrepassFragment(String vert, String frag, AlphaTest alpha) {
        if (vert == null || !isForwardLitCutoutSafeForZPrepass(frag)) {
            return null;
        }
        if (SIDE_EFFECT_PATTERN.matcher(vert).find()) {
            return null;
        }
        int[] mainSpan = findMainBodySpan(frag);
        if (mainSpan == null) {
            return null;
        }
        String body = frag.substring(mainSpan[0], mainSpan[1]);

        String explicitCond = null;
        String explicitVar = null;
        Matcher explicitMatcher = EXPLICIT_ALPHA_DISCARD_PATTERN.matcher(body);
        if (explicitMatcher.find()) {
            explicitVar = explicitMatcher.group(1);
            explicitCond = explicitVar + ".a " + explicitMatcher.group(2) + " " + explicitMatcher.group(3);
        }

        // 仅允许存在 alpha 测试相关的 discard，自动规避 DH 距离 dither / 边界雾 dither 等额外裁剪
        String strippedBody = TAIL_IRIS_ALPHA_PATTERN.matcher(body).replaceAll("");
        strippedBody = EXPLICIT_ALPHA_DISCARD_PATTERN.matcher(strippedBody).replaceAll("");
        strippedBody = strippedBody.replaceAll(
                "if\\s*\\(\\s*!\\s*\\(\\s*[A-Za-z_]\\w*\\.a\\s*(?:>=|>)\\s*iris_currentAlphaTest\\s*\\)\\s*\\)\\s*(?:\\{\\s*discard\\s*;\\s*\\}|discard\\s*;)",
                ""
        );
        if (DISCARD_STMT_PATTERN.matcher(strippedBody).find()) {
            return null;
        }

        TopLevelVec4Init init = explicitVar != null
                ? findTopLevelVec4TextureInit(body, explicitVar)
                : findFirstTopLevelVec4TextureInit(body);
        if (init == null) {
            return null;
        }

        String discardCond;
        if (explicitCond != null) {
            discardCond = explicitCond;
        } else if (alpha != null && alpha != AlphaTest.ALWAYS) {
            AlphaTestFunction fn = alpha.function();
            if (fn == AlphaTestFunction.GREATER) {
                discardCond = "!(" + init.varName + ".a > iris_currentAlphaTest)";
            } else if (fn == AlphaTestFunction.GEQUAL) {
                discardCond = "!(" + init.varName + ".a >= iris_currentAlphaTest)";
            } else {
                return null;
            }
        } else {
            return null;
        }

        String header = frag.substring(0, mainSpan[0]);
        Set<String> declaredSymbols = new HashSet<>();
        StringBuilder headerBuilder = new StringBuilder();
        boolean hasAlphaUniform = false;
        for (String rawLine : header.split("\n", -1)) {
            String trimmed = rawLine.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (HEADER_LINE_PATTERN.matcher(trimmed).matches()) {
                headerBuilder.append(trimmed).append('\n');
                if (extractDeclaredNames(trimmed, declaredSymbols)
                        && declaredSymbols.contains("iris_currentAlphaTest")) {
                    hasAlphaUniform = true;
                }
            }
        }
        if (headerBuilder.length() == 0 || !isInitExprSelfContained(init.initExpr, declaredSymbols)) {
            return null;
        }
        if (discardCond.contains("iris_currentAlphaTest") && !hasAlphaUniform) {
            headerBuilder.append("uniform float iris_currentAlphaTest;\n");
        }
        headerBuilder.append("\nvoid main() {\n\tvec4 ")
                .append(init.varName)
                .append(" = ")
                .append(init.initExpr)
                .append(";\n\tif (")
                .append(discardCond)
                .append(") { discard; }\n}\n");
        return headerBuilder.toString();
    }

    private static boolean isInitExprSelfContained(String expr, Set<String> declaredSymbols) {
        Matcher m = IDENTIFIER_PATTERN.matcher(expr);
        while (m.find()) {
            int start = m.start();
            int end = m.end();
            String id = m.group(1);
            if (start > 0 && expr.charAt(start - 1) == '.') {
                continue;
            }
            if (start > 0 && Character.isDigit(expr.charAt(start - 1))) {
                continue;
            }
            int next = skipSpaces(expr, end);
            if (next < expr.length() && expr.charAt(next) == '(') {
                if (!SAFE_BUILTINS.contains(id)) {
                    return false;
                }
                continue;
            }
            if (!declaredSymbols.contains(id)) {
                return false;
            }
        }
        return true;
    }

    private static TopLevelVec4Init findTopLevelVec4TextureInit(String body, String varName) {
        Pattern p = Pattern.compile("\\bvec4\\s+" + Pattern.quote(varName) + "\\s*=\\s*([^;]+);");
        Matcher m = p.matcher(body);
        while (m.find()) {
            if (braceDepthAt(body, m.start()) != 0) {
                continue;
            }
            String expr = m.group(1).trim();
            if (expr.contains("texture2D(") || expr.contains("texture(")) {
                return new TopLevelVec4Init(varName, expr, m.end());
            }
        }
        return null;
    }

    private static TopLevelVec4Init findFirstTopLevelVec4TextureInit(String body) {
        Pattern p = Pattern.compile("\\bvec4\\s+([A-Za-z_]\\w*)\\s*=\\s*([^;]+);");
        Matcher m = p.matcher(body);
        while (m.find()) {
            if (braceDepthAt(body, m.start()) != 0) {
                continue;
            }
            String expr = m.group(2).trim();
            if (expr.contains("texture2D(") || expr.contains("texture(")) {
                return new TopLevelVec4Init(m.group(1), expr, m.end());
            }
        }
        return null;
    }

    private static boolean hasEarlyAlphaDiscardForVar(String middle, String varName) {
        Pattern p = Pattern.compile("\\b" + Pattern.quote(varName) + "\\.(?:a|w)\\b");
        for (String line : middle.split("\n")) {
            if (line.contains("discard") && p.matcher(line).find()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAlphaPotentiallyModified(String middle, String varName) {
        String q = Pattern.quote(varName);
        Pattern alphaWrite = Pattern.compile(
                "\\b" + q + "(?:\\.(?:[rgbaaxyzw]*[aw][rgbaaxyzw]*)|\\s*\\[\\s*3\\s*\\])?\\s*(?:[+\\-*/%&|^]?=(?!=)|\\+\\+|--)"
        );
        if (alphaWrite.matcher(middle).find()) {
            return true;
        }
        // bare var 作为函数参数传出可能被 inout/out 形参改写 alpha
        Pattern bareCallArg = Pattern.compile("[(,]\\s*" + q + "\\s*[,)]");
        return bareCallArg.matcher(middle).find();
    }

    private static boolean isScalarPotentiallyModified(String text, String varName) {
        Pattern p = Pattern.compile("\\b" + Pattern.quote(varName) + "\\s*(?:[+\\-*/%&|^]?=(?!=)|\\+\\+|--)");
        return p.matcher(text).find();
    }

    private static boolean extractDeclaredNames(String trimmedDecl, Set<String> out) {
        if (trimmedDecl.startsWith("#") || trimmedDecl.startsWith("precision")) {
            return false;
        }
        String noSemi = trimmedDecl.endsWith(";")
                ? trimmedDecl.substring(0, trimmedDecl.length() - 1).trim()
                : trimmedDecl;
        Matcher prefix = DECL_PREFIX_PATTERN.matcher(noSemi);
        if (!prefix.find()) {
            return false;
        }
        String rest = noSemi.substring(prefix.end());
        boolean extracted = false;
        int parenDepth = 0;
        int bracketDepth = 0;
        int segStart = 0;
        for (int i = 0; i <= rest.length(); i++) {
            char c = i < rest.length() ? rest.charAt(i) : ',';
            if (c == '(') {
                parenDepth++;
            } else if (c == ')') {
                parenDepth--;
            } else if (c == '[') {
                bracketDepth++;
            } else if (c == ']') {
                bracketDepth--;
            } else if (c == ',' && parenDepth == 0 && bracketDepth == 0) {
                String seg = rest.substring(segStart, i).trim();
                int eqIdx = seg.indexOf('=');
                if (eqIdx >= 0) {
                    seg = seg.substring(0, eqIdx).trim();
                }
                Matcher id = LEADING_IDENT_PATTERN.matcher(seg);
                if (id.find()) {
                    out.add(id.group(1));
                    extracted = true;
                }
                segStart = i + 1;
            }
        }
        return extracted;
    }

    private static boolean hasFloatVaryingDecl(String header, String varName, boolean isFrag) {
        String qualifier = isFrag ? "(?:in|varying)" : "(?:out|varying)";
        Pattern p = Pattern.compile(
                "(?:^|\\s)(?:(?:flat|smooth|noperspective|centroid)\\s+)*" + qualifier + "\\s+float\\s+[^;{]*\\b" + Pattern.quote(varName) + "\\b[^;{]*;"
        );
        return p.matcher(header).find();
    }

    private static int[] findMainBodySpan(String src) {
        Matcher m = MAIN_DECL_PATTERN.matcher(src);
        if (!m.find()) {
            return null;
        }
        int openBrace = m.end() - 1;
        int depth = 1;
        int len = src.length();
        for (int i = openBrace + 1; i < len; i++) {
            char c = src.charAt(i);
            if (c == '/' && i + 1 < len) {
                char next = src.charAt(i + 1);
                if (next == '/') {
                    int nl = src.indexOf('\n', i + 2);
                    i = nl < 0 ? len - 1 : nl;
                    continue;
                }
                if (next == '*') {
                    int end = src.indexOf("*/", i + 2);
                    i = end < 0 ? len - 1 : end + 1;
                    continue;
                }
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return new int[]{openBrace + 1, i};
                }
            }
        }
        return null;
    }

    private static int braceDepthAt(String text, int pos) {
        int depth = 0;
        for (int i = 0; i < pos; i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            }
        }
        return depth;
    }

    private static int countMatches(Pattern p, String text) {
        Matcher m = p.matcher(text);
        int count = 0;
        while (m.find()) {
            count++;
        }
        return count;
    }

    private static int skipSpaces(String s, int idx) {
        int i = idx;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static String prependMarker(String src, String marker) {
        if (src.startsWith("#version")) {
            int nl = src.indexOf('\n');
            if (nl >= 0) {
                return src.substring(0, nl + 1) + marker + "\n" + src.substring(nl + 1);
            }
        }
        return marker + "\n" + src;
    }

    private record TopLevelVec4Init(String varName, String initExpr, int stmtEnd) {
    }
}
