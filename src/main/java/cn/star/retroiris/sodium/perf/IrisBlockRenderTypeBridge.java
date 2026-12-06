package cn.star.retroiris.sodium.perf;

import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

// 独立桥接类：仅在 CompatGuard.isIrisPresent() 为 true 时加载，避免无 Oculus 时触发类链接错误
public final class IrisBlockRenderTypeBridge {
    private IrisBlockRenderTypeBridge() {
    }

    public static boolean hasExplicitBlockRenderTypeOverride(Block block) {
        Map<Holder.Reference<Block>, ChunkRenderTypeSet> map = WorldRenderingSettings.INSTANCE.getBlockTypeIds();
        if (map == null || map.isEmpty()) {
            return false;
        }
        @SuppressWarnings("deprecation")
        Holder.Reference<Block> holder = block.builtInRegistryHolder();
        if (holder != null && holder.isBound()) {
            return map.get(holder) != null;
        }
        return ForgeRegistries.BLOCKS.getDelegate(block).map(ref -> map.get(ref) != null).orElse(false);
    }
}
