package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.FastBiomeColorSampler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.CubicSampler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
public abstract class FogRendererFastMixin {
    @WrapOperation(
            method = "setupColor(Lnet/minecraft/client/Camera;FLnet/minecraft/client/multiplayer/ClientLevel;IF)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/CubicSampler;gaussianSampleVec3(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/util/CubicSampler$Vec3Fetcher;)Lnet/minecraft/world/phys/Vec3;"
            ),
            require = 0
    )
    private static Vec3 retroiris$fastFogColorSample(
            Vec3 samplePos,
            CubicSampler.Vec3Fetcher fetcher,
            Operation<Vec3> original,
            @Local(argsOnly = true) ClientLevel level,
            @Local(argsOnly = true, ordinal = 0) float partialTicks
    ) {
        if (!RetroIrisConfig.IrisPerf.FAST_BIOME_SKY_FOG_SAMPLER.get() || level == null) {
            return original.call(samplePos, fetcher);
        }
        return FastBiomeColorSampler.sampleFogColor(samplePos, level, partialTicks);
    }
}
