package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FluidRenderer.class)
public abstract class FluidRendererWaterloggedMixin {
    @Shadow(remap = false)
    @Final
    private BlockPos.MutableBlockPos scratchPos;

    @Inject(
            method = "isFluidOccluded(Lnet/minecraft/world/level/BlockAndTintGetter;IIILnet/minecraft/core/Direction;Lnet/minecraft/world/level/material/Fluid;)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void retroiris$fixWaterloggedOcclusion(
            BlockAndTintGetter world,
            int x,
            int y,
            int z,
            Direction dir,
            Fluid fluid,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!RetroIrisConfig.Sodium.WATERLOGGED_FLUID_CULL_FIX.get()) {
            return;
        }
        if (world.getFluidState(this.scratchPos.set(
                x + dir.getStepX(),
                y + dir.getStepY(),
                z + dir.getStepZ()
        )).getType().isSame(fluid)) {
            cir.setReturnValue(true);
            return;
        }

        // 与原版 LiquidBlockRenderer.isFaceOccludedBySelf 一致，避免错用 isFaceSturdy 漏绘/重绘含水方块内部面
        BlockPos pos = this.scratchPos.set(x, y, z);
        BlockState state = world.getBlockState(pos);
        if (!state.canOcclude()) {
            cir.setReturnValue(false);
            return;
        }
        VoxelShape shape = state.getOcclusionShape(world, pos);
        cir.setReturnValue(Shapes.blockOccudes(Shapes.block(), shape, dir.getOpposite()));
    }
}
