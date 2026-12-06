package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FluidRenderer.class)
public abstract class FluidRendererWaterloggedMixin {
    @Shadow(remap = false)
    @Final
    private BlockPos.MutableBlockPos scratchPos;

    @WrapMethod(
            method = "isFluidOccluded(Lnet/minecraft/world/level/BlockAndTintGetter;IIILnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/Fluid;)Z",
            remap = false
    )
    private boolean retroiris$fixWaterloggedOcclusion(
            BlockAndTintGetter world,
            int x,
            int y,
            int z,
            Direction dir,
            Fluid fluid,
            Operation<Boolean> original
    ) {
        if (!RetroIrisConfig.Sodium.WATERLOGGED_FLUID_CULL_FIX.get()) {
            return original.call(world, x, y, z, dir, fluid);
        }
        if (world.getFluidState(this.scratchPos.set(
                x + dir.getStepX(),
                y + dir.getStepY(),
                z + dir.getStepZ()
        )).getType().isSame(fluid)) {
            return true;
        }

        // 与原版 LiquidBlockRenderer.isFaceOccludedBySelf 一致，避免错用 isFaceSturdy 漏绘/重绘含水方块内部面
        BlockPos pos = this.scratchPos.set(x, y, z);
        BlockState state = world.getBlockState(pos);
        if (!state.canOcclude()) {
            return false;
        }
        VoxelShape shape = state.getOcclusionShape(world, pos);
        if (shape == Shapes.empty()) {
            return false;
        }
        if (shape == Shapes.block()) {
            return true;
        }
        return Shapes.blockOccudes(Shapes.block(), shape, dir.getOpposite());
    }
}
