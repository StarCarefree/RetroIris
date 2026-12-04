package cn.star.retroiris.core.steganography;

import cn.star.retroiris.iris.realtime.RealtimeSettingsManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.shaderpack.ShaderPack;
import net.irisshaders.iris.shaderpack.option.values.MutableOptionValues;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ScreenshotSettingsCodec {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final byte[] MAGIC = {'R', 'I', 'S', 'S'};
    private static final int HEADER_BYTES = 8;

    private ScreenshotSettingsCodec() {
    }

    public static void encodeActiveSettings(NativeImage image) {
        if (image == null || image.format() != NativeImage.Format.RGBA) {
            return;
        }
        String payloadText = captureCurrentSettingsString();
        if (payloadText == null || payloadText.isEmpty()) {
            return;
        }
        byte[] payload = payloadText.getBytes(StandardCharsets.UTF_8);
        int totalBytes = HEADER_BYTES + payload.length;
        long totalBits = (long) totalBytes * 8L;
        long capacityBits = (long) image.getWidth() * (long) image.getHeight() * 3L;
        if (totalBits > capacityBits) {
            LOGGER.warn("[RetroIris] Screenshot {}x{} too small for shader settings ({} bytes)", image.getWidth(), image.getHeight(), payload.length);
            return;
        }

        byte[] packet = new byte[totalBytes];
        System.arraycopy(MAGIC, 0, packet, 0, MAGIC.length);
        int len = payload.length;
        packet[4] = (byte) ((len >>> 24) & 0xFF);
        packet[5] = (byte) ((len >>> 16) & 0xFF);
        packet[6] = (byte) ((len >>> 8) & 0xFF);
        packet[7] = (byte) (len & 0xFF);
        System.arraycopy(payload, 0, packet, HEADER_BYTES, payload.length);

        writeBits(image, packet);
    }

    public static Properties decodeFromPng(Path pngPath) {
        try (InputStream in = Files.newInputStream(pngPath);
             NativeImage image = NativeImage.read(NativeImage.Format.RGBA, in)) {
            int width = image.getWidth();
            int height = image.getHeight();
            long capacityBits = (long) width * (long) height * 3L;
            if (capacityBits < HEADER_BYTES * 8L) {
                return null;
            }

            byte[] header = new byte[HEADER_BYTES];
            readBits(image, header, 0, HEADER_BYTES);
            for (int i = 0; i < MAGIC.length; i++) {
                if (header[i] != MAGIC[i]) {
                    return null;
                }
            }

            int payloadLength = ((header[4] & 0xFF) << 24)
                    | ((header[5] & 0xFF) << 16)
                    | ((header[6] & 0xFF) << 8)
                    | (header[7] & 0xFF);
            long maxPayload = (capacityBits / 8L) - HEADER_BYTES;
            if (payloadLength <= 0 || payloadLength > maxPayload) {
                return null;
            }

            byte[] payload = new byte[payloadLength];
            readBits(image, payload, HEADER_BYTES, payloadLength);

            Properties props = new Properties();
            props.load(new StringReader(new String(payload, StandardCharsets.UTF_8)));
            return props;
        } catch (IOException e) {
            LOGGER.warn("[RetroIris] Failed to decode shader settings from PNG {}: {}", pngPath, e.getMessage());
            return null;
        }
    }

    private static String captureCurrentSettingsString() {
        ShaderPack pack = Iris.getCurrentPack().orElse(null);
        if (pack == null) {
            return null;
        }
        MutableOptionValues values = pack.getShaderPackOptions().getOptionValues().mutableCopy();
        Properties props = new Properties();
        values.getBooleanValues().forEach((k, v) -> props.setProperty(k, Boolean.toString(v)));
        values.getStringValues().forEach(props::setProperty);
        RealtimeSettingsManager.appendLiveValues(props);
        if (props.isEmpty()) {
            return null;
        }
        StringWriter writer = new StringWriter();
        try {
            props.store(writer, "RetroIris");
        } catch (IOException ignored) {
            return null;
        }
        return writer.toString();
    }

    private static void writeBits(NativeImage image, byte[] data) {
        int width = image.getWidth();
        int height = image.getHeight();
        int bitIndex = 0;
        int totalBits = data.length * 8;

        for (int y = 0; y < height && bitIndex < totalBits; y++) {
            for (int x = 0; x < width && bitIndex < totalBits; x++) {
                int pixel = image.getPixelRGBA(x, y);
                for (int channel = 0; channel < 3 && bitIndex < totalBits; channel++) {
                    int shift = channel * 8;
                    int bit = (data[bitIndex >> 3] >>> (7 - (bitIndex & 7))) & 1;
                    pixel = (pixel & ~(1 << shift)) | (bit << shift);
                    bitIndex++;
                }
                image.setPixelRGBA(x, y, pixel);
            }
        }
    }

    private static void readBits(NativeImage image, byte[] out, int byteOffset, int byteLength) {
        int width = image.getWidth();
        int height = image.getHeight();
        int startBit = byteOffset * 8;
        int endBit = (byteOffset + byteLength) * 8;
        int bitPos = 0;

        for (int y = 0; y < height && bitPos < endBit; y++) {
            for (int x = 0; x < width && bitPos < endBit; x++) {
                int pixel = image.getPixelRGBA(x, y);
                for (int channel = 0; channel < 3 && bitPos < endBit; channel++) {
                    if (bitPos >= startBit) {
                        int relBit = bitPos - startBit;
                        int bit = (pixel >>> (channel * 8)) & 1;
                        out[relBit >> 3] |= (byte) (bit << (7 - (relBit & 7)));
                    }
                    bitPos++;
                }
            }
        }
    }
}
