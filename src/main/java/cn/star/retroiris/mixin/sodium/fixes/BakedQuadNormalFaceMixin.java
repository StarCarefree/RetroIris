package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.jellysquid.mods.sodium.client.model.quad.BakedQuadView;
import me.jellysquid.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import me.jellysquid.mods.sodium.client.util.ModelQuadUtil;
import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BakedQuad.class, priority = 1100)
public abstract class BakedQuadNormalFaceMixin {
    @Unique
    private ModelQuadFacing retroiris$cachedNormalFace;

    @Dynamic("Injected by Embeddium BakedQuadMixin")
    @ModifyReturnValue(
            method = "getNormalFace()Lme/jellysquid/mods/sodium/client/model/quad/properties/ModelQuadFacing;",
            at = @At("RETURN"),
            remap = false,
            require = 0
    )
    private ModelQuadFacing retroiris$computeMissingNormalFace(ModelQuadFacing original) {
        if (original != null || !RetroIrisConfig.Sodium.GL_SYNC_AND_MEMORY_SAFETY_FIXES.get()) {
            return original;
        }
        if (this.retroiris$cachedNormalFace == null) {
            int computedNormal = ModelQuadUtil.calculateNormal((BakedQuadView) this);
            this.retroiris$cachedNormalFace = ModelQuadUtil.findNormalFace(computedNormal);
        }
        return this.retroiris$cachedNormalFace;
    }
}
