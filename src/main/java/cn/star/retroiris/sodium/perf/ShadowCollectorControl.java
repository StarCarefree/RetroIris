package cn.star.retroiris.sodium.perf;

public interface ShadowCollectorControl {
    void retroiris$configureShadowMode(int rebuildBudget);

    boolean retroiris$hasShadowRebuildsQueued();

    int retroiris$getRemainingShadowRebuildBudget();
}
