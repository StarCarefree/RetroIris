package cn.star.retroiris.mixin.sodium.fixes;

import cn.star.retroiris.config.RetroIrisConfig;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "me.jellysquid.mods.sodium.client.model.light.smooth.AoFaceData")
public abstract class AoFaceDataLightFixMixin {
    @ModifyReturnValue(method = "calculateCornerBrightness(IIIIZZZZ)I", at = @At("RETURN"), remap = false)
    private static int retroiris$separateSkyAndBlockLightAverage(
            int original,
            int a, int b, int c, int d,
            boolean aEmissive, boolean bEmissive, boolean cEmissive, boolean dEmissive
    ) {
        if (!RetroIrisConfig.Sodium.LIGHT_SOURCE_AO_FIX.get()) {
            return original;
        }

        int aBl = aEmissive ? 0xF0 : (a & 0xFF);
        int bBl = bEmissive ? 0xF0 : (b & 0xFF);
        int cBl = cEmissive ? 0xF0 : (c & 0xFF);
        int dBl = dEmissive ? 0xF0 : (d & 0xFF);

        int aSl = aEmissive ? 0xF0 : ((a >>> 16) & 0xFF);
        int bSl = bEmissive ? 0xF0 : ((b >>> 16) & 0xFF);
        int cSl = cEmissive ? 0xF0 : ((c >>> 16) & 0xFF);
        int dSl = dEmissive ? 0xF0 : ((d >>> 16) & 0xFF);

        // 分别对 BlockLight 和 SkyLight 做 0 值填充与平均，避免实心发光方块因 sl=0 拉低露天环境角点天空光
        int bl = retroiris$blendChannel(aBl, bBl, cBl, dBl);
        int sl = retroiris$blendChannel(aSl, bSl, cSl, dSl);
        return (sl << 16) | bl;
    }

    @Unique
    private static int retroiris$blendChannel(int a, int b, int c, int d) {
        if (a == 0 || b == 0 || c == 0 || d == 0) {
            int min = retroiris$minNonZero(
                    retroiris$minNonZero(a, b),
                    retroiris$minNonZero(c, d)
            );
            a = Math.max(a, min);
            b = Math.max(b, min);
            c = Math.max(c, min);
            d = Math.max(d, min);
        }
        return ((a + b + c + d) >> 2) & 0xFF;
    }

    @Unique
    private static int retroiris$minNonZero(int a, int b) {
        if (a == 0) {
            return b;
        }
        if (b == 0) {
            return a;
        }
        return Math.min(a, b);
    }
}
