package cn.star.retroiris.iris.perf;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ShadowEntityCullerTest {
    @Test
    void texelFootprintRespectsGuardsAndThresholds() {
        // texelSize = (2 * 128) / 1024 = 0.25 格; minTexels=2 => 阈值 0.50
        assertTrue(ShadowEntityCuller.shouldCullByTexelFootprint(0.25D, 20.0D * 20.0D, 16, 2, 128.0F, 1024, true));
        assertFalse(ShadowEntityCuller.shouldCullByTexelFootprint(0.55D, 20.0D * 20.0D, 16, 2, 128.0F, 1024, true));

        // 2048 贴图 texelSize = 0.125 格; 0.25 >= 0.25 不应裁剪，0.20 应裁剪
        assertFalse(ShadowEntityCuller.shouldCullByTexelFootprint(0.25D, 20.0D * 20.0D, 16, 2, 128.0F, 2048, true));
        assertTrue(ShadowEntityCuller.shouldCullByTexelFootprint(0.20D, 20.0D * 20.0D, 16, 2, 128.0F, 2048, true));

        // 距离未超 minDistance 不裁剪（含边界等于）
        assertFalse(ShadowEntityCuller.shouldCullByTexelFootprint(0.25D, 16.0D * 16.0D, 16, 2, 128.0F, 1024, true));
        // 非正交阴影（fov != null）、minTexels == 0 或大实体均不裁剪
        assertFalse(ShadowEntityCuller.shouldCullByTexelFootprint(0.25D, 30.0D * 30.0D, 16, 2, 128.0F, 1024, false));
        assertFalse(ShadowEntityCuller.shouldCullByTexelFootprint(0.25D, 30.0D * 30.0D, 16, 0, 128.0F, 1024, true));
        assertFalse(ShadowEntityCuller.shouldCullByTexelFootprint(1.85D, 30.0D * 30.0D, 16, 8, 512.0F, 512, true));
    }

    @Test
    void zeroSkyLightBoxShortCircuitsAndChecksBoundaries() {
        List<String> calls = new ArrayList<>();
        // 顶部中心即存在天空光，必须在第 1 次查询后立刻短路返回 false
        boolean openSky = ShadowEntityCuller.isZeroSkyLightBox((x, y, z) -> {
            calls.add(x + "," + y + "," + z);
            return 15;
        }, 1.1D, 64.0D, 2.1D, 1.9D, 65.8D, 2.9D);
        assertFalse(openSky);
        assertEquals(1, calls.size());

        // 底部中心有光（例如门洞/阶梯上方遮挡但脚下漏光）返回 false
        assertFalse(ShadowEntityCuller.isZeroSkyLightBox((x, y, z) -> y == 64 ? 3 : 0,
                1.1D, 64.0D, 2.1D, 1.9D, 65.8D, 2.9D));

        // 整数边界 maxX=5.0 应当偏移收缩到 x=4，而非跨界采到 x=5
        List<int[]> probed = new ArrayList<>();
        boolean zeroInside = ShadowEntityCuller.isZeroSkyLightBox((x, y, z) -> {
            probed.add(new int[]{x, y, z});
            return x >= 5 ? 12 : 0;
        }, 4.2D, 30.0D, 4.2D, 5.0D, 31.8D, 5.0D);
        assertTrue(zeroInside);
        assertTrue(probed.stream().allMatch(p -> p[0] <= 4 && p[2] <= 4));

        // 仅其中一个顶角有光（floor(31.8) == 31），必须返回 false
        assertFalse(ShadowEntityCuller.isZeroSkyLightBox((x, y, z) -> (x == 5 && y == 31 && z == 5) ? 1 : 0,
                4.2D, 30.0D, 4.2D, 5.8D, 31.8D, 5.8D));
    }

    @Test
    void noOpVertexConsumerChainsWithoutThrowing() {
        VertexConsumer consumer = NoOpVertexConsumer.INSTANCE;
        consumer.defaultColor(255, 255, 255, 255);
        VertexConsumer chained = consumer
                .vertex(1.0D, 2.0D, 3.0D)
                .color(255, 255, 255, 255)
                .color(1.0F, 1.0F, 1.0F, 1.0F)
                .color(0xFFFFFFFF)
                .uv(0.5F, 0.5F)
                .overlayCoords(0, 10)
                .overlayCoords(0)
                .uv2(240, 240)
                .uv2(240)
                .normal(0.0F, 1.0F, 0.0F);
        assertSame(consumer, chained);
        chained.endVertex();
        consumer.vertex(new Matrix4f(), 0.0F, 0.0F, 0.0F)
                .normal(new Matrix3f(), 0.0F, 1.0F, 0.0F)
                .endVertex();
        consumer.vertex(0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0, 240, 0.0F, 1.0F, 0.0F);
        consumer.unsetDefaultColor();
    }
}
