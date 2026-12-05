package cn.star.retroiris.mixin.sodium.perf;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.jellysquid.mods.sodium.client.render.chunk.lists.ChunkRenderList;
import me.jellysquid.mods.sodium.client.render.chunk.lists.VisibleChunkCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VisibleChunkCollector.class)
public interface VisibleChunkCollectorListsAccessor {
    @Accessor(value = "sortedRenderLists", remap = false)
    ObjectArrayList<ChunkRenderList> retroiris$getSortedRenderLists();
}
