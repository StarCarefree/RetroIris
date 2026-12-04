package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.perf.FrustumPlanesExtractor;
import me.jellysquid.mods.sodium.client.render.viewport.frustum.SimpleFrustum;
import org.joml.FrustumIntersection;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleFrustum.class)
public abstract class SimpleFrustumUnrollMixin {
    @Unique
    private boolean retroiris$unrolled;
    @Unique
    private float retroiris$nxX, retroiris$nxY, retroiris$nxZ, retroiris$nxW;
    @Unique
    private float retroiris$pxX, retroiris$pxY, retroiris$pxZ, retroiris$pxW;
    @Unique
    private float retroiris$nyX, retroiris$nyY, retroiris$nyZ, retroiris$nyW;
    @Unique
    private float retroiris$pyX, retroiris$pyY, retroiris$pyZ, retroiris$pyW;
    @Unique
    private float retroiris$nzX, retroiris$nzY, retroiris$nzZ, retroiris$nzW;
    @Unique
    private float retroiris$pzX, retroiris$pzY, retroiris$pzZ, retroiris$pzW;

    @Inject(method = "<init>(Lorg/joml/FrustumIntersection;)V", at = @At("RETURN"), remap = false)
    private void retroiris$cachePlanes(FrustumIntersection frustum, CallbackInfo ci) {
        if (!RetroIrisConfig.Sodium.SIMPLE_FRUSTUM_UNROLL.get()) {
            return;
        }
        Vector4f[] planes = FrustumPlanesExtractor.extract(frustum);
        if (planes == null || planes.length < 6) {
            return;
        }
        Vector4f nx = planes[FrustumIntersection.PLANE_NX];
        Vector4f px = planes[FrustumIntersection.PLANE_PX];
        Vector4f ny = planes[FrustumIntersection.PLANE_NY];
        Vector4f py = planes[FrustumIntersection.PLANE_PY];
        Vector4f nz = planes[FrustumIntersection.PLANE_NZ];
        Vector4f pz = planes[FrustumIntersection.PLANE_PZ];

        this.retroiris$nxX = nx.x; this.retroiris$nxY = nx.y; this.retroiris$nxZ = nx.z; this.retroiris$nxW = nx.w;
        this.retroiris$pxX = px.x; this.retroiris$pxY = px.y; this.retroiris$pxZ = px.z; this.retroiris$pxW = px.w;
        this.retroiris$nyX = ny.x; this.retroiris$nyY = ny.y; this.retroiris$nyZ = ny.z; this.retroiris$nyW = ny.w;
        this.retroiris$pyX = py.x; this.retroiris$pyY = py.y; this.retroiris$pyZ = py.z; this.retroiris$pyW = py.w;
        this.retroiris$nzX = nz.x; this.retroiris$nzY = nz.y; this.retroiris$nzZ = nz.z; this.retroiris$nzW = nz.w;
        this.retroiris$pzX = pz.x; this.retroiris$pzY = pz.y; this.retroiris$pzZ = pz.z; this.retroiris$pzW = pz.w;
        this.retroiris$unrolled = true;
    }

    @Inject(method = "testAab(FFFFFF)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$testAabUnrolled(
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!this.retroiris$unrolled || !RetroIrisConfig.Sodium.SIMPLE_FRUSTUM_UNROLL.get()) {
            return;
        }
        boolean visible =
                this.retroiris$nxX * (this.retroiris$nxX < 0 ? minX : maxX)
                        + this.retroiris$nxY * (this.retroiris$nxY < 0 ? minY : maxY)
                        + this.retroiris$nxZ * (this.retroiris$nxZ < 0 ? minZ : maxZ) >= -this.retroiris$nxW
                && this.retroiris$pxX * (this.retroiris$pxX < 0 ? minX : maxX)
                        + this.retroiris$pxY * (this.retroiris$pxY < 0 ? minY : maxY)
                        + this.retroiris$pxZ * (this.retroiris$pxZ < 0 ? minZ : maxZ) >= -this.retroiris$pxW
                && this.retroiris$nyX * (this.retroiris$nyX < 0 ? minX : maxX)
                        + this.retroiris$nyY * (this.retroiris$nyY < 0 ? minY : maxY)
                        + this.retroiris$nyZ * (this.retroiris$nyZ < 0 ? minZ : maxZ) >= -this.retroiris$nyW
                && this.retroiris$pyX * (this.retroiris$pyX < 0 ? minX : maxX)
                        + this.retroiris$pyY * (this.retroiris$pyY < 0 ? minY : maxY)
                        + this.retroiris$pyZ * (this.retroiris$pyZ < 0 ? minZ : maxZ) >= -this.retroiris$pyW
                && this.retroiris$nzX * (this.retroiris$nzX < 0 ? minX : maxX)
                        + this.retroiris$nzY * (this.retroiris$nzY < 0 ? minY : maxY)
                        + this.retroiris$nzZ * (this.retroiris$nzZ < 0 ? minZ : maxZ) >= -this.retroiris$nzW
                && this.retroiris$pzX * (this.retroiris$pzX < 0 ? minX : maxX)
                        + this.retroiris$pzY * (this.retroiris$pzY < 0 ? minY : maxY)
                        + this.retroiris$pzZ * (this.retroiris$pzZ < 0 ? minZ : maxZ) >= -this.retroiris$pzW;
        cir.setReturnValue(visible);
    }
}
