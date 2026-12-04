package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.ShaderPropertiesToggles;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererSkyWeatherMixin {
    @WrapWithCondition(
            method = "renderSky",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderEndSky(Lcom/mojang/blaze3d/vertex/PoseStack;)V")
    )
    private boolean retroiris$renderEndSkyIfEnabled(LevelRenderer instance, PoseStack poseStack) {
        return ShaderPropertiesToggles.isSkyEnabled();
    }

    @WrapWithCondition(
            method = "renderSky",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V", ordinal = 0)
    )
    private boolean retroiris$renderSkyBufferIfEnabled(VertexBuffer instance, Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        return ShaderPropertiesToggles.isSkyEnabled();
    }

    @WrapWithCondition(
            method = "renderSky",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V", ordinal = 1)
    )
    private boolean retroiris$renderStarBufferIfEnabled(VertexBuffer instance, Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        return ShaderPropertiesToggles.areStarsEnabled();
    }

    @WrapWithCondition(
            method = "renderSky",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexBuffer;drawWithShader(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lnet/minecraft/client/renderer/ShaderInstance;)V", ordinal = 2)
    )
    private boolean retroiris$renderDarkSkyBufferIfEnabled(VertexBuffer instance, Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        return ShaderPropertiesToggles.isSkyEnabled();
    }

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true)
    private void retroiris$cancelWeatherIfDisabled(LightTexture lightTexture, float partialTick, double camX, double camY, double camZ, CallbackInfo ci) {
        if (!ShaderPropertiesToggles.isWeatherEnabled()) {
            ci.cancel();
        }
    }

    @Inject(method = "tickRain", at = @At("HEAD"), cancellable = true)
    private void retroiris$cancelWeatherParticlesIfDisabled(Camera camera, CallbackInfo ci) {
        if (!ShaderPropertiesToggles.areWeatherParticlesEnabled()) {
            ci.cancel();
        }
    }
}
