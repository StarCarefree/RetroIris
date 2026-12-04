package cn.star.retroiris.sodium.metrics;

import cn.star.retroiris.RetroIris;
import cn.star.retroiris.config.RetroIrisConfig;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RetroIris.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FrameTimeDebugOverlay {
    private FrameTimeDebugOverlay() {
    }

    @SubscribeEvent
    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText event) {
        if (!RetroIrisConfig.Sodium.FRAME_TIME_STATISTICS.get()
                || !RetroIrisConfig.Sodium.FRAME_TIME_IN_F3.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || !mc.options.renderDebug) {
            return;
        }
        String summary = FrameTimeStatistics.INSTANCE.formatSummary();
        if (summary != null) {
            event.getLeft().add(summary);
        }
    }
}
