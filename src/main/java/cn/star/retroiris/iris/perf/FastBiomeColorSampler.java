package cn.star.retroiris.iris.perf;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.phys.Vec3;

public final class FastBiomeColorSampler {
    private static final double[] GAUSSIAN_SAMPLE_KERNEL = {0.0D, 1.0D, 4.0D, 6.0D, 4.0D, 1.0D, 0.0D};
    private static final double INV_255 = 1.0D / 255.0D;

    @FunctionalInterface
    public interface IntColorFetcher {
        int fetch(int x, int y, int z);
    }

    @FunctionalInterface
    public interface ColorTransformer {
        Vec3 apply(Vec3 color);
    }

    private FastBiomeColorSampler() {
    }

    public static Vec3 sampleRgb24(Vec3 samplePos, IntColorFetcher fetcher) {
        int floorX = Mth.floor(samplePos.x);
        int floorY = Mth.floor(samplePos.y);
        int floorZ = Mth.floor(samplePos.z);

        double fracX = samplePos.x - floorX;
        double fracY = samplePos.y - floorY;
        double fracZ = samplePos.z - floorZ;

        double totalWeight = 0.0D;
        double sumR = 0.0D;
        double sumG = 0.0D;
        double sumB = 0.0D;

        boolean homogenous = true;
        int firstRgb = 0;
        boolean hasFirst = false;

        for (int dx = 0; dx < 6; dx++) {
            double wx = Mth.lerp(fracX, GAUSSIAN_SAMPLE_KERNEL[dx + 1], GAUSSIAN_SAMPLE_KERNEL[dx]);
            int bx = floorX - 2 + dx;
            for (int dy = 0; dy < 6; dy++) {
                double wy = Mth.lerp(fracY, GAUSSIAN_SAMPLE_KERNEL[dy + 1], GAUSSIAN_SAMPLE_KERNEL[dy]);
                double wxy = wx * wy;
                int by = floorY - 2 + dy;
                for (int dz = 0; dz < 6; dz++) {
                    double wz = Mth.lerp(fracZ, GAUSSIAN_SAMPLE_KERNEL[dz + 1], GAUSSIAN_SAMPLE_KERNEL[dz]);
                    double weight = wxy * wz;
                    int rgb = fetcher.fetch(bx, by, floorZ - 2 + dz);
                    if (!hasFirst) {
                        firstRgb = rgb;
                        hasFirst = true;
                    } else if (rgb != firstRgb) {
                        homogenous = false;
                    }
                    totalWeight += weight;
                    sumR += ((rgb >>> 16) & 255) * INV_255 * weight;
                    sumG += ((rgb >>> 8) & 255) * INV_255 * weight;
                    sumB += (rgb & 255) * INV_255 * weight;
                }
            }
        }

        if (homogenous) {
            return Vec3.fromRGB24(firstRgb);
        }
        double invTotal = 1.0D / totalWeight;
        return new Vec3(sumR * invTotal, sumG * invTotal, sumB * invTotal);
    }

