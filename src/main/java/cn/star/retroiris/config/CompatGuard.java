package cn.star.retroiris.config;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.LoadingModList;
import net.minecraftforge.fml.loading.moddiscovery.ModFileInfo;
import org.slf4j.Logger;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CompatGuard {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern VERSION_NUMBERS = Pattern.compile("^v?(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?");

    private static final String IRIS_CLASS_RESOURCE = "net/irisshaders/iris/Iris.class";
    private static final String SODIUM_CLASS_RESOURCE = "me/jellysquid/mods/sodium/client/SodiumClientMod.class";
    private static final String DH_CLASS_RESOURCE = "com/seibel/distanthorizons/api/DhApi.class";
    private static final String IRIS_ADDITIONS_MIXINS_RESOURCE = "iris_additions.mixins.json";
    private static final String FLEROVIUM_MIXINS_RESOURCE = "flerovium.mixins.json";
    private static final String AFOP_CUBIC_SAMPLER_MIXIN = "cn/star/afop/mixin/minecraft/client/CubicSamplerFastMixin.class";
    private static final String AFOP_CLIENT_LEVEL_SKY_MIXIN = "cn/star/afop/mixin/minecraft/client/ClientLevelSkyColorFastMixin.class";
    private static final String AFOP_FOG_RENDERER_MIXIN = "cn/star/afop/mixin/minecraft/client/FogRendererFastMixin.class";

    private static volatile boolean initialized;
    private static volatile boolean irisPresent;
    private static volatile boolean sodiumPresent;
    private static volatile boolean dhPresent;
    private static volatile boolean dh33Plus;
    private static volatile boolean chloridePresent;
    private static volatile boolean euphoriaPatcherPresent;
    private static volatile boolean euphoriaPatcher110Plus;
    private static volatile boolean irisAdditionsPresent;
    private static volatile boolean fleroviumPresent;
    private static volatile boolean afopCubicSamplerMixinPresent;
    private static volatile boolean afopClientLevelSkyMixinPresent;
    private static volatile boolean afopFogRendererMixinPresent;
    private static volatile Map<String, String> modVersions = Collections.emptyMap();

    private CompatGuard() {
    }

    public static void init(ClassLoader classLoader) {
        if (initialized) {
            return;
        }
        synchronized (CompatGuard.class) {
            if (initialized) {
                return;
            }
            ClassLoader cl = classLoader != null ? classLoader : CompatGuard.class.getClassLoader();
            // 仅通过资源定位探测，避免在 Mixin 插件阶段提前触发目标模组类加载
            irisPresent = cl.getResource(IRIS_CLASS_RESOURCE) != null;
            sodiumPresent = cl.getResource(SODIUM_CLASS_RESOURCE) != null;
            dhPresent = cl.getResource(DH_CLASS_RESOURCE) != null;
            boolean irisAdditionsResource = cl.getResource(IRIS_ADDITIONS_MIXINS_RESOURCE) != null;
            boolean fleroviumResource = cl.getResource(FLEROVIUM_MIXINS_RESOURCE) != null;
            afopCubicSamplerMixinPresent = cl.getResource(AFOP_CUBIC_SAMPLER_MIXIN) != null;
            afopClientLevelSkyMixinPresent = cl.getResource(AFOP_CLIENT_LEVEL_SKY_MIXIN) != null;
            afopFogRendererMixinPresent = cl.getResource(AFOP_FOG_RENDERER_MIXIN) != null;

            Map<String, String> detected = new LinkedHashMap<>();
            LoadingModList modList = safeGetLoadingModList();
            String irisAdditionsVer = null;
            String fleroviumVer = null;
            if (modList != null) {
                recordModVersion(modList, "oculus", detected);
                recordModVersion(modList, "embeddium", detected);
                String chlorideVer = recordModVersion(modList, "chloride", detected);
                chloridePresent = chlorideVer != null;

                String euphoriaVer = recordModVersion(modList, "euphoria_patcher", detected);
                euphoriaPatcherPresent = euphoriaVer != null;
                euphoriaPatcher110Plus = euphoriaVer != null && isVersionAtLeast(euphoriaVer, 1, 10, 0);

                String dhVer = recordModVersion(modList, "distanthorizons", detected);
                dh33Plus = dhPresent && dhVer != null && isVersionAtLeast(dhVer, 3, 3, 0);

                irisAdditionsVer = recordModVersion(modList, "iris_additions", detected);
                fleroviumVer = recordModVersion(modList, "flerovium", detected);
            }
            irisAdditionsPresent = irisAdditionsResource || irisAdditionsVer != null;
            fleroviumPresent = fleroviumResource || fleroviumVer != null;
            modVersions = Collections.unmodifiableMap(detected);
            initialized = true;
        }
    }

    private static void ensureInitialized() {
        if (!initialized) {
            init(CompatGuard.class.getClassLoader());
        }
    }

    private static LoadingModList safeGetLoadingModList() {
        try {
            return LoadingModList.get();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String recordModVersion(LoadingModList modList, String modId, Map<String, String> out) {
        ModFileInfo fileInfo = modList.getModFileById(modId);
        if (fileInfo == null || fileInfo.getMods().isEmpty()) {
            return null;
        }
        String version = fileInfo.getMods().get(0).getVersion().toString();
        out.put(modId, version);
        return version;
    }

    static boolean isVersionAtLeast(String version, int reqMajor, int reqMinor, int reqPatch) {
        if (version == null || version.isEmpty()) {
            return false;
        }
        Matcher matcher = VERSION_NUMBERS.matcher(version.trim());
        if (!matcher.find()) {
            return false;
        }
        int major = parsePart(matcher.group(1));
        int minor = parsePart(matcher.group(2));
        int patch = parsePart(matcher.group(3));
        if (major != reqMajor) {
            return major > reqMajor;
        }
        if (minor != reqMinor) {
            return minor > reqMinor;
        }
        return patch >= reqPatch;
    }

    private static int parsePart(String part) {
        if (part == null || part.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(part);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public static boolean isIrisPresent() {
        ensureInitialized();
        return irisPresent;
    }

    public static boolean isSodiumPresent() {
        ensureInitialized();
        return sodiumPresent;
    }

    public static boolean isDhPresent() {
        ensureInitialized();
        return dhPresent;
    }

    public static boolean isDh33Plus() {
        ensureInitialized();
        return dh33Plus;
    }

    public static boolean isChloridePresent() {
        ensureInitialized();
        return chloridePresent;
    }

    public static boolean isEuphoriaPatcherPresent() {
        ensureInitialized();
        return euphoriaPatcherPresent;
    }

    public static boolean isEuphoriaPatcher110Plus() {
        ensureInitialized();
        return euphoriaPatcher110Plus;
    }

    public static boolean isIrisAdditionsPresent() {
        ensureInitialized();
        return irisAdditionsPresent;
    }

    public static boolean isFleroviumPresent() {
        ensureInitialized();
        return fleroviumPresent;
    }

    public static boolean hasAfopCubicSamplerMixin() {
        ensureInitialized();
        return afopCubicSamplerMixinPresent;
    }

    public static boolean hasAfopClientLevelSkyMixin() {
        ensureInitialized();
        return afopClientLevelSkyMixinPresent;
    }

    public static boolean hasAfopFogRendererMixin() {
        ensureInitialized();
        return afopFogRendererMixinPresent;
    }

    public static String getDetectedVersion(String modId) {
        ensureInitialized();
        return modVersions.get(modId);
    }

    public static void logDiagnostics() {
        ensureInitialized();
        LOGGER.info(
                "[RetroIris] Compat probe: iris={}, sodium={}, dh={} (dh>=3.3={}), chloride={}, euphoria_patcher={} (>=1.10={}), iris_additions={}, flerovium={}, versions={}",
                irisPresent,
                sodiumPresent,
                dhPresent,
                dh33Plus,
                chloridePresent,
                euphoriaPatcherPresent,
                euphoriaPatcher110Plus,
                irisAdditionsPresent,
                fleroviumPresent,
                modVersions
        );
        if (fleroviumPresent) {
            LOGGER.info("[RetroIris] Flerovium detected: bypassing overlapping OcclusionCuller/SingleQuadParticle optimizations.");
        }
        if (irisAdditionsPresent) {
            LOGGER.warn("[RetroIris] iris_additions detected alongside RetroIris! RetroIris already includes all IrisAdditions fixes and features; consider removing iris_additions. Overlapping RetroIris modules and macros will be automatically bypassed.");
        }
        if (euphoriaPatcher110Plus) {
            LOGGER.info("[RetroIris] Euphoria Patcher >= 1.10.0 detected: overlapping fixes/features will be bypassed.");
        }
        if (chloridePresent) {
            LOGGER.info("[RetroIris] Chloride detected: keeping non-invasive hooks and avoiding HUD/foliage/fog overrides.");
        }
        if (afopCubicSamplerMixinPresent || afopClientLevelSkyMixinPresent || afopFogRendererMixinPresent) {
            LOGGER.info(
                    "[RetroIris] AFoP sky/fog sampler mixins detected (cubic={}, sky={}, fog={}): yielding RetroIris sky/fog sampler mixins.",
                    afopCubicSamplerMixinPresent,
                    afopClientLevelSkyMixinPresent,
                    afopFogRendererMixinPresent
            );
        }
    }
}
