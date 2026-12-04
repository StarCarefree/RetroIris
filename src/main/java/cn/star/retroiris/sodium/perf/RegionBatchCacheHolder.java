package cn.star.retroiris.sodium.perf;

public interface RegionBatchCacheHolder {
    RegionBatchCache retroiris$getOrCreateBatchCache();

    void retroiris$clearBatchCache();
}
