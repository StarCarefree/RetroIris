package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import cn.star.retroiris.sodium.perf.SolidTrapdoorOcclusion;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockOcclusionCache.class)
public abstract class BlockOcclusionCacheTrapdoorMixin {
    @Shadow(remap = false)
    @Final
    private BlockPos.MutableBlockPos cpos;

    @ModifyReturnValue(
            method = "shouldDrawSide(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z",
            at = @At("RETURN"),
            remap = false
    )
    private boolean retroiris$cullHiddenTrapdoorFaces(
            boolean original,
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            Direction face
    ) {
        if (!original) {
            return false;
        }
        boolean narrowEdgeEnabled = RetroIrisConfig.Sodium.TRAPDOOR_BLOCK_OCCLUSION.get();
        boolean solidLargeFaceEnabled = RetroIrisConfig.Sodium.SOLID_TRAPDOOR_OPTIMIZATION.get();
        if (!narrowEdgeEnabled && !solidLargeFaceEnabled) {
            return true;
        }

        if (state.getBlock() instanceof TrapDoorBlock) {
            boolean checkEdge = narrowEdgeEnabled
                    && SolidTrapdoorOcclusion.isStandardShapeTrapdoor(state)
                    && SolidTrapdoorOcclusion.isEdgeDirection(state, face);
            boolean checkBack = solidLargeFaceEnabled
                    && SolidTrapdoorOcclusion.isSolidStandardTrapdoorBackFace(state, face);
            if (!checkEdge && !checkBack) {
                return true;
            }
            this.cpos.set(
                    pos.getX() + face.getStepX(),
                    pos.getY() + face.getStepY(),
                    pos.getZ() + face.getStepZ()
            );
            BlockState neighbor = level.getBlockState(this.cpos);
            if ((checkEdge && SolidTrapdoorOcclusion.matchesNarrowEdgeNeighbor(state, neighbor))
                    || (checkBack && SolidTrapdoorOcclusion.matchesBackToBackSolidNeighbor(neighbor, face))) {
                return false;
            }
            return true;
        }

        if (solidLargeFaceEnabled && state.canOcclude()) {
            this.cpos.set(
                    pos.getX() + face.getStepX(),
                    pos.getY() + face.getStepY(),
                    pos.getZ() + face.getStepZ()
            );
            BlockState neighbor = level.getBlockState(this.cpos);
            if (neighbor.getBlock() instanceof TrapDoorBlock
                    && SolidTrapdoorOcclusion.isCoveredByFlushSolidTrapdoor(state, level, pos, neighbor, face)) {
                return false;
            }
        }

        return true;
    }
}
