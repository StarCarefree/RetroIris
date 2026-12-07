package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.sodium.perf.ShadowRegionMaskAccess;
import cn.star.retroiris.sodium.perf.ShadowRegionMaskVersion;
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
            case 0 -> {
                long prev = this.retroiris$nonEmptyMask0;
                long next = nonEmpty ? (prev | bit) : (prev & ~bit);
                if (next != prev) {
                    this.retroiris$nonEmptyMask0 = next;
                    ShadowRegionMaskVersion.bump();
                }
            }
            case 1 -> {
                long prev = this.retroiris$nonEmptyMask1;
                long next = nonEmpty ? (prev | bit) : (prev & ~bit);
                if (next != prev) {
                    this.retroiris$nonEmptyMask1 = next;
                    ShadowRegionMaskVersion.bump();
                }
            }
            case 2 -> {
                long prev = this.retroiris$nonEmptyMask2;
                long next = nonEmpty ? (prev | bit) : (prev & ~bit);
                if (next != prev) {
                    this.retroiris$nonEmptyMask2 = next;
                    ShadowRegionMaskVersion.bump();
                }
            }
            case 3 -> {
                long prev = this.retroiris$nonEmptyMask3;
                long next = nonEmpty ? (prev | bit) : (prev & ~bit);
                if (next != prev) {
                    this.retroiris$nonEmptyMask3 = next;
                    ShadowRegionMaskVersion.bump();
                }
            }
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
        ShadowRegionMaskVersion.bump();
    }

    @Inject(method = "removeSection(Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;)V", at = @At("TAIL"), remap = false)
    private void retroiris$onRemoveSectionMask(RenderSection section, CallbackInfo ci) {
        this.retroiris$setNonEmptyBit(section.getSectionIndex(), false);
        ShadowRegionMaskVersion.bump();
    }
}
