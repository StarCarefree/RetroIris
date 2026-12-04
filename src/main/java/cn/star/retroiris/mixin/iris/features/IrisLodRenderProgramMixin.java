package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.core.DhTexturesSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.iris.compat.dh.IrisLodRenderProgram;
import net.irisshaders.iris.gl.program.ProgramSamplers;
import net.irisshaders.iris.gl.texture.TextureType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(IrisLodRenderProgram.class)
public class IrisLodRenderProgramMixin {
    @WrapOperation(
            method = "<init>",
            at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/gl/program/ProgramSamplers$Builder;build()Lnet/irisshaders/iris/gl/program/ProgramSamplers;"),
            remap = false
    )
    private ProgramSamplers retroiris$registerDhBlockAtlasSampler(ProgramSamplers.Builder builder, Operation<ProgramSamplers> original) {
        if (DhTexturesSupport.isActive()) {
            builder.addDynamicSampler(TextureType.TEXTURE_2D, DhTexturesSupport::getDhBlockAtlasGlId, null, "dhBlockAtlas");
        }
        return original.call(builder);
    }
}
