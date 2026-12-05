package cn.star.retroiris.sodium.perf;

public interface ShadowRegionMaskAccess {
    void retroiris$setNonEmptyBit(int sectionIndex, boolean nonEmpty);

    long retroiris$getNonEmptyMask0();

    long retroiris$getNonEmptyMask1();

    long retroiris$getNonEmptyMask2();

    long retroiris$getNonEmptyMask3();

    boolean retroiris$hasAnyNonEmptySection();
}
