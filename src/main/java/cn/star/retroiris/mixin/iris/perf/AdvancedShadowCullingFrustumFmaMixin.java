package cn.star.retroiris.mixin.iris.perf;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import net.irisshaders.iris.shadows.frustum.advanced.AdvancedShadowCullingFrustum;
import org.joml.Math;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.management.ManagementFactory;

@Mixin(AdvancedShadowCullingFrustum.class)
public class AdvancedShadowCullingFrustumFmaMixin {
    @Unique
    private static volatile boolean retroiris$fmaInitialized;

    @Shadow(remap = false)
    @Final
    private Vector4f[] planes;

    @Shadow(remap = false)
    private int planeCount;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void retroiris$enableJomlFmaIfSupported(CallbackInfo ci) {
        if (retroiris$fmaInitialized) {
            return;
        }
        retroiris$fmaInitialized = true;
        if (System.getProperty("joml.useMathFma") != null) {
            return;
        }
        try {
            HotSpotDiagnosticMXBean mxBean = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
            if (mxBean != null) {
                VMOption option = mxBean.getVMOption("UseFMA");
                if (option != null && "true".equalsIgnoreCase(option.getValue())) {
                    System.setProperty("joml.useMathFma", "true");
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "checkCornerVisibilityBool", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$checkCornerVisibilityBoolFma(
            float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
            CallbackInfoReturnable<Boolean> cir
    ) {
        for (int i = 0; i < this.planeCount; i++) {
            Vector4f plane = this.planes[i];
            float px = plane.x < 0.0F ? minX : maxX;
            float py = plane.y < 0.0F ? minY : maxY;
            float pz = plane.z < 0.0F ? minZ : maxZ;
            if (Math.fma(plane.x, px, Math.fma(plane.y, py, plane.z * pz)) < -plane.w) {
                cir.setReturnValue(false);
                return;
            }
        }
        cir.setReturnValue(true);
    }
}
