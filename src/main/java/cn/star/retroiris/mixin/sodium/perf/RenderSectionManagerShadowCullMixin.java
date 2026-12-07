package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.iris.perf.ShadowFrustumClassifier;
import cn.star.retroiris.sodium.perf.ShadowRegionMaskAccess;
import cn.star.retroiris.sodium.perf.ShadowRegionMaskVersion;
import cn.star.retroiris.sodium.upload.IrisShadowStateBridge;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import me.jellysquid.mods.sodium.client.render.viewport.CameraTransform;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import org.embeddedt.embeddium.api.render.chunk.RenderSectionDistanceFilter;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.Map;

@Mixin(value = RenderSectionManager.class, priority = 1100)
public abstract class RenderSectionManagerShadowCullMixin {
    @Unique
    private static final float RETROIRIS_SECTION_PAD = 1.125f;

    @Unique
    private static final long[] RETROIRIS_OCTANT_MASKS = {
            0x0000333300003333L,
            0x0000CCCC0000CCCCL,
            0x3333000033330000L,
            0xCCCC0000CCCC0000L
    };

    @Shadow(remap = false)
    @Final
    private RenderRegionManager regions;

    @Unique
    private final ShadowFrustumClassifier retroiris$shadowFrustum = new ShadowFrustumClassifier();

    @Unique
    private boolean retroiris$preserveRebuildListsThisCall;

    @Unique
    private static RenderSectionDistanceFilter retroiris$cachedDistanceFilter;

