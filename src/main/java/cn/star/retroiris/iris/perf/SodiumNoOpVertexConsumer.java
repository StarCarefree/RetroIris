package cn.star.retroiris.iris.perf;

import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.caffeinemc.mods.sodium.api.vertex.format.VertexFormatDescription;
import org.lwjgl.system.MemoryStack;

final class SodiumNoOpVertexConsumer extends NoOpVertexConsumer implements VertexBufferWriter {
    static final SodiumNoOpVertexConsumer INSTANCE = new SodiumNoOpVertexConsumer();

    private SodiumNoOpVertexConsumer() {
    }

    @Override
    public void push(MemoryStack stack, long ptr, int count, VertexFormatDescription format) {
    }
}
