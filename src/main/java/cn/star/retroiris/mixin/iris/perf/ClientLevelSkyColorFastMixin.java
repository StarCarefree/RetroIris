package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.FastBiomeColorSampler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.CubicSampler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public abstract class ClientLevelSkyColorFastMixin {
    @WrapOperation(
            method = "getSkyColor(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/CubicSampler;gaussianSampleVec3(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/util/CubicSampler$Vec3Fetcher;)Lnet/minecraft/world/phys/Vec3;"
            ),
            require = 0
    )
    private Vec3 retroiris$fastSkyColorSample(
            Vec3 samplePos,
            CubicSampler.Vec3Fetcher fetcher,
            Operation<Vec3> original
    ) {
        if (!RetroIrisConfig.IrisPerf.FAST_BIOME_SKY_FOG_SAMPLER.get()) {
            return original.call(samplePos, fetcher);
        }
        return FastBiomeColorSampler.sampleSkyColor(samplePos, ((ClientLevel) (Object) this).getBiomeManager());
    }
}
