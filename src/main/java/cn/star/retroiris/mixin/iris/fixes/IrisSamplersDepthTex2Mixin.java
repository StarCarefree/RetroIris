package cn.star.retroiris.mixin.iris.fixes;

import net.irisshaders.iris.gl.sampler.SamplerHolder;
import net.irisshaders.iris.samplers.IrisSamplers;
import net.irisshaders.iris.targets.DepthTexture;
import net.irisshaders.iris.targets.RenderTargets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IrisSamplers.class)
public class IrisSamplersDepthTex2Mixin {
    @Inject(method = "addWorldDepthSamplers", at = @At("TAIL"), remap = false)
    private static void retroiris$addDepthTex2Sampler(SamplerHolder samplers, RenderTargets renderTargets, CallbackInfo ci) {
        DepthTexture noHand = renderTargets.getDepthTextureNoHand();
        if (noHand != null) {
            samplers.addDynamicSampler(noHand::getTextureId, "depthtex2");
        }
    }
}
