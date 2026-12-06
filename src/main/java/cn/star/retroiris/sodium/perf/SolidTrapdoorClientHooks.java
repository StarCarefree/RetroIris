package cn.star.retroiris.sodium.perf;

import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.Unit;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

// 隔离客户端事件类型，避免服务端加载 RetroIris 主类时解析客户端类
public final class SolidTrapdoorClientHooks {
    private SolidTrapdoorClientHooks() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterClientReloadListenersEvent event) ->
                event.registerReloadListener((PreparableReloadListener) (barrier, manager, prepareProfiler, applyProfiler, bgExecutor, gameExecutor) -> {
                    SolidTrapdoorClassifier.invalidate();
                    return barrier.wait(Unit.INSTANCE).thenRunAsync(SolidTrapdoorClassifier::invalidate, gameExecutor);
                })
        );
    }
}
