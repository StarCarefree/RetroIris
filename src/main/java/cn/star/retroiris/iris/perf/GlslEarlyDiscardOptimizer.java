package cn.star.retroiris.iris.perf;

import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.blending.AlphaTestFunction;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GlslEarlyDiscardOptimizer {
    public static final String OPTIMIZED_MARKER = "// retroiris:early-discard";
    public static final String SHADOW_WATER_MARKER = "// retroiris:shadow-water-discard";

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
    private static final Set<String> SAFE_BUILTINS = Set.of(
            "texture2D", "texture", "textureLod", "texture2DLod",
            "vec2", "vec3", "vec4", "float", "int",
            "clamp", "min", "max", "mix", "dot", "length"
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

        // 仅当前向光照 Cutout 可安全走 Z-Prepass 时，在 Vertex 注入 invariant gl_Position 保证双 Pass 深度比特一致
        if (enableCutoutPrepassInvariant
                && alpha != null
                && alpha != AlphaTest.ALWAYS
                && (name == null || !name.contains("shadow"))
                && newVert != null
                && newFrag != null
                && buildCutoutZPrepassFragment(newVert, newFrag, alpha) != null) {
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
