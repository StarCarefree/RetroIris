package cn.star.retroiris.mixin.sodium.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSection;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.GraphDirection;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import me.jellysquid.mods.sodium.client.render.chunk.occlusion.VisibilityEncoding;
import me.jellysquid.mods.sodium.client.render.viewport.Viewport;
import me.jellysquid.mods.sodium.client.util.collections.ReadQueue;
import me.jellysquid.mods.sodium.client.util.collections.WriteQueue;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OcclusionCuller.class)
public abstract class OcclusionCullerAngularMixin {
    @Unique
    private static final ThreadLocal<Boolean> retroiris$USE_OCCLUSION = new ThreadLocal<>();

    @Inject(
            method = "processQueue(Lme/jellysquid/mods/sodium/client/render/chunk/occlusion/OcclusionCuller$Visitor;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;FZILme/jellysquid/mods/sodium/client/util/collections/ReadQueue;Lme/jellysquid/mods/sodium/client/util/collections/WriteQueue;)V",
            at = @At("HEAD"),
            require = 0,
            remap = false
    )
    private static void retroiris$captureOcclusionMode(
            OcclusionCuller.Visitor visitor,
            Viewport viewport,
            float searchDistance,
            boolean useOcclusionCulling,
            int frame,
            ReadQueue<RenderSection> readQueue,
            WriteQueue<RenderSection> writeQueue,
            CallbackInfo ci
    ) {
        retroiris$USE_OCCLUSION.set(useOcclusionCulling);
    }

    @Inject(
            method = "processQueue(Lme/jellysquid/mods/sodium/client/render/chunk/occlusion/OcclusionCuller$Visitor;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;FZILme/jellysquid/mods/sodium/client/util/collections/ReadQueue;Lme/jellysquid/mods/sodium/client/util/collections/WriteQueue;)V",
            at = @At("RETURN"),
            require = 0,
            remap = false
    )
    private static void retroiris$clearOcclusionMode(
            OcclusionCuller.Visitor visitor,
            Viewport viewport,
            float searchDistance,
            boolean useOcclusionCulling,
            int frame,
            ReadQueue<RenderSection> readQueue,
            WriteQueue<RenderSection> writeQueue,
            CallbackInfo ci
    ) {
        retroiris$USE_OCCLUSION.remove();
    }

    @WrapOperation(
            method = "processQueue(Lme/jellysquid/mods/sodium/client/render/chunk/occlusion/OcclusionCuller$Visitor;Lme/jellysquid/mods/sodium/client/render/viewport/Viewport;FZILme/jellysquid/mods/sodium/client/util/collections/ReadQueue;Lme/jellysquid/mods/sodium/client/util/collections/WriteQueue;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lme/jellysquid/mods/sodium/client/render/chunk/occlusion/OcclusionCuller;getOutwardDirections(Lnet/minecraft/core/SectionPos;Lme/jellysquid/mods/sodium/client/render/chunk/RenderSection;)I"
            ),
            require = 0,
            remap = false
    )
    private static int retroiris$pruneAngularlyImpossiblePaths(
            SectionPos origin,
            RenderSection section,
            Operation<Integer> original
    ) {
        int mask = original.call(origin, section);
        if (mask == 0
                || !RetroIrisConfig.Sodium.ANGULAR_OCCLUSION_CULLING.get()
                || !Boolean.TRUE.equals(retroiris$USE_OCCLUSION.get())) {
            return mask;
        }

        int dx = Math.abs(section.getChunkX() - origin.getX());
        int dy = Math.abs(section.getChunkY() - origin.getY());
        int dz = Math.abs(section.getChunkZ() - origin.getZ());

        // 当另一轴位移比当前轴大至少 2 个区块时，从相机出发的视线斜率 > 1，不可能横穿当前轴两个相对面
        int blockedStraightAxes = 0;
        if (dy >= dx + 2 || dz >= dx + 2) {
            blockedStraightAxes |= (1 << GraphDirection.WEST) | (1 << GraphDirection.EAST);
        }
        if (dx >= dy + 2 || dz >= dy + 2) {
            blockedStraightAxes |= (1 << GraphDirection.DOWN) | (1 << GraphDirection.UP);
        }
        if (dx >= dz + 2 || dy >= dz + 2) {
            blockedStraightAxes |= (1 << GraphDirection.NORTH) | (1 << GraphDirection.SOUTH);
        }

        int candidate = mask & blockedStraightAxes;
        if (candidate != 0) {
            long visData = section.getVisibilityData();
            int incoming = section.getIncomingDirections();
            for (int outDir = 0; outDir < GraphDirection.COUNT; outDir++) {
                int outBit = 1 << outDir;
                if ((candidate & outBit) == 0) {
                    continue;
                }
                int nonOppositeIncoming = incoming & ~(1 << GraphDirection.opposite(outDir));
                if (nonOppositeIncoming == 0
                        || (VisibilityEncoding.getConnections(visData, nonOppositeIncoming) & outBit) == 0) {
                    mask &= ~outBit;
                }
            }
        }
        return mask;
    }
}
