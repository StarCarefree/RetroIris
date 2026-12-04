package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.StorageVersionHolder;
import me.jellysquid.mods.sodium.client.gl.arena.GlBufferSegment;
import me.jellysquid.mods.sodium.client.gl.util.VertexRange;
import me.jellysquid.mods.sodium.client.render.chunk.data.SectionRenderDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionRenderDataStorage.class)
public abstract class SectionRenderDataStorageVersionMixin implements StorageVersionHolder {
    @Unique
    private int retroiris$storageVersion;

    @Override
    public int retroiris$getStorageVersion() {
        return this.retroiris$storageVersion;
    }

    @Inject(
            method = "setMeshes(ILme/jellysquid/mods/sodium/client/gl/arena/GlBufferSegment;Lme/jellysquid/mods/sodium/client/gl/arena/GlBufferSegment;[Lme/jellysquid/mods/sodium/client/gl/util/VertexRange;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$bumpOnSetMeshes(int sectionIndex, GlBufferSegment vertexAlloc, GlBufferSegment indexAlloc,
                                           VertexRange[] ranges, CallbackInfo ci) {
        this.retroiris$storageVersion++;
    }

    @Inject(method = "removeMeshes(I)V", at = @At("RETURN"), remap = false)
    private void retroiris$bumpOnRemoveMeshes(int sectionIndex, CallbackInfo ci) {
        this.retroiris$storageVersion++;
    }

    @Inject(method = "removeIndexBuffer(I)V", at = @At("RETURN"), remap = false)
    private void retroiris$bumpOnRemoveIndexBuffer(int sectionIndex, CallbackInfo ci) {
        this.retroiris$storageVersion++;
    }

    @Inject(
            method = "replaceIndexBuffer(ILme/jellysquid/mods/sodium/client/gl/arena/GlBufferSegment;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void retroiris$bumpOnReplaceIndexBuffer(int sectionIndex, GlBufferSegment indexAlloc, CallbackInfo ci) {
        this.retroiris$storageVersion++;
    }

    @Inject(method = "onBufferResized()V", at = @At("RETURN"), remap = false)
    private void retroiris$bumpOnBufferResized(CallbackInfo ci) {
        this.retroiris$storageVersion++;
    }

    @Inject(method = "delete()V", at = @At("RETURN"), remap = false)
    private void retroiris$bumpOnDelete(CallbackInfo ci) {
        this.retroiris$storageVersion++;
    }
}
