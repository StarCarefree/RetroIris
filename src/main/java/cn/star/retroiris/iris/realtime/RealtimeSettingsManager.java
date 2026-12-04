package cn.star.retroiris.iris.realtime;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.mixin.iris.features.RealtimeIrisInvoker;
import com.mojang.logging.LogUtils;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.option.MergedBooleanOption;
import net.irisshaders.iris.shaderpack.option.MergedStringOption;
import net.irisshaders.iris.shaderpack.option.OptionSet;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import net.irisshaders.iris.shaderpack.option.values.MutableOptionValues;
import net.irisshaders.iris.shaderpack.option.values.OptionValues;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

public final class RealtimeSettingsManager {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<String, RealtimeOptionType> DECLARED_OPTIONS = new ConcurrentHashMap<>();
    private static final Map<String, String> COMMITTED_VALUES = new ConcurrentHashMap<>();
    private static final Map<String, String> PENDING_VALUES = new ConcurrentHashMap<>();
    private static final Map<String, LiveValue> LIVE_VALUES = new ConcurrentHashMap<>();

    private RealtimeSettingsManager() {
    }

    public static void beginPackLoad(Path shaderRoot, Map<String, String> initialConfigs) {
        DECLARED_OPTIONS.clear();
        COMMITTED_VALUES.clear();
        PENDING_VALUES.clear();
        LIVE_VALUES.clear();

        if (!RetroIrisConfig.Features.REALTIME_SETTINGS.get() || shaderRoot == null) {
            return;
        }
        Path realtimeFile = shaderRoot.resolve("realtime.properties");
        if (!Files.isRegularFile(realtimeFile)) {
            return;
        }
        try {
            String raw = Files.readString(realtimeFile, StandardCharsets.ISO_8859_1);
            Properties props = new Properties();
            props.load(new StringReader(raw));
            for (String key : props.stringPropertyNames()) {
                RealtimeOptionType type = RealtimeOptionType.parse(props.getProperty(key));
                if (type != null) {
                    String trimmedKey = key.trim();
                    DECLARED_OPTIONS.put(trimmedKey, type);
                    LIVE_VALUES.put(trimmedKey, new LiveValue(type));
                    if (initialConfigs != null && initialConfigs.containsKey(trimmedKey)) {
                        String val = initialConfigs.get(trimmedKey);
                        COMMITTED_VALUES.put(trimmedKey, val);
                        updateLiveValue(trimmedKey, val);
                    }
                } else {
                    LOGGER.warn("[RetroIris] Unknown realtime.properties type for {}: {}", key, props.getProperty(key));
                }
            }
            if (!DECLARED_OPTIONS.isEmpty()) {
                LOGGER.info("[RetroIris] Loaded {} realtime shader option(s) from realtime.properties", DECLARED_OPTIONS.size());
            }
        } catch (IOException e) {
            LOGGER.warn("[RetroIris] Failed to read realtime.properties: {}", e.getMessage());
        }
    }

    public static void finishOptionLoad(ShaderPackOptions options) {
        finishOptionLoad(options, null);
    }

    public static void finishOptionLoad(ShaderPackOptions options, Map<String, String> initialConfigs) {
        if (!isActive() || options == null) {
            return;
        }
        OptionSet optionSet = options.getOptionSet();
        OptionValues values = options.getOptionValues();
        for (Map.Entry<String, RealtimeOptionType> entry : DECLARED_OPTIONS.entrySet()) {
            String key = entry.getKey();
            String resolved = null;
            if (initialConfigs != null && initialConfigs.containsKey(key)) {
                resolved = initialConfigs.get(key);
            } else if (COMMITTED_VALUES.containsKey(key)) {
                resolved = COMMITTED_VALUES.get(key);
            } else {
                MergedBooleanOption boolOpt = optionSet.getBooleanOptions().get(key);
                if (boolOpt != null) {
                    resolved = Boolean.toString(values.getBooleanValueOrDefault(key));
                } else {
                    MergedStringOption strOpt = optionSet.getStringOptions().get(key);
                    if (strOpt != null) {
                        resolved = values.getStringValueOrDefault(key);
                    }
                }
            }
            if (resolved != null) {
                COMMITTED_VALUES.put(key, resolved);
                updateLiveValue(key, resolved);
            }
        }
    }

    public static boolean isActive() {
        return RetroIrisConfig.Features.REALTIME_SETTINGS.get() && !DECLARED_OPTIONS.isEmpty();
    }

    public static boolean isRealtimeOption(String key) {
        return key != null && isActive() && DECLARED_OPTIONS.containsKey(key);
    }

