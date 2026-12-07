package cn.star.retroiris.iris.perf;

import net.minecraft.util.CubicSampler;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class FastBiomeColorSamplerTest {
    @Test
    void homogenousSkyAndFogShortCircuitAndMatchVanilla() {
        int rgb = 0x78A7FF;
        Vec3 pos = new Vec3(12.34D, 16.75D, -45.12D);

        Vec3 vanillaSky = CubicSampler.gaussianSampleVec3(pos, (x, y, z) -> Vec3.fromRGB24(rgb));
        Vec3 fastSky = FastBiomeColorSampler.sampleRgb24(pos, (x, y, z) -> rgb);
        assertEquals(vanillaSky.x, fastSky.x, 1e-12);
        assertEquals(vanillaSky.y, fastSky.y, 1e-12);
        assertEquals(vanillaSky.z, fastSky.z, 1e-12);

        AtomicInteger transformCalls = new AtomicInteger();
        FastBiomeColorSampler.ColorTransformer nonlinear = c -> {
            transformCalls.incrementAndGet();
            return new Vec3(c.x * 0.65D + 0.02D, c.y * c.y * 0.8D, Math.sqrt(c.z) * 0.5D);
        };
        Vec3 vanillaFog = CubicSampler.gaussianSampleVec3(pos, (x, y, z) -> new Vec3(
                Vec3.fromRGB24(rgb).x * 0.65D + 0.02D,
                Vec3.fromRGB24(rgb).y * Vec3.fromRGB24(rgb).y * 0.8D,
                Math.sqrt(Vec3.fromRGB24(rgb).z) * 0.5D
        ));
        Vec3 fastFog = FastBiomeColorSampler.sampleRgb24Transformed(pos, (x, y, z) -> rgb, nonlinear);
        assertEquals(1, transformCalls.get(), "Homogenous region should invoke transformer exactly once");
        assertEquals(vanillaFog.x, fastFog.x, 1e-12);
        assertEquals(vanillaFog.y, fastFog.y, 1e-12);
        assertEquals(vanillaFog.z, fastFog.z, 1e-12);
    }

    @Test
    void multiBiomeBoundaryMatchesVanillaPrecision() {
        Vec3[] positions = {
                new Vec3(0.0D, 0.0D, 0.0D),
                new Vec3(12.87D, 15.13D, -7.42D),
                new Vec3(-103.25D, 31.99D, 48.01D)
        };
        FastBiomeColorSampler.IntColorFetcher checkerFetcher = (x, y, z) -> {
            int hash = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791);
            int idx = Math.floorMod(hash, 5);
            return switch (idx) {
                case 0 -> 0x78A7FF;
                case 1 -> 0x8DB360;
                case 2 -> 0xFF9966;
                case 3 -> 0x334455;
                default -> 0xC0D8FF;
            };
        };
        FastBiomeColorSampler.ColorTransformer nonlinear = c -> new Vec3(
                c.x * 0.72D + 0.03D,
                c.y * 0.61D + c.x * 0.1D,
                c.z * 0.85D + 0.05D
        );

        for (Vec3 pos : positions) {
            Vec3 expectedSky = CubicSampler.gaussianSampleVec3(
                    pos,
                    (x, y, z) -> Vec3.fromRGB24(checkerFetcher.fetch(x, y, z))
            );
            Vec3 actualSky = FastBiomeColorSampler.sampleRgb24(pos, checkerFetcher);
            assertEquals(expectedSky.x, actualSky.x, 1e-12);
            assertEquals(expectedSky.y, actualSky.y, 1e-12);
            assertEquals(expectedSky.z, actualSky.z, 1e-12);

            Vec3 expectedFog = CubicSampler.gaussianSampleVec3(
                    pos,
                    (x, y, z) -> nonlinear.apply(Vec3.fromRGB24(checkerFetcher.fetch(x, y, z)))
            );
            Vec3 actualFog = FastBiomeColorSampler.sampleRgb24Transformed(pos, checkerFetcher, nonlinear);
            assertEquals(expectedFog.x, actualFog.x, 1e-12);
            assertEquals(expectedFog.y, actualFog.y, 1e-12);
            assertEquals(expectedFog.z, actualFog.z, 1e-12);
        }
    }
}
