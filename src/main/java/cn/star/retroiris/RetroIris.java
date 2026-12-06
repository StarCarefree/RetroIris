package cn.star.retroiris;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.mixin.RetroIrisMixinPlugin;
import cn.star.retroiris.sodium.perf.SolidTrapdoorClientHooks;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

import java.util.Set;

@Mod(RetroIris.MODID)
public class RetroIris {
    public static final String MODID = "retroiris";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RetroIris() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, RetroIrisConfig.SPEC);
        modEventBus.addListener(RetroIrisConfig::onConfigEvent);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            SolidTrapdoorClientHooks.register(modEventBus);
            modEventBus.addListener(this::onClientSetup);
            if (Boolean.getBoolean("retroiris.auditMixins")) {
                modEventBus.addListener(this::onLoadComplete);
            }
        }
    }

    private void onClientSetup(final FMLClientSetupEvent event) {
        CompatGuard.init(RetroIris.class.getClassLoader());
        LOGGER.info("[RetroIris] Client initialized. Mixin policy: {}", RetroIrisMixinPlugin.getPolicySummary());
    }

    private void onLoadComplete(final FMLLoadCompleteEvent event) {
        Set<String> targets = RetroIrisMixinPlugin.getAppliedTargets();
        ClassLoader cl = RetroIris.class.getClassLoader();
        int failed = 0;
        for (String target : targets) {
            try {
                Class<?> cls = Class.forName(target, false, cl);
                cls.getDeclaredMethods();
            } catch (Throwable t) {
                failed++;
                LOGGER.error("[RetroIris] Mixin audit failed on target class: {}", target, t);
            }
        }
        if (failed == 0) {
            LOGGER.info("[RetroIris] MIXIN_AUDIT_PASSED: verified {} target classes with 0 errors", targets.size());
            Runtime.getRuntime().halt(0);
        } else {
            LOGGER.error("[RetroIris] MIXIN_AUDIT_FAILED: {}/{} target classes failed", failed, targets.size());
            Runtime.getRuntime().halt(1);
        }
    }
}
