package cn.star.retroiris.mixin.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.perf.QuadSortFastPath;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.ByteBuffer;

@Mixin(value = BufferBuilder.class, priority = 1500)
public abstract class BufferBuilderQuadSortMixin {
    @Shadow
    private ByteBuffer buffer;

    @Shadow
    private int renderedBufferPointer;

    @Shadow
    private int nextElementByte;

    @Shadow
    private int vertices;

    @Shadow
    private VertexFormat format;

    @Shadow
    private VertexFormat.Mode mode;

    @Shadow
    private Vector3f[] sortingPoints;

    @Shadow
    private VertexSorting sorting;

    @Unique
    private float[] retroiris$flatCenters;

    @Unique
    private int retroiris$flatQuadCount;

    @Inject(
            method = "setQuadSorting(Lcom/mojang/blaze3d/vertex/VertexSorting;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void retroiris$setQuadSortingFlat(VertexSorting sorting, CallbackInfo ci) {
        if (!RetroIrisConfig.IrisPerf.FLAT_QUAD_SORTING.get()) {
            return;
        }
        if (this.mode != VertexFormat.Mode.QUADS) {
            ci.cancel();
            return;
        }
        if (this.buffer == null || this.format == null) {
            return;
        }
        this.sorting = sorting;
        if (this.sortingPoints == null) {
            int quadCount = this.vertices >> 2;
            this.retroiris$flatCenters = QuadSortFastPath.extractFlatCenters(
                    this.buffer,
                    this.renderedBufferPointer,
                    this.format.getVertexSize(),
                    quadCount,
                    this.retroiris$flatCenters
            );
            this.retroiris$flatQuadCount = quadCount;
            // 用静态零长哨兵标记已走扁平路径，既满足 storeRenderedBuffer 非空检查又不产生逐次堆分配
            this.sortingPoints = QuadSortFastPath.FLAT_SENTINEL;
        }
        ci.cancel();
    }

    @Inject(
            method = "putSortedQuadIndices(Lcom/mojang/blaze3d/vertex/VertexFormat$IndexType;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void retroiris$putSortedQuadIndicesFlat(VertexFormat.IndexType indexType, CallbackInfo ci) {
        if (this.sortingPoints != QuadSortFastPath.FLAT_SENTINEL) {
            return;
        }
        if (this.sorting == null) {
            throw new IllegalStateException("Sorting state uninitialized");
        }
        QuadSortFastPath.sortAndWriteIndices(
                this.buffer,
                this.nextElementByte,
                indexType,
                this.sorting,
                this.retroiris$flatCenters,
                this.retroiris$flatQuadCount
        );
        ci.cancel();
    }

    @Inject(
            method = "getSortState()Lcom/mojang/blaze3d/vertex/BufferBuilder$SortState;",
            at = @At("HEAD")
    )
    private void retroiris$materializeSortPointsForSortState(CallbackInfoReturnable<BufferBuilder.SortState> cir) {
        if (this.sortingPoints == QuadSortFastPath.FLAT_SENTINEL) {
            this.sortingPoints = QuadSortFastPath.materializeVector3f(
                    this.retroiris$flatCenters,
                    this.retroiris$flatQuadCount
            );
            this.retroiris$flatQuadCount = 0;
        }
    }

    @Inject(
            method = "restoreSortState(Lcom/mojang/blaze3d/vertex/BufferBuilder$SortState;)V",
            at = @At("HEAD")
    )
    private void retroiris$clearFlatCountOnRestore(BufferBuilder.SortState state, CallbackInfo ci) {
        this.retroiris$flatQuadCount = 0;
    }

    @Inject(method = "reset()V", at = @At("TAIL"))
    private void retroiris$clearFlatCountOnReset(CallbackInfo ci) {
        this.retroiris$flatQuadCount = 0;
        if (this.retroiris$flatCenters != null && this.retroiris$flatCenters.length > QuadSortFastPath.MAX_RETAINED_QUADS * 3) {
            this.retroiris$flatCenters = null;
        }
    }
}
