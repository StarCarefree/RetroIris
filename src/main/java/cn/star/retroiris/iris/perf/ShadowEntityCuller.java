package cn.star.retroiris.iris.perf;

import cn.star.retroiris.config.RetroIrisConfig;
import net.irisshaders.batchedentityrendering.impl.WrappableRenderType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;

public final class ShadowEntityCuller {
    public static final double LARGE_ENTITY_MAX_EXTENT = 1.8D;

    @FunctionalInterface
    public interface SkyLightSampler {
        int sample(int x, int y, int z);
    }

    private ShadowEntityCuller() {
    }

    public static boolean isEntityCullingEnabled() {
        return RetroIrisConfig.IrisPerf.SHADOW_ENTITY_SKIP_ZERO_SKY_LIGHT.get()
                || RetroIrisConfig.IrisPerf.SHADOW_ENTITY_MIN_TEXELS.get() > 0;
    }

    public static boolean isGlintRenderType(RenderType renderType) {
        if (renderType == null) {
            return false;
        }
        RenderType base = renderType;
        for (int i = 0; i < 8 && base instanceof WrappableRenderType wrappable; i++) {
            RenderType next = wrappable.unwrap();
            if (next == null || next == base) {
                break;
            }
            base = next;
        }
        return base == RenderType.glint()
                || base == RenderType.glintDirect()
                || base == RenderType.glintTranslucent()
                || base == RenderType.armorGlint()
                || base == RenderType.armorEntityGlint()
                || base == RenderType.entityGlint()
                || base == RenderType.entityGlintDirect();
    }

    public static boolean shouldCullByTexelFootprint(
            double maxExtent,
            double distSq,
            int minDistance,
            int minTexels,
            float halfPlaneLength,
            int resolution,
            boolean isOrthogonal
    ) {
        if (minTexels <= 0 || !isOrthogonal || halfPlaneLength <= 0.0F || resolution <= 0) {
            return false;
        }
        if (!Double.isFinite(maxExtent) || maxExtent <= 0.0D || maxExtent > LARGE_ENTITY_MAX_EXTENT) {
            return false;
        }
        double minDistSq = (double) minDistance * minDistance;
        if (distSq <= minDistSq) {
            return false;
        }
        double texelSize = (2.0D * halfPlaneLength) / resolution;
        return maxExtent < texelSize * minTexels;
    }

    public static boolean isZeroSkyLightBox(
            SkyLightSampler sampler,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ
    ) {
        int topY = Mth.floor(maxY);
        int midX = Mth.floor((minX + maxX) * 0.5D);
        int midZ = Mth.floor((minZ + maxZ) * 0.5D);
        if (sampler.sample(midX, topY, midZ) > 0) {
            return false;
        }
        int lowY = Mth.floor(minY + 0.1D);
        if (lowY != topY && sampler.sample(midX, lowY, midZ) > 0) {
            return false;
        }
        int minBx = Mth.floor(minX);
        int maxBx = Mth.floor(Math.max(minX, maxX - 1.0e-4D));
        int minBz = Mth.floor(minZ);
        int maxBz = Mth.floor(Math.max(minZ, maxZ - 1.0e-4D));
        if (sampler.sample(minBx, topY, minBz) > 0) {
            return false;
        }
        if (maxBx != minBx && sampler.sample(maxBx, topY, minBz) > 0) {
            return false;
        }
        if (maxBz != minBz && sampler.sample(minBx, topY, maxBz) > 0) {
            return false;
        }
        return maxBx == minBx || maxBz == minBz || sampler.sample(maxBx, topY, maxBz) == 0;
    }

    // 热路径直接传 level + 复用 BlockPos，避免每实体分配 lambda 闭包
    private static boolean isZeroSkyLightBox(ClientLevel level, BlockPos.MutableBlockPos pos, AABB bb) {
        int topY = Mth.floor(bb.maxY);
        int midX = Mth.floor((bb.minX + bb.maxX) * 0.5D);
        int midZ = Mth.floor((bb.minZ + bb.maxZ) * 0.5D);
        if (level.getBrightness(LightLayer.SKY, pos.set(midX, topY, midZ)) > 0) {
            return false;
        }
        int lowY = Mth.floor(bb.minY + 0.1D);
        if (lowY != topY && level.getBrightness(LightLayer.SKY, pos.set(midX, lowY, midZ)) > 0) {
            return false;
        }
        int minBx = Mth.floor(bb.minX);
        int maxBx = Mth.floor(Math.max(bb.minX, bb.maxX - 1.0e-4D));
        int minBz = Mth.floor(bb.minZ);
        int maxBz = Mth.floor(Math.max(bb.minZ, bb.maxZ - 1.0e-4D));
        if (level.getBrightness(LightLayer.SKY, pos.set(minBx, topY, minBz)) > 0) {
            return false;
        }
        if (maxBx != minBx && level.getBrightness(LightLayer.SKY, pos.set(maxBx, topY, minBz)) > 0) {
            return false;
        }
        if (maxBz != minBz && level.getBrightness(LightLayer.SKY, pos.set(minBx, topY, maxBz)) > 0) {
            return false;
        }
        return maxBx == minBx || maxBz == minBz
                || level.getBrightness(LightLayer.SKY, pos.set(maxBx, topY, maxBz)) == 0;
    }

    public static boolean shouldCullShadowEntity(
            Entity entity,
            ClientLevel level,
            double camX,
            double camY,
            double camZ,
            boolean packHasVoxelization,
            boolean isOrthogonal,
            float halfPlaneLength,
            int resolution,
            BlockPos.MutableBlockPos scratchPos
    ) {
        if (entity == null || packHasVoxelization
                || entity instanceof Player
                || entity instanceof PartEntity<?>
                || entity instanceof EnderDragon
                || entity instanceof WitherBoss) {
            return false;
        }
        AABB bb = entity.getBoundingBoxForCulling();
        if (bb == null) {
            return false;
        }
        double maxExtent = Math.max(bb.getXsize(), Math.max(bb.getYsize(), bb.getZsize()));
        if (!Double.isFinite(maxExtent) || maxExtent > LARGE_ENTITY_MAX_EXTENT) {
            return false;
        }
        double dx = (bb.minX + bb.maxX) * 0.5D - camX;
        double dy = (bb.minY + bb.maxY) * 0.5D - camY;
        double dz = (bb.minZ + bb.maxZ) * 0.5D - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        int minDist = RetroIrisConfig.IrisPerf.SHADOW_ENTITY_CULL_MIN_DISTANCE.get();
        if (shouldCullByTexelFootprint(
                maxExtent,
                distSq,
                minDist,
                RetroIrisConfig.IrisPerf.SHADOW_ENTITY_MIN_TEXELS.get(),
                halfPlaneLength,
                resolution,
                isOrthogonal
        )) {
            return true;
        }
        return RetroIrisConfig.IrisPerf.SHADOW_ENTITY_SKIP_ZERO_SKY_LIGHT.get()
                && level != null
                && level.dimensionType().hasSkyLight()
                && distSq > (double) minDist * minDist
                && isZeroSkyLightBox(level, scratchPos, bb);
    }
}
