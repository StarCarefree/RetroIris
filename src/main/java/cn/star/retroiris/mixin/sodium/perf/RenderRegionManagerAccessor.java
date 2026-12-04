package cn.star.retroiris.mixin.sodium.perf;

import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderRegionManager.class)
public interface RenderRegionManagerAccessor {
    @Accessor(value = "regions", remap = false)
    Long2ReferenceOpenHashMap<RenderRegion> retroiris$getRegions();
}
