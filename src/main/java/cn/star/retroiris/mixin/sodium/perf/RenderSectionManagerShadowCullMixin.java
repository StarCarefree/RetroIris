package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.ShadowFrustumClassifier;
import cn.star.retroiris.sodium.perf.ShadowCollectorControl;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import me.jellysquid.mods.sodium.client.render.chunk.ChunkUpdateType;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Map;

@Mixin(value = RenderSectionManager.class, priority = 1100)
public abstract class RenderSectionManagerShadowCullMixin {
    @Unique
    private static final float RETROIRIS_SECTION_PAD = 1.125f;

    @Unique
    private static final int RETROIRIS_SHADOW_IDLE_REBUILD_CAP = 16;

    @Unique
    private static final ChunkUpdateType[] RETROIRIS_UPDATE_TYPES = ChunkUpdateType.values();

    @Shadow(remap = false)
    @Final
    private RenderRegionManager regions;

    @Shadow(remap = false)
    private Map<ChunkUpdateType, ArrayDeque<RenderSection>> rebuildLists;

    @Unique
    private final ShadowFrustumClassifier retroiris$shadowFrustum = new ShadowFrustumClassifier();

    @Unique
    private boolean retroiris$preserveRebuildListsThisCall;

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
        this.retroiris$preserveRebuildListsThisCall = false;
        if (useOcclusionCulling
                || !RetroIrisConfig.Sodium.SHADOW_PASS_FAST_CULLING.get()
                || !CompatGuard.isIrisPresent()
                || !IrisShadowStateBridge.isShadowPassActive()) {
            return true;
        }
        this.retroiris$findVisibleShadowRegions(visitor, viewport, searchDistance, frame);
        return false;
    }

    @WrapWithCondition(
            method = "createTerrainRenderList(Lnet/minecraft/client/Camera;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;IZ)V",
            at = @At(
                    value = "FIELD",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/RenderSectionManager;rebuildLists:Ljava/util/Map;",
                    opcode = Opcodes.PUTFIELD
            ),
            remap = false
    )
    private boolean retroiris$guardShadowRebuildListsWrite(
            RenderSectionManager instance,
            Map<ChunkUpdateType, ArrayDeque<RenderSection>> value
    ) {
        boolean preserve = this.retroiris$preserveRebuildListsThisCall;
        this.retroiris$preserveRebuildListsThisCall = false;
        return !preserve;
    }

    @Unique
    private void retroiris$findVisibleShadowRegions(
            OcclusionCuller.Visitor visitor,
            Viewport viewport,
            float searchDistance,
            int frame
    ) {
        ShadowCollectorControl ctrl = visitor instanceof ShadowCollectorControl c ? c : null;
        if (ctrl != null) {
            int rebuildBudget = this.retroiris$isRebuildListsEmpty() ? RETROIRIS_SHADOW_IDLE_REBUILD_CAP : 0;
            ctrl.retroiris$configureShadowMode(rebuildBudget);
        }

        ShadowFrustumClassifier classifier = this.retroiris$shadowFrustum;
        classifier.prepare(((ViewportFrustumAccessor) (Object) viewport).retroiris$getFrustum());
        if (classifier.isCullEverything()) {
            this.retroiris$preserveRebuildListsThisCall = true;
            return;
        }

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

            float regBaseX = dxMin - transform.fracX;
            float regBaseY = dyMin - transform.fracY;
            float regBaseZ = dzMin - transform.fracZ;

            int regionClass = classifier.classifyBox(
                    regBaseX - RETROIRIS_SECTION_PAD,
                    regBaseY - RETROIRIS_SECTION_PAD,
                    regBaseZ - RETROIRIS_SECTION_PAD,
                    regBaseX + 128.0f + RETROIRIS_SECTION_PAD,
                    regBaseY + 64.0f + RETROIRIS_SECTION_PAD,
                    regBaseZ + 128.0f + RETROIRIS_SECTION_PAD
            );
            if (regionClass == ShadowFrustumClassifier.OUTSIDE) {
                continue;
            }

            RenderSection[] sections = ((RenderRegionSectionsAccessor) region).retroiris$getSections();
            boolean allowEmptyPending = ctrl != null && ctrl.retroiris$getRemainingShadowRebuildBudget() > 0;

            if (regionClass == ShadowFrustumClassifier.INSIDE) {
                for (int i = 0; i < sections.length; i++) {
                    RenderSection section = sections[i];
                    if (section == null) {
                        continue;
                    }
                    if (section.getFlags() == 0
                            && (!allowEmptyPending || section.getPendingUpdate() == null || section.getBuildCancellationToken() != null)) {
                        continue;
                    }
                    if (OcclusionCullerInvoker.retroiris$isWithinRenderDistance(transform, section, searchDistance)) {
                        section.setLastVisibleFrame(frame);
                        visitor.visit(section, true);
                        if (allowEmptyPending && ctrl.retroiris$getRemainingShadowRebuildBudget() <= 0) {
                            allowEmptyPending = false;
                        }
                    }
                }
                continue;
            }

            // 区域跨边界时按 4x2x4 八分体细分，避免对完全在内部或外部的子块逐个执行 13 平面测试
            for (int ox = 0; ox < 8; ox += 4) {
                float octBaseX = regBaseX + (ox << 4);
                for (int oz = 0; oz < 8; oz += 4) {
                    float octBaseZ = regBaseZ + (oz << 4);
                    for (int oy = 0; oy < 4; oy += 2) {
                        float octBaseY = regBaseY + (oy << 4);
                        int octClass = classifier.classifyBox(
                                octBaseX - RETROIRIS_SECTION_PAD,
                                octBaseY - RETROIRIS_SECTION_PAD,
                                octBaseZ - RETROIRIS_SECTION_PAD,
                                octBaseX + 64.0f + RETROIRIS_SECTION_PAD,
                                octBaseY + 32.0f + RETROIRIS_SECTION_PAD,
                                octBaseZ + 64.0f + RETROIRIS_SECTION_PAD
                        );
                        if (octClass == ShadowFrustumClassifier.OUTSIDE) {
                            continue;
                        }

                        boolean checkSectionFrustum = (octClass == ShadowFrustumClassifier.INTERSECT);
                        for (int lx = ox; lx < ox + 4; lx++) {
                            float secBaseX = regBaseX + (lx << 4);
                            for (int lz = oz; lz < oz + 4; lz++) {
                                float secBaseZ = regBaseZ + (lz << 4);
                                int baseIdx = (lx << 5) | (lz << 2);
                                for (int ly = oy; ly < oy + 2; ly++) {
                                    RenderSection section = sections[baseIdx | ly];
                                    if (section == null) {
                                        continue;
                                    }
                                    if (section.getFlags() == 0
                                            && (!allowEmptyPending || section.getPendingUpdate() == null || section.getBuildCancellationToken() != null)) {
                                        continue;
                                    }
                                    if (!OcclusionCullerInvoker.retroiris$isWithinRenderDistance(transform, section, searchDistance)) {
                                        continue;
                                    }
                                    if (checkSectionFrustum) {
                                        float secBaseY = regBaseY + (ly << 4);
                                        if (!classifier.testBox(
                                                secBaseX - RETROIRIS_SECTION_PAD,
                                                secBaseY - RETROIRIS_SECTION_PAD,
                                                secBaseZ - RETROIRIS_SECTION_PAD,
                                                secBaseX + 16.0f + RETROIRIS_SECTION_PAD,
                                                secBaseY + 16.0f + RETROIRIS_SECTION_PAD,
                                                secBaseZ + 16.0f + RETROIRIS_SECTION_PAD
                                        )) {
                                            continue;
                                        }
                                    }
                                    section.setLastVisibleFrame(frame);
                                    visitor.visit(section, true);
                                    if (allowEmptyPending && ctrl.retroiris$getRemainingShadowRebuildBudget() <= 0) {
                                        allowEmptyPending = false;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        this.retroiris$preserveRebuildListsThisCall = (ctrl == null) || !ctrl.retroiris$hasShadowRebuildsQueued();
    }

    @Unique
    private boolean retroiris$isRebuildListsEmpty() {
        Map<ChunkUpdateType, ArrayDeque<RenderSection>> lists = this.rebuildLists;
        if (lists == null || lists.isEmpty()) {
            return true;
        }
        for (int i = 0; i < RETROIRIS_UPDATE_TYPES.length; i++) {
            ArrayDeque<RenderSection> queue = lists.get(RETROIRIS_UPDATE_TYPES[i]);
            if (queue != null && !queue.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Unique
    private static int retroiris$nearestToZero(int min, int max) {
        if (min > 0) {
            return min;
        }
        return max < 0 ? max : 0;
    }
}
