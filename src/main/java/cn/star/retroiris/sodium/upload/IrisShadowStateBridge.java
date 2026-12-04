package cn.star.retroiris.sodium.upload;

import net.irisshaders.iris.shadows.ShadowRenderingState;

// 独立桥接类：仅在 CompatGuard.isIrisPresent() 为 true 时按需加载，避免无 Oculus 时链接失败
public final class IrisShadowStateBridge {
    private IrisShadowStateBridge() {
    }

    public static boolean isShadowPassActive() {
        return ShadowRenderingState.areShadowsCurrentlyBeingRendered();
    }
}