    public static String uniformDeclarationFor(String key) {
        RealtimeOptionType type = DECLARED_OPTIONS.get(key);
        if (type == null) {
            return null;
        }
        return "uniform " + type.glslType() + " " + key + ";";
    }

    public static void registerUniforms(UniformHolder uniforms) {
        if (!isActive()) {
            return;
        }
        for (Map.Entry<String, RealtimeOptionType> entry : DECLARED_OPTIONS.entrySet()) {
            String key = entry.getKey();
            LiveValue live = LIVE_VALUES.get(key);
            if (live == null) {
                continue;
            }
            switch (entry.getValue()) {
                case FLOAT -> uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, key, live::getFloatValue);
                case INT -> uniforms.uniform1i(UniformUpdateFrequency.PER_FRAME, key, live::getIntValue);
                case BOOL -> uniforms.uniform1b(UniformUpdateFrequency.PER_FRAME, key, live::getBoolValue);
            }
        }
    }

    public static void setPendingValue(String key, String value) {
        if (!isRealtimeOption(key) || value == null) {
            return;
        }
        PENDING_VALUES.put(key, value);
        updateLiveValue(key, value);
    }

    public static boolean hasPendingChanges() {
        return !PENDING_VALUES.isEmpty();
    }

    public static Map<String, String> getPendingValues() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(PENDING_VALUES));
    }

    public static void commitPending() {
        if (PENDING_VALUES.isEmpty()) {
            return;
        }
        COMMITTED_VALUES.putAll(PENDING_VALUES);
        ShaderPack pack = Iris.getCurrentPack().orElse(null);
        String packName = Iris.getCurrentPackName();
        if (pack != null && packName != null && !packName.isEmpty()) {
            OptionValues values = pack.getShaderPackOptions().getOptionValues();
            if (values instanceof MutableOptionValues mutable) {
                mutable.addAll(PENDING_VALUES);
            }
            MutableOptionValues copy = pack.getShaderPackOptions().getOptionValues().mutableCopy();
            Properties props = new Properties();
            copy.getBooleanValues().forEach((k, v) -> props.setProperty(k, Boolean.toString(v)));
            copy.getStringValues().forEach(props::setProperty);
            Path configFile = Iris.getShaderpacksDirectory().resolve(packName + ".txt");
            RealtimeIrisInvoker.retroiris$tryUpdateConfigPropertiesFile(configFile, props);
        }
        PENDING_VALUES.clear();
    }

    public static void flushPendingToQueue() {
        if (PENDING_VALUES.isEmpty()) {
            return;
        }
        Iris.getShaderPackOptionQueue().putAll(PENDING_VALUES);
        COMMITTED_VALUES.putAll(PENDING_VALUES);
        PENDING_VALUES.clear();
    }

    public static void revertPending() {
        if (PENDING_VALUES.isEmpty()) {
            return;
        }
        for (String key : PENDING_VALUES.keySet()) {
            String committed = COMMITTED_VALUES.get(key);
            if (committed != null) {
                updateLiveValue(key, committed);
            }
        }
        PENDING_VALUES.clear();
    }

    public static void appendLiveValues(Properties out) {
        if (!isActive()) {
            return;
        }
        COMMITTED_VALUES.forEach(out::setProperty);
    }

    private static void updateLiveValue(String key, String raw) {
        LiveValue live = LIVE_VALUES.get(key);
        if (live != null) {
            live.setFromString(raw);
        }
    }

    private static final class LiveValue {
        private final RealtimeOptionType type;
        private volatile float floatValue;
        private volatile int intValue;
        private volatile boolean boolValue;

        private LiveValue(RealtimeOptionType type) {
            this.type = type;
        }

        private void setFromString(String raw) {
            if (raw == null) {
                return;
            }
            String trimmed = raw.trim();
            switch (type) {
                case FLOAT -> {
                    try {
                        this.floatValue = Float.parseFloat(trimmed);
                    } catch (NumberFormatException ignored) {
                    }
                }
                case INT -> {
                    try {
                        this.intValue = Integer.parseInt(trimmed);
                    } catch (NumberFormatException ignored) {
                        try {
                            this.intValue = (int) Float.parseFloat(trimmed);
                        } catch (NumberFormatException ignored2) {
                        }
                    }
                }
                case BOOL -> this.boolValue = "true".equalsIgnoreCase(trimmed) || "1".equals(trimmed);
            }
        }

        private float getFloatValue() {
            return floatValue;
        }

        private int getIntValue() {
            return intValue;
        }

        private boolean getBoolValue() {
            return boolValue;
        }
    }
}
