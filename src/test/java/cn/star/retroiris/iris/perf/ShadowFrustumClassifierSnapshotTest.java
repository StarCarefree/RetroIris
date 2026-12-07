package cn.star.retroiris.iris.perf;

import cn.star.retroiris.sodium.perf.ShadowRegionMaskVersion;
import me.jellysquid.mods.sodium.client.render.viewport.frustum.Frustum;
import net.irisshaders.iris.shadows.frustum.CullEverythingFrustum;
import net.irisshaders.iris.shadows.frustum.fallback.NonCullingFrustum;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShadowFrustumClassifierSnapshotTest {
    @Test
    void matchesExactSnapshotForSameModeAndDetectsChange() {
        ShadowFrustumClassifier classifier = new ShadowFrustumClassifier();
        ShadowFrustumClassifier.Snapshot snapshot = new ShadowFrustumClassifier.Snapshot();

        classifier.prepareObject(new NonCullingFrustum());
        assertTrue(classifier.canCacheExactKey());
        assertFalse(classifier.matchesSnapshot(snapshot));

        classifier.copyToSnapshot(snapshot);
        assertTrue(classifier.matchesSnapshot(snapshot));

        classifier.prepareObject(new CullEverythingFrustum());
        assertTrue(classifier.isCullEverything());
        assertFalse(classifier.matchesSnapshot(snapshot));

        // 未知 Frustum 类型走 MODE_FALLBACK，禁止走精确键缓存
        Frustum unknown = (minX, minY, minZ, maxX, maxY, maxZ) -> true;
        classifier.prepare(unknown);
        assertFalse(classifier.canCacheExactKey());
        assertFalse(classifier.matchesSnapshot(snapshot));
    }

    @Test
    void shadowRegionMaskVersionMonotonicallyIncreases() {
        long v1 = ShadowRegionMaskVersion.get();
        ShadowRegionMaskVersion.bump();
        long v2 = ShadowRegionMaskVersion.get();
        assertEquals(v1 + 1L, v2);
    }
}