    public static Vec3 sampleRgb24Transformed(Vec3 samplePos, IntColorFetcher fetcher, ColorTransformer transformer) {
        int floorX = Mth.floor(samplePos.x);
        int floorY = Mth.floor(samplePos.y);
        int floorZ = Mth.floor(samplePos.z);

        double fracX = samplePos.x - floorX;
        double fracY = samplePos.y - floorY;
        double fracZ = samplePos.z - floorZ;

        double totalWeight = 0.0D;
        double sumR = 0.0D;
        double sumG = 0.0D;
        double sumB = 0.0D;

        boolean homogenous = true;
        int firstRgb = 0;
        boolean hasFirst = false;

        int lastRgb = 0;
        Vec3 lastTransformed = null;

        for (int dx = 0; dx < 6; dx++) {
            double wx = Mth.lerp(fracX, GAUSSIAN_SAMPLE_KERNEL[dx + 1], GAUSSIAN_SAMPLE_KERNEL[dx]);
            int bx = floorX - 2 + dx;
            for (int dy = 0; dy < 6; dy++) {
                double wy = Mth.lerp(fracY, GAUSSIAN_SAMPLE_KERNEL[dy + 1], GAUSSIAN_SAMPLE_KERNEL[dy]);
                double wxy = wx * wy;
                int by = floorY - 2 + dy;
                for (int dz = 0; dz < 6; dz++) {
                    double wz = Mth.lerp(fracZ, GAUSSIAN_SAMPLE_KERNEL[dz + 1], GAUSSIAN_SAMPLE_KERNEL[dz]);
                    double weight = wxy * wz;
                    int rgb = fetcher.fetch(bx, by, floorZ - 2 + dz);
                    totalWeight += weight;

                    if (!hasFirst) {
                        firstRgb = rgb;
                        hasFirst = true;
                    } else if (homogenous && rgb != firstRgb) {
                        // 之前所有采样点都是 firstRgb，延迟到首次分歧时才转换并回填前序累加，确保同质时只调用 1 次 transformer
                        homogenous = false;
                        lastTransformed = transformer.apply(Vec3.fromRGB24(firstRgb));
                        lastRgb = firstRgb;
                        double prevWeight = totalWeight - weight;
                        sumR = lastTransformed.x * prevWeight;
                        sumG = lastTransformed.y * prevWeight;
                        sumB = lastTransformed.z * prevWeight;
                    }

                    if (!homogenous) {
                        if (rgb != lastRgb || lastTransformed == null) {
                            lastRgb = rgb;
                            lastTransformed = transformer.apply(Vec3.fromRGB24(rgb));
                        }
                        sumR += lastTransformed.x * weight;
                        sumG += lastTransformed.y * weight;
                        sumB += lastTransformed.z * weight;
                    }
                }
            }
        }

        if (homogenous) {
            return transformer.apply(Vec3.fromRGB24(firstRgb));
        }
        double invTotal = 1.0D / totalWeight;
        return new Vec3(sumR * invTotal, sumG * invTotal, sumB * invTotal);
    }

    public static Vec3 sampleSkyColor(Vec3 samplePos, BiomeManager biomeManager) {
        int floorX = Mth.floor(samplePos.x);
        int floorY = Mth.floor(samplePos.y);
        int floorZ = Mth.floor(samplePos.z);

        double fracX = samplePos.x - floorX;
        double fracY = samplePos.y - floorY;
        double fracZ = samplePos.z - floorZ;

        double totalWeight = 0.0D;
        double sumR = 0.0D;
        double sumG = 0.0D;
        double sumB = 0.0D;

        boolean homogenous = true;
        int firstRgb = 0;
        boolean hasFirst = false;

        for (int dx = 0; dx < 6; dx++) {
            double wx = Mth.lerp(fracX, GAUSSIAN_SAMPLE_KERNEL[dx + 1], GAUSSIAN_SAMPLE_KERNEL[dx]);
            int bx = floorX - 2 + dx;
            for (int dy = 0; dy < 6; dy++) {
                double wy = Mth.lerp(fracY, GAUSSIAN_SAMPLE_KERNEL[dy + 1], GAUSSIAN_SAMPLE_KERNEL[dy]);
                double wxy = wx * wy;
                int by = floorY - 2 + dy;
                for (int dz = 0; dz < 6; dz++) {
                    double wz = Mth.lerp(fracZ, GAUSSIAN_SAMPLE_KERNEL[dz + 1], GAUSSIAN_SAMPLE_KERNEL[dz]);
                    double weight = wxy * wz;
                    int rgb = biomeManager.getNoiseBiomeAtQuart(bx, by, floorZ - 2 + dz).value().getSkyColor();
                    if (!hasFirst) {
                        firstRgb = rgb;
                        hasFirst = true;
                    } else if (rgb != firstRgb) {
                        homogenous = false;
                    }
                    totalWeight += weight;
                    sumR += ((rgb >>> 16) & 255) * INV_255 * weight;
                    sumG += ((rgb >>> 8) & 255) * INV_255 * weight;
                    sumB += (rgb & 255) * INV_255 * weight;
                }
            }
        }

        if (homogenous) {
            return Vec3.fromRGB24(firstRgb);
        }
        double invTotal = 1.0D / totalWeight;
        return new Vec3(sumR * invTotal, sumG * invTotal, sumB * invTotal);
    }

