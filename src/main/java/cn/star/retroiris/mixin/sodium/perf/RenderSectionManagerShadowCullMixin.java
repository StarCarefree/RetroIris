package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderSectionManager.class, priority = 1100)
public abstract class RenderSectionManagerShadowCullMixin {
    @Shadow(remap = false)
    @Final
    private RenderRegionManager regions;

    @Inject(method = "checkTranslucencyChange()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void retroiris$skipShadowTranslucencyCheck(CallbackInfo ci) {
        if (RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.get()
                && CompatGuard.isIrisPresent()
                && IrisShadowStateBridge.isShadowPassActive()) {
            ci.cancel();
        }
    }

    @WrapWithCondition(
            method = "createTerrainRenderList(Lnet/minecraft/client/Camera;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;IZ)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/occlusion/OcclusionCuller;findVisible(Lme/jellysquid/mods/sodium/client/render/chunk/occlusion/OcclusionCuller$Visitor;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;FZI)V"
            ),
            remap = false
    )
    private boolean retroiris$fastShadowRegionCull(
            OcclusionCuller culler,
            OcclusionCuller.Visitor visitor,
            Viewport viewport,
            float searchDistance,
            boolean useOcclusionCulling,
            int frame
    ) {
        if (useOcclusionCulling
                || !RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.get()
                || !CompatGuard.isIrisPresent()
                || !IrisShadowStateBridge.isShadowPassActive()) {
            return true;
        }
        this.retroiris$findVisibleShadowRegions(visitor, viewport, searchDistance, frame);
        return false;
    }

    @Unique
    private void retroiris$findVisibleShadowRegions(
            OcclusionCuller.Visitor visitor,
            Viewport viewport,
            float searchDistance,
            int frame
    ) {
        Long2ReferenceOpenHashMap<RenderRegion> regionMap = ((RenderRegionManagerAccessor) this.regions).retroiris$getRegions();
        CameraTransform transform = viewport.getTransform();
        float regionBoundDist = searchDistance + 16.0f;

        for (RenderRegion region : regionMap.values()) {
            if (region == null || region.isEmpty()) {
                continue;
            }
            int dxMin = region.getOriginX() - transform.intX;
            int dyMin = region.getOriginY() - transform.intY;
            int dzMin = region.getOriginZ() - transform.intZ;
            int dx = retroiris$nearestToZero(dxMin, dxMin + (RenderRegion.REGION_WIDTH << 4));
            int dy = retroiris$nearestToZero(dyMin, dyMin + (RenderRegion.REGION_HEIGHT << 4));
            int dz = retroiris$nearestToZero(dzMin, dzMin + (RenderRegion.REGION_LENGTH << 4));
            if (Math.abs(dx) > regionBoundDist || Math.abs(dy) > regionBoundDist || Math.abs(dz) > regionBoundDist) {
                continue;
            }
            if (!viewport.isBoxVisible(region.getCenterX(), region.getCenterY(), region.getCenterZ(), 65.125f, 33.125f, 65.125f)) {
                continue;
            }

            RenderSection[] sections = ((RenderRegionSectionsAccessor) region).retroiris$getSections();
            for (RenderSection section : sections) {
                if (section == null || (section.getFlags() == 0 && section.getPendingUpdate() == null)) {
                    continue;
                }
                if (OcclusionCullerInvoker.retroiris$isWithinRenderDistance(transform, section, searchDistance)
                        && OcclusionCuller.isWithinFrustum(viewport, section)) {
                    section.setLastVisibleFrame(frame);
                    visitor.visit(section, true);
                }
            }
        }
    }

    @Unique
    private static int retroiris$nearestToZero(int min, int max) {
        if (min > 0) {
            return min;
        }
        return max < 0 ? max : 0;
    }
}
