package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockOcclusionCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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
    private boolean retroiris$cullSharedVanillaTrapdoorEdge(
            boolean original,
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            Direction face
    ) {
        if (!original
                || !RetroIrisConfig.Sodium.TRAPDOOR_BLOCK_OCCLUSION.get()
                || !retroiris$isVanillaTrapdoor(state)
                || !retroiris$isEdgeDirection(state, face)) {
            return original;
        }

        this.cpos.set(
                pos.getX() + face.getStepX(),
                pos.getY() + face.getStepY(),
                pos.getZ() + face.getStepZ()
        );
        BlockState neighbor = level.getBlockState(this.cpos);
        if (!retroiris$isVanillaTrapdoor(neighbor)
                || state.getValue(BlockStateProperties.OPEN) != neighbor.getValue(BlockStateProperties.OPEN)) {
            return original;
        }

        if (state.getValue(BlockStateProperties.OPEN)) {
            if (state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                    != neighbor.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
                return original;
            }
        } else if (state.getValue(BlockStateProperties.HALF) != neighbor.getValue(BlockStateProperties.HALF)) {
            return original;
        }

        return false;
    }

    @Unique
    private static boolean retroiris$isEdgeDirection(BlockState state, Direction face) {
        if (!state.getValue(BlockStateProperties.OPEN)) {
            return face.getAxis().isHorizontal();
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        return face.getAxis() != facing.getAxis();
    }

    @Unique
    private static boolean retroiris$isVanillaTrapdoor(BlockState state) {
        return state.getBlock() instanceof TrapDoorBlock
                && "minecraft".equals(
                        state.getBlock().builtInRegistryHolder().key().location().getNamespace()
                );
    }
}
