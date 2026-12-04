package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import me.jellysquid.mods.sodium.client.util.collections.WriteQueue;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OcclusionCuller.class)
public abstract class OcclusionCullerAboveWorldMixin {
    @Shadow(remap = false)
    @Final
    private Level world;

    @Shadow(remap = false)
    private RenderSection getRenderSection(int x, int y, int z) {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private void tryVisitNode(WriteQueue<RenderSection> queue, int x, int y, int z,
                              int incomingDirections, int frame, Viewport viewport) {
        throw new AssertionError();
    }

    @Inject(
            method = "initOutsideWorldHeight(Lme/jellysquid/mods/sodium/client/util/collections/WriteQueue;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;FIII)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$seedMissedAboveWorldColumns(
            WriteQueue<RenderSection> queue,
            Viewport viewport,
            float searchDistance,
            int frame,
            int y,
            int incomingDirections,
            CallbackInfo ci
    ) {
        if (!RetroIrisConfig.Sodium.ABOVE_WORLD_OCCLUSION_FIX.get()) {
            return;
        }

        SectionPos cameraChunk = viewport.getChunkCoord();
        int cx = cameraChunk.getX();
        int cz = cameraChunk.getZ();
        int floorRadius = Mth.floor(searchDistance / 16.0f);
        int outerRadius = Mth.ceil(searchDistance / 16.0f) + 1;

        // 补齐因 Mth.floor 截断和相机区块内偏移漏掉的外环种子
        for (int r = floorRadius + 1; r <= outerRadius; r++) {
            for (int dz = -r; dz <= r; dz++) {
                this.tryVisitNode(queue, cx - r, y, cz + dz, incomingDirections, frame, viewport);
                this.tryVisitNode(queue, cx + r, y, cz + dz, incomingDirections, frame, viewport);
            }
            for (int dx = -r + 1; dx <= r - 1; dx++) {
                this.tryVisitNode(queue, cx + dx, y, cz - r, incomingDirections, frame, viewport);
                this.tryVisitNode(queue, cx + dx, y, cz + r, incomingDirections, frame, viewport);
            }
        }

        // 相机在建筑上限之上俯视时，顶层 Section 可能刚好落在视锥上方外缘，需向下探测该列第一个可见 Section
        int maxSection = this.world.getMaxSection();
        if (y != maxSection - 1 || cameraChunk.getY() < maxSection) {
            return;
        }

        int minSection = this.world.getMinSection();
        int minBlockY = SectionPos.sectionToBlockCoord(minSection);
        int maxBlockY = SectionPos.sectionToBlockCoord(maxSection);
        float columnCenterY = (minBlockY + maxBlockY) * 0.5f;
        float columnHalfHeight = (maxBlockY - minBlockY) * 0.5f + 1.0f;

        for (int dx = -outerRadius; dx <= outerRadius; dx++) {
            int sx = cx + dx;
            int centerX = SectionPos.sectionToBlockCoord(sx, 8);
            for (int dz = -outerRadius; dz <= outerRadius; dz++) {
                int sz = cz + dz;
                RenderSection top = this.getRenderSection(sx, y, sz);
                if (top != null && top.getLastVisibleFrame() == frame) {
                    continue;
                }
                int centerZ = SectionPos.sectionToBlockCoord(sz, 8);
                if (!viewport.isBoxVisible(centerX, (int) columnCenterY, centerZ, 8.5f, columnHalfHeight, 8.5f)) {
                    continue;
                }
                this.retroiris$seedFirstVisibleBelow(queue, viewport, frame, sx, y - 1, minSection, sz, incomingDirections);
            }
        }
    }

    @Unique
    private void retroiris$seedFirstVisibleBelow(
            WriteQueue<RenderSection> queue,
            Viewport viewport,
            int frame,
            int sx,
            int startY,
            int minSection,
            int sz,
            int incomingDirections
    ) {
        for (int sy = startY; sy >= minSection; sy--) {
            RenderSection section = this.getRenderSection(sx, sy, sz);
            if (section == null) {
                continue;
            }
            if (section.getLastVisibleFrame() == frame) {
                return;
            }
            if (OcclusionCuller.isWithinFrustum(viewport, section)) {
                this.tryVisitNode(queue, sx, sy, sz, incomingDirections, frame, viewport);
                return;
            }
        }
    }
}
