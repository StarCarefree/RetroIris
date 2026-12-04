package cn.star.retroiris.mixin.iris.features;

import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ShaderPack.class)
public interface ShaderPackDimensionAccessor {
    @Accessor(value = "dimensionMap", remap = false)
    Map<NamespacedId, String> retroiris$getDimensionMap();
}