    public static Vec3 sampleFogColor(Vec3 samplePos, ClientLevel level, float partialTicks) {
        BiomeManager biomeManager = level.getBiomeManager();
        DimensionSpecialEffects effects = level.effects();
        float brightness = Mth.clamp(Mth.cos(level.getTimeOfDay(partialTicks) * ((float) Math.PI * 2F)) * 2.0F + 0.5F, 0.0F, 1.0F);

        int floorX = Mth.floor(samplePos.x);
        int floorY = Mth.floor(samplePos.y);
        int floorZ = Mth.floor(samplePos.z);

        double fracX = samplePos.x - floorX;
        double fracY = samplePos.y - floorY;
        double fracZ = samplePos.z - floorZ;

        double totalWeight = 0.0D;
        double sumR = 0.0D;
        double sumG = 0.0D;
        double sumB = 0.0D;

        boolean homogenous = true;
        int firstRgb = 0;
        boolean hasFirst = false;

        int lastRgb = 0;
        Vec3 lastTransformed = null;

        for (int dx = 0; dx < 6; dx++) {
            double wx = Mth.lerp(fracX, GAUSSIAN_SAMPLE_KERNEL[dx + 1], GAUSSIAN_SAMPLE_KERNEL[dx]);
            int bx = floorX - 2 + dx;
            for (int dy = 0; dy < 6; dy++) {
                double wy = Mth.lerp(fracY, GAUSSIAN_SAMPLE_KERNEL[dy + 1], GAUSSIAN_SAMPLE_KERNEL[dy]);
                double wxy = wx * wy;
                int by = floorY - 2 + dy;
                for (int dz = 0; dz < 6; dz++) {
                    double wz = Mth.lerp(fracZ, GAUSSIAN_SAMPLE_KERNEL[dz + 1], GAUSSIAN_SAMPLE_KERNEL[dz]);
                    double weight = wxy * wz;
                    int rgb = biomeManager.getNoiseBiomeAtQuart(bx, by, floorZ - 2 + dz).value().getFogColor();
                    totalWeight += weight;

                    if (!hasFirst) {
                        firstRgb = rgb;
                        hasFirst = true;
                    } else if (homogenous && rgb != firstRgb) {
                        homogenous = false;
                        lastTransformed = effects.getBrightnessDependentFogColor(Vec3.fromRGB24(firstRgb), brightness);
                        lastRgb = firstRgb;
                        double prevWeight = totalWeight - weight;
                        sumR = lastTransformed.x * prevWeight;
                        sumG = lastTransformed.y * prevWeight;
                        sumB = lastTransformed.z * prevWeight;
                    }

                    if (!homogenous) {
                        if (rgb != lastRgb || lastTransformed == null) {
                            lastRgb = rgb;
                            lastTransformed = effects.getBrightnessDependentFogColor(Vec3.fromRGB24(rgb), brightness);
                        }
                        sumR += lastTransformed.x * weight;
                        sumG += lastTransformed.y * weight;
                        sumB += lastTransformed.z * weight;
                    }
                }
            }
        }

        if (homogenous) {
            return effects.getBrightnessDependentFogColor(Vec3.fromRGB24(firstRgb), brightness);
        }
        double invTotal = 1.0D / totalWeight;
        return new Vec3(sumR * invTotal, sumG * invTotal, sumB * invTotal);
    }
}
