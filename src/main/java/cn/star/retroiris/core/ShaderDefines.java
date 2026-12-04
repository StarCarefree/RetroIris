package cn.star.retroiris.core;

import cn.star.retroiris.RetroIris;
import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import com.google.common.collect.ImmutableList;
import net.irisshaders.iris.helpers.StringPair;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ShaderDefines {
    private static final List<DefineEntry> CONDITIONAL_DEFINES = new CopyOnWriteArrayList<>();
    private static final List<Consumer<BiConsumer<String, String>>> DYNAMIC_PROVIDERS = new CopyOnWriteArrayList<>();

    static {
        BooleanSupplier midBlockActive = () -> !CompatGuard.isIrisAdditionsPresent()
                && RetroIrisConfig.Fixes.AT_MID_BLOCK_HIGH_COORDINATES_FIX.get()
                && !CompatGuard.isEuphoriaPatcher110Plus();
        registerDefine("IRIS_ADDITIONS_AT_MIDBLOCK_FIX", midBlockActive);
        registerDefine("EUPHORIA_PATCHES_AT_MIDBLOCK_FIX", midBlockActive);
        registerDefine("MC_MIPMAP_LEVEL", () -> {
            Minecraft mc = Minecraft.getInstance();
            return mc != null && mc.options != null
                    ? String.valueOf(mc.options.mipmapLevels().get())
                    : "4";
        }, RetroIrisConfig.Fixes.GBUFFERS_DEPTH_TEX2_FIX::get);

        registerDefine("IRIS_FEATURE_CAN_DISABLE_WEATHER",
                () -> !CompatGuard.isIrisAdditionsPresent() && RetroIrisConfig.Features.SKY_AND_WEATHER_PROPERTIES.get());
        registerDefine("MAX_COLOR_BUFFERS", "32",
                () -> !CompatGuard.isIrisAdditionsPresent() && RetroIrisConfig.Features.MORE_COLOR_BUFFERS.get());
        for (String uniformMacro : UniformBackports.UNIFORM_MACROS) {
            registerDefine(uniformMacro,
                    () -> !CompatGuard.isIrisAdditionsPresent() && RetroIrisConfig.Features.UNIFORM_BACKPORTS.get());
        }
        registerDefine("DISTANT_HORIZONS_TEXTURES",
                () -> !CompatGuard.isIrisAdditionsPresent() && DhTexturesSupport.isActive());
        registerDefine("IRIS_ADDITIONS_ENTITY_ID_BACKPORTS",
                () -> !CompatGuard.isIrisAdditionsPresent() && RetroIrisConfig.Features.ENTITY_ID_BACKPORTS.get());
    }

    private ShaderDefines() {
    }

    public static void registerDefine(String key, BooleanSupplier condition) {
        registerDefine(key, () -> "", condition);
    }

    public static void registerDefine(String key, String value, BooleanSupplier condition) {
        Objects.requireNonNull(value, "value");
        registerDefine(key, () -> value, condition);
    }

    public static void registerDefine(String key, Supplier<String> valueSupplier, BooleanSupplier condition) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(valueSupplier, "valueSupplier");
        Objects.requireNonNull(condition, "condition");
        CONDITIONAL_DEFINES.add(new DefineEntry(key, valueSupplier, condition));
    }

    public static void registerProvider(Consumer<BiConsumer<String, String>> provider) {
        Objects.requireNonNull(provider, "provider");
        DYNAMIC_PROVIDERS.add(provider);
    }

    public static ImmutableList<StringPair> appendDefines(ImmutableList<StringPair> original) {
        Map<String, String> merged = new LinkedHashMap<>();
        if (original != null) {
            for (StringPair pair : original) {
                merged.put(pair.key(), pair.value());
            }
        }

        boolean skipIrisAdditionsMacros = CompatGuard.isIrisAdditionsPresent();
        merged.put("RETROIRIS_VERSION", resolveModVersion());
        if (!skipIrisAdditionsMacros && RetroIrisConfig.General.IS_IRIS_ADDITIONS.get()) {
            merged.put("IS_IRIS_ADDITIONS", "");
        }

        for (DefineEntry entry : CONDITIONAL_DEFINES) {
            if (skipIrisAdditionsMacros && isIrisAdditionsMacro(entry.key)) {
                continue;
            }
            if (entry.condition.getAsBoolean()) {
                String value = entry.valueSupplier.get();
                merged.put(entry.key, value != null ? value : "");
            }
        }

        BiConsumer<String, String> collector = (k, v) -> {
            if (k != null && !k.isEmpty()) {
                if (skipIrisAdditionsMacros && isIrisAdditionsMacro(k)) {
                    return;
                }
                merged.put(k, v != null ? v : "");
            }
        };
        for (Consumer<BiConsumer<String, String>> provider : DYNAMIC_PROVIDERS) {
            provider.accept(collector);
        }

        ImmutableList.Builder<StringPair> builder = ImmutableList.builderWithExpectedSize(merged.size());
        for (Map.Entry<String, String> entry : merged.entrySet()) {
            builder.add(new StringPair(entry.getKey(), entry.getValue()));
        }
        return builder.build();
    }

    private static boolean isIrisAdditionsMacro(String key) {
        return "IS_IRIS_ADDITIONS".equals(key)
                || key.startsWith("IRIS_ADDITIONS_")
                || "EUPHORIA_PATCHES_AT_MIDBLOCK_FIX".equals(key)
                || "IRIS_FEATURE_CAN_DISABLE_WEATHER".equals(key)
                || "MAX_COLOR_BUFFERS".equals(key)
                || "DISTANT_HORIZONS_TEXTURES".equals(key);
    }

    private static String resolveModVersion() {
        try {
            return ModList.get()
                    .getModContainerById(RetroIris.MODID)
                    .map(ModContainer::getModInfo)
                    .map(info -> info.getVersion().toString())
                    .orElse("1.0.0");
        } catch (Throwable ignored) {
            return "1.0.0";
        }
    }

    private record DefineEntry(String key, Supplier<String> valueSupplier, BooleanSupplier condition) {
    }
}
