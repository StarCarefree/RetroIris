package cn.star.retroiris.iris.fixes;

import net.irisshaders.iris.gl.texture.PixelFormat;
import net.irisshaders.iris.gl.texture.PixelType;

public final class RawTextureValidator {
    private RawTextureValidator() {
    }

    public static void validate(byte[] content, PixelFormat pixelFormat, PixelType pixelType, int sizeX, int sizeY, int sizeZ) {
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
            throw new IllegalArgumentException(
                    "Invalid raw custom texture dimensions: " + sizeX + "x" + sizeY + "x" + sizeZ);
        }
        int bytesPerPixel = computeBytesPerPixel(pixelFormat, pixelType);
        long expectedBytes = (long) sizeX * (long) sizeY * (long) sizeZ * (long) bytesPerPixel;
        if (content == null || content.length < expectedBytes) {
            int actual = content == null ? 0 : content.length;
            throw new IllegalArgumentException(
                    "Raw custom texture data is smaller than expected ("
                            + sizeX + "x" + sizeY + "x" + sizeZ + ", format=" + pixelFormat
                            + ", type=" + pixelType + "): expected at least " + expectedBytes
                            + " bytes, got " + actual + " bytes");
        }
    }

    private static int computeBytesPerPixel(PixelFormat format, PixelType type) {
        return switch (type) {
            case UNSIGNED_BYTE_3_3_2, UNSIGNED_BYTE_2_3_3_REV -> 1;
            case UNSIGNED_SHORT_5_6_5, UNSIGNED_SHORT_5_6_5_REV,
                    UNSIGNED_SHORT_4_4_4_4, UNSIGNED_SHORT_4_4_4_4_REV,
                    UNSIGNED_SHORT_5_5_5_1, UNSIGNED_SHORT_1_5_5_5_REV -> 2;
            case UNSIGNED_INT_8_8_8_8, UNSIGNED_INT_8_8_8_8_REV,
                    UNSIGNED_INT_10_10_10_2, UNSIGNED_INT_2_10_10_10_REV -> 4;
            case BYTE, UNSIGNED_BYTE -> componentCount(format);
            case SHORT, UNSIGNED_SHORT, HALF_FLOAT -> 2 * componentCount(format);
            case INT, UNSIGNED_INT, FLOAT -> 4 * componentCount(format);
        };
    }

    private static int componentCount(PixelFormat format) {
        return switch (format) {
            case RED, RED_INTEGER -> 1;
            case RG, RG_INTEGER -> 2;
            case RGB, BGR, RGB_INTEGER, BGR_INTEGER -> 3;
            case RGBA, BGRA, RGBA_INTEGER, BGRA_INTEGER -> 4;
        };
    }
}
