package cn.star.retroiris.mixin.iris.perf;

import cn.star.retroiris.sodium.perf.SolidTrapdoorClassifier;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(WorldRenderingSettings.class)
public abstract class SolidTrapdoorWorldSettingsMixin {
    @Inject(method = "setBlockTypeIds(Ljava/util/Map;)V", at = @At("TAIL"), remap = false)
    private void retroiris$invalidateSolidTrapdoorOnBlockTypeChange(Map<?, ?> blockTypeIds, CallbackInfo ci) {
        SolidTrapdoorClassifier.invalidate();
    }
}
