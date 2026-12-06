package cn.star.retroiris.sodium.perf;

import cn.star.retroiris.config.CompatGuard;
import cn.star.retroiris.config.RetroIrisConfig;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;

import java.util.List;
import java.util.function.Predicate;

public final class SolidTrapdoorRenderLayers {
    private static final class SolidSetHolder {
        private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());
    }

    private SolidTrapdoorRenderLayers() {
    }

    public static ChunkRenderTypeSet resolve(ChunkRenderTypeSet original, BlockState blockState) {
        return resolve(
                original,
                blockState,
                RetroIrisConfig.Sodium.SOLID_TRAPDOOR_OPTIMIZATION.get(),
                SolidTrapdoorClassifier::isSolidStandardTrapdoor,
                block -> CompatGuard.isIrisPresent() && IrisBlockRenderTypeBridge.hasExplicitBlockRenderTypeOverride(block)
        );
    }

    static ChunkRenderTypeSet resolve(
            ChunkRenderTypeSet original,
            BlockState blockState,
            boolean enabled,
            Predicate<Block> solidPredicate,
            Predicate<Block> shaderOverridePredicate
    ) {
        if (!enabled
                || blockState == null
                || !(blockState.getBlock() instanceof TrapDoorBlock)
                || !isCutoutOnly(original)) {
            return original;
        }
        Block block = blockState.getBlock();
        if (!solidPredicate.test(block) || shaderOverridePredicate.test(block)) {
            return original;
        }
        return SolidSetHolder.SOLID;
    }

    static boolean isCutoutOnly(ChunkRenderTypeSet set) {
        if (set == null || set.isEmpty()) {
            return false;
        }
        RenderType solid = RenderType.solid();
        RenderType cutoutMipped = RenderType.cutoutMipped();
        RenderType cutout = RenderType.cutout();
        RenderType translucent = RenderType.translucent();
        RenderType tripwire = RenderType.tripwire();

        if (!set.contains(cutout) && !set.contains(cutoutMipped)) {
            return false;
        }
        if (set.contains(solid) || set.contains(translucent) || set.contains(tripwire)) {
            return false;
        }
        List<RenderType> layers = RenderType.chunkBufferLayers();
        if (layers.size() > 5) {
            for (int i = 0; i < layers.size(); i++) {
                RenderType layer = layers.get(i);
                if (layer != cutout && layer != cutoutMipped && set.contains(layer)) {
                    return false;
                }
            }
        }
        return true;
    }
}
