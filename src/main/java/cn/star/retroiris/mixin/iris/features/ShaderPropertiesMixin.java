package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.ShaderPropertiesToggles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Properties;
import java.util.function.BiConsumer;

@Mixin(ShaderProperties.class)
public class ShaderPropertiesMixin implements ShaderPropertiesToggles {
    @Unique
    private boolean retroiris$sky = true;

    @Unique
    private boolean retroiris$stars = true;

    @Unique
    private boolean retroiris$weather = true;

    @Unique
    private boolean retroiris$weatherParticles = true;

    @WrapOperation(
            method = "<init>(Ljava/lang/String;Lnet/irisshaders/iris/shaderpack/option/ShaderPackOptions;Ljava/lang/Iterable;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Properties;forEach(Ljava/util/function/BiConsumer;)V", ordinal = 0),
            remap = false
    )
    private void retroiris$parseSkyAndWeatherProperties(Properties instance, BiConsumer<Object, Object> action, Operation<Void> original) {
        String skyVal = instance.getProperty("sky");
        if (skyVal != null) {
            this.retroiris$sky = ShaderPropertiesToggles.parseBoolValue("sky", skyVal, true);
        }
        String starsVal = instance.getProperty("stars");
        if (starsVal != null) {
            this.retroiris$stars = ShaderPropertiesToggles.parseBoolValue("stars", starsVal, true);
        }
        String weatherVal = instance.getProperty("weather");
        if (weatherVal != null) {
            this.retroiris$weather = ShaderPropertiesToggles.parseBoolValue("weather", weatherVal, true);
        }
        String weatherParticlesVal = instance.getProperty("weatherParticles");
        if (weatherParticlesVal != null) {
            this.retroiris$weatherParticles = ShaderPropertiesToggles.parseBoolValue("weatherParticles", weatherParticlesVal, true);
        }
        original.call(instance, action);
    }

    @Override
    public boolean retroiris$isSkyEnabled() {
        return this.retroiris$sky;
    }

    @Override
    public boolean retroiris$areStarsEnabled() {
        return this.retroiris$stars;
    }

    @Override
    public boolean retroiris$isWeatherEnabled() {
        return this.retroiris$weather;
    }

    @Override
    public boolean retroiris$areWeatherParticlesEnabled() {
        return this.retroiris$weatherParticles;
    }
}