    @Unique
    private final ShadowFrustumClassifier.Snapshot retroiris$cachedShadowFrustum = new ShadowFrustumClassifier.Snapshot();
    @Unique
    private boolean retroiris$shadowCacheValid;
    @Unique
    private int retroiris$cachedCamIntX;
    @Unique
    private int retroiris$cachedCamIntY;
    @Unique
    private int retroiris$cachedCamIntZ;
    @Unique
    private int retroiris$cachedCamFracXBits;
    @Unique
    private int retroiris$cachedCamFracYBits;
    @Unique
    private int retroiris$cachedCamFracZBits;
    @Unique
    private int retroiris$cachedSearchDistBits;
    @Unique
    private RenderSectionDistanceFilter retroiris$cachedDistFilterRef;
    @Unique
    private int retroiris$cachedRegionCount;
    @Unique
    private long retroiris$cachedMaskVersion;
    @Unique
    private final IdentityHashMap<RenderRegion, ChunkRenderList> retroiris$shadowListPool = new IdentityHashMap<>();
    @Unique
    private final ObjectArrayList<ChunkRenderList> retroiris$cachedShadowRenderLists = new ObjectArrayList<>();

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
    private boolean retroiris$guardShadowRebuildListsWrite(RenderSectionManager instance, Map<?, ?> value) {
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
        // Oculus 阴影阶段在 createTerrainRenderList 返回后即取消 update()，不覆盖主阶段 rebuildLists
        this.retroiris$preserveRebuildListsThisCall = true;

        ShadowFrustumClassifier classifier = this.retroiris$shadowFrustum;
        classifier.prepare(((ViewportFrustumAccessor) (Object) viewport).retroiris$getFrustum());
        if (classifier.isCullEverything()) {
            return;
        }

        RenderSectionDistanceFilter distanceFilter = retroiris$getDistanceFilter();
        boolean isDefaultDistFilter = (distanceFilter == RenderSectionDistanceFilter.DEFAULT);
        float searchDistSq = searchDistance * searchDistance;
        ObjectArrayList<ChunkRenderList> sortedRenderLists = visitor instanceof VisibleChunkCollectorListsAccessor lists
                ? lists.retroiris$getSortedRenderLists()
                : null;

        Long2ReferenceOpenHashMap<RenderRegion> regionMap = ((RenderRegionManagerAccessor) this.regions).retroiris$getRegions();
        CameraTransform transform = viewport.getTransform();
        float fracX = transform.fracX;
        float fracY = transform.fracY;
        float fracZ = transform.fracZ;
        float regionBoundDist = searchDistance + 16.0f;

        boolean canCache = sortedRenderLists != null && classifier.canCacheExactKey();
        int fracXBits = Float.floatToRawIntBits(fracX);
        int fracYBits = Float.floatToRawIntBits(fracY);
        int fracZBits = Float.floatToRawIntBits(fracZ);
        int searchDistBits = Float.floatToRawIntBits(searchDistance);
        int regionCount = regionMap.size();
        long maskVersion = ShadowRegionMaskVersion.get();

        if (canCache
                && this.retroiris$shadowCacheValid
                && this.retroiris$cachedCamIntX == transform.intX
                && this.retroiris$cachedCamIntY == transform.intY
                && this.retroiris$cachedCamIntZ == transform.intZ
                && this.retroiris$cachedCamFracXBits == fracXBits
                && this.retroiris$cachedCamFracYBits == fracYBits
                && this.retroiris$cachedCamFracZBits == fracZBits
                && this.retroiris$cachedSearchDistBits == searchDistBits
                && this.retroiris$cachedDistFilterRef == distanceFilter
                && this.retroiris$cachedRegionCount == regionCount
                && this.retroiris$cachedMaskVersion == maskVersion
                && classifier.matchesSnapshot(this.retroiris$cachedShadowFrustum)) {
            sortedRenderLists.addAll(this.retroiris$cachedShadowRenderLists);
            return;
        }

        for (RenderRegion region : regionMap.values()) {
            if (region == null || region.isEmpty()) {
                continue;
            }
            ShadowRegionMaskAccess maskAccess = (ShadowRegionMaskAccess) region;
            if (!maskAccess.retroiris$hasAnyNonEmptySection()) {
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

            float regBaseX = dxMin - fracX;
            float regBaseY = dyMin - fracY;
            float regBaseZ = dzMin - fracZ;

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

            boolean regionFullyInDist = false;
            if (isDefaultDistFilter) {
                float farX = Math.max(Math.abs(regBaseX), Math.abs(regBaseX + 128.0f));
                float farY = Math.max(Math.abs(regBaseY), Math.abs(regBaseY + 64.0f));
                float farZ = Math.max(Math.abs(regBaseZ), Math.abs(regBaseZ + 128.0f));
                regionFullyInDist = (farX * farX + farZ * farZ < searchDistSq) && (farY < searchDistance);
            }

            long m0 = maskAccess.retroiris$getNonEmptyMask0();
            long m1 = maskAccess.retroiris$getNonEmptyMask1();
            long m2 = maskAccess.retroiris$getNonEmptyMask2();
            long m3 = maskAccess.retroiris$getNonEmptyMask3();
            RenderSection[] sections = ((RenderRegionSectionsAccessor) region).retroiris$getSections();
            // 池化阴影 ChunkRenderList 与主画面 region.getRenderList() 隔离，防止相互踩踏及每帧分配
            ChunkRenderList renderList = canCache
                    ? this.retroiris$shadowListPool.computeIfAbsent(region, ChunkRenderList::new)
                    : region.getRenderList();
            boolean listInitialized = false;

            if (regionClass == ShadowFrustumClassifier.INSIDE) {
                if (regionFullyInDist && sortedRenderLists != null) {
                    if (m0 != 0L) {
                        listInitialized = retroiris$emitWordUnchecked(m0, 0, sections, renderList, sortedRenderLists, listInitialized, frame);
                    }
                    if (m1 != 0L) {
                        listInitialized = retroiris$emitWordUnchecked(m1, 64, sections, renderList, sortedRenderLists, listInitialized, frame);
                    }
                    if (m2 != 0L) {
                        listInitialized = retroiris$emitWordUnchecked(m2, 128, sections, renderList, sortedRenderLists, listInitialized, frame);
                    }
                    if (m3 != 0L) {
                        retroiris$emitWordUnchecked(m3, 192, sections, renderList, sortedRenderLists, listInitialized, frame);
                    }
                } else {
                    if (m0 != 0L) {
                        listInitialized = retroiris$emitWord(m0, 0, sections, renderList, sortedRenderLists, visitor, listInitialized, frame, dxMin, dyMin, dzMin, fracX, fracY, fracZ, regBaseX, regBaseY, regBaseZ, searchDistance, searchDistSq, regionFullyInDist, isDefaultDistFilter, distanceFilter, classifier, false);
                    }
                    if (m1 != 0L) {
                        listInitialized = retroiris$emitWord(m1, 64, sections, renderList, sortedRenderLists, visitor, listInitialized, frame, dxMin, dyMin, dzMin, fracX, fracY, fracZ, regBaseX, regBaseY, regBaseZ, searchDistance, searchDistSq, regionFullyInDist, isDefaultDistFilter, distanceFilter, classifier, false);
                    }
                    if (m2 != 0L) {
                        listInitialized = retroiris$emitWord(m2, 128, sections, renderList, sortedRenderLists, visitor, listInitialized, frame, dxMin, dyMin, dzMin, fracX, fracY, fracZ, regBaseX, regBaseY, regBaseZ, searchDistance, searchDistSq, regionFullyInDist, isDefaultDistFilter, distanceFilter, classifier, false);
                    }
                    if (m3 != 0L) {
                        retroiris$emitWord(m3, 192, sections, renderList, sortedRenderLists, visitor, listInitialized, frame, dxMin, dyMin, dzMin, fracX, fracY, fracZ, regBaseX, regBaseY, regBaseZ, searchDistance, searchDistSq, regionFullyInDist, isDefaultDistFilter, distanceFilter, classifier, false);
                    }
                }
                continue;
            }

            // 区域跨边界时按 4x2x4 八分体细分，并先用位掩码直接跳过全空八分体
            for (int halfX = 0; halfX < 2; halfX++) {
                long wordA = halfX == 0 ? m0 : m2;
                long wordB = halfX == 0 ? m1 : m3;
                if ((wordA | wordB) == 0L) {
                    continue;
                }
                int offsetA = halfX << 7;
                int offsetB = offsetA | 64;
                float octBaseX = regBaseX + (halfX << 6);

                for (int q = 0; q < 4; q++) {
                    long octMask = RETROIRIS_OCTANT_MASKS[q];
                    long a = wordA & octMask;
                    long b = wordB & octMask;
                    if ((a | b) == 0L) {
                        continue;
                    }

                    int oz = (q & 2) << 1;
                    int oy = (q & 1) << 1;
                    float octBaseZ = regBaseZ + (oz << 4);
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

                    boolean checkSecFrustum = (octClass == ShadowFrustumClassifier.INTERSECT);
                    if (!checkSecFrustum && regionFullyInDist && sortedRenderLists != null) {
                        if (a != 0L) {
                            listInitialized = retroiris$emitWordUnchecked(a, offsetA, sections, renderList, sortedRenderLists, listInitialized, frame);
                        }
                        if (b != 0L) {
                            listInitialized = retroiris$emitWordUnchecked(b, offsetB, sections, renderList, sortedRenderLists, listInitialized, frame);
                        }
                    } else {
                        if (a != 0L) {
                            listInitialized = retroiris$emitWord(a, offsetA, sections, renderList, sortedRenderLists, visitor, listInitialized, frame, dxMin, dyMin, dzMin, fracX, fracY, fracZ, regBaseX, regBaseY, regBaseZ, searchDistance, searchDistSq, regionFullyInDist, isDefaultDistFilter, distanceFilter, classifier, checkSecFrustum);
                        }
                        if (b != 0L) {
                            listInitialized = retroiris$emitWord(b, offsetB, sections, renderList, sortedRenderLists, visitor, listInitialized, frame, dxMin, dyMin, dzMin, fracX, fracY, fracZ, regBaseX, regBaseY, regBaseZ, searchDistance, searchDistSq, regionFullyInDist, isDefaultDistFilter, distanceFilter, classifier, checkSecFrustum);
                        }
                    }
                }
            }
        }

        if (canCache) {
            this.retroiris$cachedShadowRenderLists.clear();
            this.retroiris$cachedShadowRenderLists.addAll(sortedRenderLists);
            this.retroiris$cachedCamIntX = transform.intX;
            this.retroiris$cachedCamIntY = transform.intY;
            this.retroiris$cachedCamIntZ = transform.intZ;
            this.retroiris$cachedCamFracXBits = fracXBits;
            this.retroiris$cachedCamFracYBits = fracYBits;
            this.retroiris$cachedCamFracZBits = fracZBits;
            this.retroiris$cachedSearchDistBits = searchDistBits;
            this.retroiris$cachedDistFilterRef = distanceFilter;
            this.retroiris$cachedRegionCount = regionCount;
            this.retroiris$cachedMaskVersion = maskVersion;
            classifier.copyToSnapshot(this.retroiris$cachedShadowFrustum);
            this.retroiris$shadowCacheValid = true;
            if (this.retroiris$shadowListPool.size() > regionCount + 32) {
                this.retroiris$shadowListPool.keySet().removeIf(r -> r == null || r.isEmpty());
            }
        } else {
            this.retroiris$shadowCacheValid = false;
        }
    }

    @Inject(method = "destroy()V", at = @At("HEAD"), remap = false)
    private void retroiris$clearShadowListCacheOnDestroy(CallbackInfo ci) {
        this.retroiris$shadowCacheValid = false;
        this.retroiris$cachedShadowRenderLists.clear();
        this.retroiris$shadowListPool.clear();
    }

    @Unique
    private static boolean retroiris$emitWordUnchecked(
            long bits,
            int wordOffset,
            RenderSection[] sections,
            ChunkRenderList renderList,
            ObjectArrayList<ChunkRenderList> sortedRenderLists,
            boolean listInitialized,
            int frame
    ) {
        while (bits != 0L) {
            int bit = Long.numberOfTrailingZeros(bits);
            bits &= bits - 1L;
            RenderSection section = sections[wordOffset + bit];
            if (section == null) {
                continue;
            }
            section.setLastVisibleFrame(frame);
            if (!listInitialized) {
                renderList.reset(frame);
                sortedRenderLists.add(renderList);
                listInitialized = true;
            }
            if (section.getFlags() != 0) {
                renderList.add(section);
            }
        }
        return listInitialized;
    }

    @Unique
    private static boolean retroiris$emitWord(
            long bits,
            int wordOffset,
            RenderSection[] sections,
            ChunkRenderList renderList,
            ObjectArrayList<ChunkRenderList> sortedRenderLists,
            OcclusionCuller.Visitor visitor,
            boolean listInitialized,
            int frame,
            int dxMin,
            int dyMin,
            int dzMin,
            float fracX,
            float fracY,
            float fracZ,
            float regBaseX,
            float regBaseY,
            float regBaseZ,
            float searchDistance,
            float searchDistSq,
            boolean regionFullyInDist,
            boolean isDefaultDistFilter,
            RenderSectionDistanceFilter distanceFilter,
            ShadowFrustumClassifier classifier,
            boolean checkSectionFrustum
    ) {
        boolean hasSortedLists = (sortedRenderLists != null);
        while (bits != 0L) {
            int bit = Long.numberOfTrailingZeros(bits);
            bits &= bits - 1L;
            int idx = wordOffset + bit;

            int lx = idx >>> 5;
            int lz = (idx >>> 2) & 7;
            int ly = idx & 3;

            if (!regionFullyInDist) {
                int secDxMin = dxMin + (lx << 4);
                int secDyMin = dyMin + (ly << 4);
                int secDzMin = dzMin + (lz << 4);
                float sx = retroiris$nearestToZero(secDxMin, secDxMin + 16) - fracX;
                float sy = retroiris$nearestToZero(secDyMin, secDyMin + 16) - fracY;
                float sz = retroiris$nearestToZero(secDzMin, secDzMin + 16) - fracZ;
                if (isDefaultDistFilter) {
                    if ((sx * sx + sz * sz >= searchDistSq) || Math.abs(sy) >= searchDistance) {
                        continue;
                    }
                } else if (!distanceFilter.isWithinDistance(sx, sy, sz, searchDistance)) {
                    continue;
                }
            }

            if (checkSectionFrustum) {
                float secBaseX = regBaseX + (lx << 4);
                float secBaseY = regBaseY + (ly << 4);
                float secBaseZ = regBaseZ + (lz << 4);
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

            RenderSection section = sections[idx];
            if (section == null) {
                continue;
            }
            section.setLastVisibleFrame(frame);
            if (hasSortedLists) {
                if (!listInitialized) {
                    renderList.reset(frame);
                    sortedRenderLists.add(renderList);
                    listInitialized = true;
                }
                if (section.getFlags() != 0) {
                    renderList.add(section);
                }
            } else {
                visitor.visit(section, true);
            }
        }
        return listInitialized;
    }

    @Unique
    private static RenderSectionDistanceFilter retroiris$getDistanceFilter() {
        RenderSectionDistanceFilter filter = retroiris$cachedDistanceFilter;
        if (filter != null) {
            return filter;
        }
        // DistanceFilterHolder 为 Embeddium 包私有内部类且 INSTANCE 仅在 clinit 初始化一次，反射读取一次并缓存以避免跨包 static Accessor 触发 IllegalAccessError
        try {
            Class<?> holder = Class.forName(
                    "me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller$DistanceFilterHolder");
            Field field = holder.getDeclaredField("INSTANCE");
            field.setAccessible(true);
            filter = (RenderSectionDistanceFilter) field.get(null);
        } catch (Throwable ignored) {
            filter = null;
        }
        if (filter == null) {
            filter = RenderSectionDistanceFilter.DEFAULT;
        }
        retroiris$cachedDistanceFilter = filter;
        return filter;
    }

    @Unique
    private static int retroiris$nearestToZero(int min, int max) {
        if (min > 0) {
            return min;
        }
        return max < 0 ? max : 0;
    }
}
