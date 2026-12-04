package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.shaderpack.IdMap;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.CommonUniforms;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CommonUniforms.class)
public class RealtimeCommonUniformsMixin {
    @Inject(method = "addNonDynamicUniforms", at = @At("TAIL"), remap = false)
    private static void retroiris$registerRealtimeUniforms(UniformHolder uniforms, IdMap idMap, PackDirectives directives, FrameUpdateNotifier updateNotifier, CallbackInfo ci) {
        RealtimeSettingsManager.registerUniforms(uniforms);
    }
}
