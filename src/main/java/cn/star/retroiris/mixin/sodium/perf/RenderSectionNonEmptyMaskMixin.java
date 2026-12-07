package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.ShadowRegionMaskAccess;
import cn.star.retroiris.sodium.perf.ShadowRegionMaskVersion;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.data.BuiltSectionInfo;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderSection.class, priority = 1100)
public abstract class RenderSectionNonEmptyMaskMixin {
    @Shadow(remap = false)
    @Final
    private RenderRegion region;

    @Shadow(remap = false)
    @Final
    private int sectionIndex;

    @Shadow(remap = false)
    private int flags;

    @Inject(method = "setInfo(Lme/jellysquid/mods/sodium/client/render/chunk/data/BuiltSectionInfo;)V", at = @At("TAIL"), remap = false)
    private void retroiris$updateRegionMaskOnSetInfo(BuiltSectionInfo info, CallbackInfo ci) {
        if (this.region instanceof ShadowRegionMaskAccess mask) {
            mask.retroiris$setNonEmptyBit(this.sectionIndex, this.flags != 0);
        }
        ShadowRegionMaskVersion.bump();
    }

    @Inject(method = "delete()V", at = @At("TAIL"), remap = false)
    private void retroiris$clearRegionMaskOnDelete(CallbackInfo ci) {
        if (this.region instanceof ShadowRegionMaskAccess mask) {
            mask.retroiris$setNonEmptyBit(this.sectionIndex, false);
        }
        ShadowRegionMaskVersion.bump();
    }
}
