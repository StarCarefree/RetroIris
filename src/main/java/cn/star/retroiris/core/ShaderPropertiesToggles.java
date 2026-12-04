package cn.star.retroiris.core;

import com.mojang.logging.LogUtils;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import org.slf4j.Logger;

public interface ShaderPropertiesToggles {
    Logger LOGGER = LogUtils.getLogger();

    boolean retroiris$isSkyEnabled();

    boolean retroiris$areStarsEnabled();

    boolean retroiris$isWeatherEnabled();

    boolean retroiris$areWeatherParticlesEnabled();

    static boolean isSkyEnabled() {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        return !(pipeline instanceof ShaderPropertiesToggles toggles) || toggles.retroiris$isSkyEnabled();
    }

    static boolean areStarsEnabled() {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        return !(pipeline instanceof ShaderPropertiesToggles toggles) || toggles.retroiris$areStarsEnabled();
    }

    static boolean isWeatherEnabled() {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        return !(pipeline instanceof ShaderPropertiesToggles toggles) || toggles.retroiris$isWeatherEnabled();
    }

    static boolean areWeatherParticlesEnabled() {
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        return !(pipeline instanceof ShaderPropertiesToggles toggles) || toggles.retroiris$areWeatherParticlesEnabled();
    }

    static boolean parseBoolValue(String key, String value, boolean fallback) {
        if ("true".equals(value) || "1".equals(value)) {
            return true;
        }
        if ("false".equals(value) || "0".equals(value)) {
            return false;
        }
        LOGGER.warn("[RetroIris] Invalid boolean directive value for {} in shaders.properties: {}", key, value);
        return fallback;
    }
}
