package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.ShaderPropertiesToggles;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.irisshaders.iris.pathways.HorizonRenderer;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IrisRenderingPipeline.class)
public class IrisRenderingPipelineMixin implements ShaderPropertiesToggles {
    @Unique
    private boolean retroiris$sky = true;

    @Unique
    private boolean retroiris$stars = true;

    @Unique
    private boolean retroiris$weather = true;

    @Unique
    private boolean retroiris$weatherParticles = true;

    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void retroiris$captureSkyAndWeatherToggles(ProgramSet programSet, CallbackInfo ci) {
        if ((Object) programSet.getPackDirectives() instanceof ShaderPropertiesToggles toggles) {
            this.retroiris$sky = toggles.retroiris$isSkyEnabled();
            this.retroiris$stars = toggles.retroiris$areStarsEnabled();
            this.retroiris$weather = toggles.retroiris$isWeatherEnabled();
            this.retroiris$weatherParticles = toggles.retroiris$areWeatherParticlesEnabled();
        }
    }

    @WrapWithCondition(
            method = "beginLevelRendering",
            at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/pathways/HorizonRenderer;renderHorizon(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V"),
            remap = false
    )
    private boolean retroiris$skipHorizonWhenSkyDisabled(HorizonRenderer instance, Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        return this.retroiris$sky;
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
