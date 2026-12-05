package cn.star.retroiris.sodium.upload;

import cn.star.retroiris.sodium.upload.estimation.LimitedResourceBudget;
import cn.star.retroiris.sodium.upload.estimation.UploadDuration;
import cn.star.retroiris.sodium.upload.estimation.UploadDurationEstimator;
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildOutput;
import me.jellysquid.mods.sodium.client.render.chunk.compile.executor.ChunkJobResult;
import me.jellysquid.mods.sodium.client.render.chunk.data.BuiltSectionMeshParts;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.DefaultTerrainRenderPasses;
import me.jellysquid.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import me.jellysquid.mods.sodium.client.util.NativeBuffer;

import java.util.Collection;
import java.util.Map;

public final class Sodium08UploadBudget {
    public static final Sodium08UploadBudget INSTANCE = new Sodium08UploadBudget();

    private static final double SLOW_FRAME_UPLOAD_FRACTION = 0.025;
    private static final double MODERATE_FRAME_UPLOAD_FRACTION = 0.045;
    private static final double FAST_FRAME_UPLOAD_FRACTION = 0.08;
    private static final double FAST_FRAME_BACKLOG_FRACTION = 0.12;
    private static final double FRAME_DURATION_UPDATE_RATIO = 0.15;
    private static final long MIN_UPLOAD_DURATION_BUDGET = 750_000L;
    private static final long MAX_UPLOAD_DURATION_BUDGET = 4_000_000L;
    private static final long MAX_UPLOAD_SIZE_BUDGET = 12L * 1024L * 1024L;
    private static final long DEFAULT_FRAME_DURATION = 16_666_667L;
    private static final long SLOW_FRAME_DURATION = 50_000_000L;
    private static final long MODERATE_FRAME_DURATION = 33_333_334L;
    private static final int BACKLOG_RAMP_FRAMES = 30;

    private final UploadDurationEstimator uploadDurationEstimator = new UploadDurationEstimator();

    private LimitedResourceBudget currentBudget;
    private long lastFrameAt = -1L;
    private long lastFrameDuration = DEFAULT_FRAME_DURATION;
    private double averageFrameDuration = DEFAULT_FRAME_DURATION;
    private boolean budgetLimitedThisFrame;
    private int consecutiveBacklogFrames;
    private int selectedResults;

    private Sodium08UploadBudget() {
    }

    public void beginFrame() {
        long now = System.nanoTime();
        if (this.lastFrameAt != -1L) {
            this.lastFrameDuration = Math.max(1_000_100L,
                    Math.min(now - this.lastFrameAt, 100_000_000L));
            this.averageFrameDuration += (this.lastFrameDuration - this.averageFrameDuration)
                    * FRAME_DURATION_UPDATE_RATIO;
        }
        this.lastFrameAt = now;

        if (this.budgetLimitedThisFrame) {
            this.consecutiveBacklogFrames = Math.min(
                    this.consecutiveBacklogFrames + 1,
                    BACKLOG_RAMP_FRAMES);
        } else {
            this.consecutiveBacklogFrames = 0;
        }
        this.budgetLimitedThisFrame = false;

        double observedFrameDuration = Math.max(
                this.lastFrameDuration,
                this.averageFrameDuration);
        double drainFraction = getDrainUploadFraction(observedFrameDuration);
        double ramp = this.consecutiveBacklogFrames / (double) BACKLOG_RAMP_FRAMES;
        double currentUploadFraction = drainFraction;
        if (observedFrameDuration < MODERATE_FRAME_DURATION) {
            currentUploadFraction += (FAST_FRAME_BACKLOG_FRACTION - drainFraction) * ramp;
        }

        long currentDurationBudget = Math.max(MIN_UPLOAD_DURATION_BUDGET,
                Math.min((long) (observedFrameDuration * currentUploadFraction),
                        MAX_UPLOAD_DURATION_BUDGET));
        this.currentBudget = new LimitedResourceBudget(currentDurationBudget, MAX_UPLOAD_SIZE_BUDGET);
        this.selectedResults = 0;
    }

    public boolean tryReserve(ChunkJobResult<?> result) {
        if (this.currentBudget == null) {
            this.beginFrame();
        }

        // 每帧至少放行一个结果，避免超大区块长期饥饿
        if (this.selectedResults > 0 && !this.currentBudget.isAvailable()) {
            this.budgetLimitedThisFrame = true;
            return false;
        }

        long size = getUploadSize(result.unwrap());
        long duration = Math.max(1L, this.uploadDurationEstimator.estimateUploadDuration(size));
        this.currentBudget.consume(duration, Math.max(1L, size));
        this.selectedResults++;
        return true;
    }

    public void recordUpload(Collection<ChunkBuildOutput> outputs, long duration) {
        if (outputs.isEmpty()) {
            return;
        }

        long totalSize = 0L;
        for (ChunkBuildOutput output : outputs) {
            totalSize += getUploadSize(output);
        }

        int count = outputs.size();
        this.uploadDurationEstimator.addData(new UploadDuration(duration / count, totalSize / count));
        this.uploadDurationEstimator.updateModels();
    }

    public boolean isBacklogged() {
        return this.budgetLimitedThisFrame || this.consecutiveBacklogFrames > 0;
    }

    public int getConsecutiveBacklogFrames() {
        return this.consecutiveBacklogFrames;
    }

    private static double getDrainUploadFraction(double frameDuration) {
        if (frameDuration >= SLOW_FRAME_DURATION) {
            return SLOW_FRAME_UPLOAD_FRACTION;
        }
        if (frameDuration >= MODERATE_FRAME_DURATION) {
            return MODERATE_FRAME_UPLOAD_FRACTION;
        }
        return FAST_FRAME_UPLOAD_FRACTION;
    }

    private static long getUploadSize(Object value) {
        if (!(value instanceof ChunkBuildOutput output)) {
            return 0L;
        }

        if (output.render.isDisposed() || output.render.getLastBuiltFrame() > output.buildTime) {
            return 0L;
        }

        Map<TerrainRenderPass, BuiltSectionMeshParts> meshes = output.meshes;
        int mapSize = meshes.size();
        if (mapSize == 0) {
            return 0L;
        }

        long size = 0L;
        int matched = 0;
        TerrainRenderPass[] standardPasses = DefaultTerrainRenderPasses.ALL;
        for (int i = 0; i < standardPasses.length; i++) {
            BuiltSectionMeshParts mesh = meshes.get(standardPasses[i]);
            if (mesh != null) {
                size += getLength(mesh.getVertexData()) + getLength(mesh.getIndexData());
                if (++matched == mapSize) {
                    return size;
                }
            }
        }

        size = 0L;
        for (BuiltSectionMeshParts mesh : meshes.values()) {
            size += getLength(mesh.getVertexData());
            size += getLength(mesh.getIndexData());
        }
        return size;
    }

    private static long getLength(NativeBuffer buffer) {
        return buffer == null ? 0L : buffer.getLength();
    }
}
