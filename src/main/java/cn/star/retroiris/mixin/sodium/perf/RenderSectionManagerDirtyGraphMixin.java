package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.data.BuiltSectionInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderSectionManager.class)
public abstract class RenderSectionManagerDirtyGraphMixin {
    @Shadow(remap = false)
    private boolean needsUpdate;

    @Unique
    private boolean retroiris$prevNeedsUpdate;
    @Unique
    private boolean retroiris$graphChanged;
    @Unique
    private boolean retroiris$inUploadChunks;

    @Inject(method = "uploadChunks()V", at = @At("HEAD"), remap = false)
    private void retroiris$beginUploadTracking(CallbackInfo ci) {
        this.retroiris$prevNeedsUpdate = this.needsUpdate;
        this.retroiris$graphChanged = false;
        this.retroiris$inUploadChunks = true;
    }

    @Inject(
            method = "updateSectionInfo(Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;Lme/jellysquid/mods/sodium/client/render/chunk/data/BuiltSectionInfo;)V",
            at = @At("HEAD"),
            remap = false
    )
    private void retroiris$detectVisibilityChange(RenderSection section, BuiltSectionInfo info, CallbackInfo ci) {
        if (!this.retroiris$inUploadChunks || this.retroiris$graphChanged) {
            return;
        }
        if (info == null) {
            if (section.isBuilt() || section.getFlags() != 0 || section.getVisibilityData() != 0L) {
                this.retroiris$graphChanged = true;
            }
            return;
        }
        if (!section.isBuilt()
                || section.getFlags() != info.flags
                || section.getVisibilityData() != info.visibilityData) {
            this.retroiris$graphChanged = true;
        }
    }

    @Inject(method = "uploadChunks()V", at = @At("RETURN"), remap = false)
    private void retroiris$endUploadTracking(CallbackInfo ci) {
        if (this.retroiris$inUploadChunks
                && RetroIrisConfig.Sodium.SKIP_UNCHANGED_RENDER_SECTION_DIRTY.get()
                && !this.retroiris$prevNeedsUpdate
                && !this.retroiris$graphChanged) {
            this.needsUpdate = false;
        }
        this.retroiris$inUploadChunks = false;
    }
}
