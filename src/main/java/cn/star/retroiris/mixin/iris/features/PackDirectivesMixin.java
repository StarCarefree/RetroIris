package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.ShaderPropertiesToggles;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.shaderpack.properties.ShaderProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(PackDirectives.class)
public class PackDirectivesMixin implements ShaderPropertiesToggles {
    @Unique
    private boolean retroiris$sky = true;

    @Unique
    private boolean retroiris$stars = true;

    @Unique
    private boolean retroiris$weather = true;

    @Unique
    private boolean retroiris$weatherParticles = true;

    @Inject(
            method = "<init>(Ljava/util/Set;Lnet/irisshaders/iris/shaderpack/properties/ShaderProperties;)V",
            at = @At("TAIL"),
            remap = false
    )
    private void retroiris$copySkyAndWeatherToggles(Set<Integer> supportedRenderTargets, ShaderProperties properties, CallbackInfo ci) {
        if (properties instanceof ShaderPropertiesToggles toggles) {
            this.retroiris$sky = toggles.retroiris$isSkyEnabled();
            this.retroiris$stars = toggles.retroiris$areStarsEnabled();
            this.retroiris$weather = toggles.retroiris$isWeatherEnabled();
            this.retroiris$weatherParticles = toggles.retroiris$areWeatherParticlesEnabled();
        }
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
