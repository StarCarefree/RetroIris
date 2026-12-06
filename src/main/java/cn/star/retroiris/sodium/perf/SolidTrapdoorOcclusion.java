package cn.star.retroiris.sodium.perf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.Shapes;

public final class SolidTrapdoorOcclusion {
    private SolidTrapdoorOcclusion() {
    }

    public static boolean isStandardShapeTrapdoor(BlockState state) {
        return SolidTrapdoorClassifier.isStandardShapeTrapdoor(state.getBlock());
    }

    public static boolean isEdgeDirection(BlockState state, Direction face) {
        if (!state.getValue(TrapDoorBlock.OPEN)) {
            return face.getAxis().isHorizontal();
        }
        Direction facing = state.getValue(TrapDoorBlock.FACING);
        return face.getAxis() != facing.getAxis();
    }

    public static boolean matchesNarrowEdgeNeighbor(BlockState selfState, BlockState adjState) {
        // 严格同方块匹配，防止不同 Mod 活板门边框材质或双层着色差异导致漏缝与 Z-fighting
        if (selfState.getBlock() != adjState.getBlock()
                || selfState.getValue(TrapDoorBlock.OPEN) != adjState.getValue(TrapDoorBlock.OPEN)) {
            return false;
        }
        if (selfState.getValue(TrapDoorBlock.OPEN)) {
            return selfState.getValue(TrapDoorBlock.FACING) == adjState.getValue(TrapDoorBlock.FACING);
        }
        return selfState.getValue(TrapDoorBlock.HALF) == adjState.getValue(TrapDoorBlock.HALF);
    }

    public static Direction getFlushSide(BlockState trapdoorState) {
        if (!trapdoorState.getValue(TrapDoorBlock.OPEN)) {
            return trapdoorState.getValue(TrapDoorBlock.HALF) == Half.BOTTOM ? Direction.DOWN : Direction.UP;
        }
        return trapdoorState.getValue(TrapDoorBlock.FACING).getOpposite();
    }

    public static boolean isSolidStandardTrapdoorBackFace(BlockState selfState, Direction face) {
        return SolidTrapdoorClassifier.isSolidStandardTrapdoor(selfState.getBlock())
                && getFlushSide(selfState) == face;
    }

    public static boolean matchesBackToBackSolidNeighbor(BlockState adjState, Direction face) {
        return SolidTrapdoorClassifier.isSolidStandardTrapdoor(adjState.getBlock())
                && getFlushSide(adjState) == face.getOpposite();
    }

    public static boolean isCoveredByFlushSolidTrapdoor(
            BlockState selfState,
            BlockGetter level,
            BlockPos pos,
            BlockState adjState,
            Direction face
    ) {
        // Forge 1.20.1 的 supportsExternalFaceHiding 在客户端对 solid 层方块返回 false 且会分配 RandomSource，常规满面遮挡直接对齐 Embeddium 主路径
        return SolidTrapdoorClassifier.isSolidStandardTrapdoor(adjState.getBlock())
                && getFlushSide(adjState) == face.getOpposite()
                && selfState.canOcclude()
                && selfState.getFaceOcclusionShape(level, pos, face) == Shapes.block();
    }

    static boolean shouldDrawSide(
            boolean original,
            BlockState selfState,
            BlockGetter level,
            BlockPos pos,
            Direction face,
            BlockState adjState,
            boolean narrowEdgeEnabled,
            boolean solidLargeFaceEnabled
    ) {
        if (!original || (!narrowEdgeEnabled && !solidLargeFaceEnabled)) {
            return original;
        }
        if (selfState.getBlock() instanceof TrapDoorBlock) {
            boolean checkEdge = narrowEdgeEnabled
                    && isStandardShapeTrapdoor(selfState)
                    && isEdgeDirection(selfState, face);
            boolean checkBack = solidLargeFaceEnabled
                    && isSolidStandardTrapdoorBackFace(selfState, face);
            if (!checkEdge && !checkBack) {
                return original;
            }
            if ((checkEdge && matchesNarrowEdgeNeighbor(selfState, adjState))
                    || (checkBack && matchesBackToBackSolidNeighbor(adjState, face))) {
                return false;
            }
            return original;
        }
        if (solidLargeFaceEnabled
                && selfState.canOcclude()
                && adjState.getBlock() instanceof TrapDoorBlock
                && isCoveredByFlushSolidTrapdoor(selfState, level, pos, adjState, face)) {
            return false;
        }
        return original;
    }
}
