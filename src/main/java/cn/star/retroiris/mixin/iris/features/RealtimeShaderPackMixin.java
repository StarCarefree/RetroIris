package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.iris.helpers.StringPair;
import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.option.ShaderPackOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.Map;

@Mixin(ShaderPack.class)
public class RealtimeShaderPackMixin {
    @Shadow(remap = false)
    @Final
    private ShaderPackOptions shaderPackOptions;

    @WrapOperation(
            method = "<init>(Ljava/nio/file/Path;Ljava/util/Map;Lcom/google/common/collect/ImmutableList;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Objects;requireNonNull(Ljava/lang/Object;)Ljava/lang/Object;",
                    ordinal = 0
            ),
            remap = false
    )
    private Object retroiris$loadRealtimeProperties(Object obj, Operation<Object> original) {
        Object result = original.call(obj);
        if (result instanceof Path root) {
            RealtimeSettingsManager.beginPackLoad(root, null);
        }
        return result;
    }

    @Inject(
            method = "<init>(Ljava/nio/file/Path;Ljava/util/Map;Lcom/google/common/collect/ImmutableList;)V",
            at = @At("TAIL"),
            remap = false
    )
    private void retroiris$initRealtimeDefaults(Path root, Map<String, String> changedConfigs, ImmutableList<StringPair> environmentDefines, CallbackInfo ci) {
        RealtimeSettingsManager.finishOptionLoad(this.shaderPackOptions, changedConfigs);
    }
}
