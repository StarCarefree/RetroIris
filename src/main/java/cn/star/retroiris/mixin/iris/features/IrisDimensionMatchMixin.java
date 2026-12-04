package cn.star.retroiris.mixin.iris.features;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.shaderpack.DimensionId;
import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.Optional;

@Mixin(Iris.class)
public class IrisDimensionMatchMixin {
    @ModifyReturnValue(method = "getCurrentDimension", at = @At("RETURN"), remap = false)
    private static NamespacedId retroiris$autoMatchCustomDimension(NamespacedId original) {
        if (!RetroIrisConfig.Features.CUSTOM_DIMENSION_AUTO_MATCH.get()) {
            return original;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return original;
        }
        Optional<ShaderPack> packOpt = Iris.getCurrentPack();
        if (packOpt.isPresent()) {
            Map<NamespacedId, String> dimMap = ((ShaderPackDimensionAccessor) (Object) packOpt.get()).retroiris$getDimensionMap();
            if (dimMap != null && dimMap.containsKey(original)) {
                return original;
            }
        }
        ResourceLocation effects = level.dimensionType().effectsLocation();
        if (BuiltinDimensionTypes.NETHER_EFFECTS.equals(effects)) {
            return DimensionId.NETHER;
        }
        if (BuiltinDimensionTypes.END_EFFECTS.equals(effects)) {
            return DimensionId.END;
        }
        return original;
    }
}
