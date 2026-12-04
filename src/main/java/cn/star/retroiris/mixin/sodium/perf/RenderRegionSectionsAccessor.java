package cn.star.retroiris.mixin.sodium.perf;

import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderRegion.class)
public interface RenderRegionSectionsAccessor {
    @Accessor(value = "sections", remap = false)
    RenderSection[] retroiris$getSections();
}
