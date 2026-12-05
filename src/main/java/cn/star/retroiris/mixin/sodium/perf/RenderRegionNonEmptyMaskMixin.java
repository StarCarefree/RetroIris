package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.ShadowRegionMaskAccess;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RenderRegion.class, priority = 1100)
public abstract class RenderRegionNonEmptyMaskMixin implements ShadowRegionMaskAccess {
    @Unique
    private long retroiris$nonEmptyMask0;

    @Unique
    private long retroiris$nonEmptyMask1;

    @Unique
    private long retroiris$nonEmptyMask2;

    @Unique
    private long retroiris$nonEmptyMask3;

    @Override
    public void retroiris$setNonEmptyBit(int sectionIndex, boolean nonEmpty) {
        long bit = 1L << (sectionIndex & 63);
        switch (sectionIndex >>> 6) {
            case 0 -> this.retroiris$nonEmptyMask0 = nonEmpty
                    ? (this.retroiris$nonEmptyMask0 | bit)
                    : (this.retroiris$nonEmptyMask0 & ~bit);
            case 1 -> this.retroiris$nonEmptyMask1 = nonEmpty
                    ? (this.retroiris$nonEmptyMask1 | bit)
                    : (this.retroiris$nonEmptyMask1 & ~bit);
            case 2 -> this.retroiris$nonEmptyMask2 = nonEmpty
                    ? (this.retroiris$nonEmptyMask2 | bit)
                    : (this.retroiris$nonEmptyMask2 & ~bit);
            case 3 -> this.retroiris$nonEmptyMask3 = nonEmpty
                    ? (this.retroiris$nonEmptyMask3 | bit)
                    : (this.retroiris$nonEmptyMask3 & ~bit);
            default -> {
            }
        }
    }

    @Override
    public long retroiris$getNonEmptyMask0() {
        return this.retroiris$nonEmptyMask0;
    }

    @Override
    public long retroiris$getNonEmptyMask1() {
        return this.retroiris$nonEmptyMask1;
    }

    @Override
    public long retroiris$getNonEmptyMask2() {
        return this.retroiris$nonEmptyMask2;
    }

    @Override
    public long retroiris$getNonEmptyMask3() {
        return this.retroiris$nonEmptyMask3;
    }

    @Override
    public boolean retroiris$hasAnyNonEmptySection() {
        return (this.retroiris$nonEmptyMask0
                | this.retroiris$nonEmptyMask1
                | this.retroiris$nonEmptyMask2
                | this.retroiris$nonEmptyMask3) != 0L;
    }

    @Inject(method = "addSection(Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;)V", at = @At("TAIL"), remap = false)
    private void retroiris$onAddSectionMask(RenderSection section, CallbackInfo ci) {
        this.retroiris$setNonEmptyBit(section.getSectionIndex(), section.getFlags() != 0);
    }

    @Inject(method = "removeSection(Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;)V", at = @At("TAIL"), remap = false)
    private void retroiris$onRemoveSectionMask(RenderSection section, CallbackInfo ci) {
        this.retroiris$setNonEmptyBit(section.getSectionIndex(), false);
    }
}
