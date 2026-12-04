package cn.star.retroiris.iris.fixes;

import net.irisshaders.iris.vertices.NormI8;
import net.irisshaders.iris.vertices.NormalHelper;
import net.irisshaders.iris.vertices.views.TriView;
import org.joml.Vector3f;

import java.lang.reflect.Field;

public final class DegenerateTangentHelper {
    public static final int FALLBACK_ZERO_TANGENT = NormI8.pack(0.0F, 0.0F, 0.0F, 1.0F);
    private static final ThreadLocal<ShiftedQuadTriView> SHIFTED_VIEW =
            ThreadLocal.withInitial(ShiftedQuadTriView::new);
    private static final ClassValue<BufferBuilderFields> BUFFER_BUILDER_FIELDS = new ClassValue<>() {
        @Override
        protected BufferBuilderFields computeValue(Class<?> type) {
            return resolveFields(type);
        }
    };

    private DegenerateTangentHelper() {
    }

    public static TriView shiftQuadVertices(TriView quad) {
        return new ShiftedQuadTriView(quad);
    }

    public static int recomputeShiftedOrZero(float normalX, float normalY, float normalZ, TriView quad) {
        if (quad == null) {
            return FALLBACK_ZERO_TANGENT;
        }
        ShiftedQuadTriView shifted = SHIFTED_VIEW.get();
        shifted.delegate = quad;
        int tangent;
        try {
            tangent = NormalHelper.computeTangent(normalX, normalY, normalZ, shifted);
        } finally {
            shifted.delegate = null;
        }
        return tangent == -1 ? FALLBACK_ZERO_TANGENT : tangent;
    }

    public static int recomputeBufferBuilderOrZero(Object bufferBuilder) {
        if (bufferBuilder == null) {
            return FALLBACK_ZERO_TANGENT;
        }
        BufferBuilderFields fields = BUFFER_BUILDER_FIELDS.get(bufferBuilder.getClass());
        if (fields == null) {
            return FALLBACK_ZERO_TANGENT;
        }
        try {
            Vector3f normal = (Vector3f) fields.normalField.get(bufferBuilder);
            TriView polygon = (TriView) fields.polygonField.get(bufferBuilder);
            if (normal == null || polygon == null) {
                return FALLBACK_ZERO_TANGENT;
            }
            return recomputeShiftedOrZero(normal.x, normal.y, normal.z, polygon);
        } catch (IllegalAccessException e) {
            return FALLBACK_ZERO_TANGENT;
        }
    }

    private static BufferBuilderFields resolveFields(Class<?> type) {
        Field normalField = null;
        Field polygonField = null;
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (normalField == null && "normal".equals(f.getName()) && Vector3f.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    normalField = f;
                } else if (polygonField == null && "polygon".equals(f.getName()) && TriView.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    polygonField = f;
                }
            }
            if (normalField != null && polygonField != null) {
                return new BufferBuilderFields(normalField, polygonField);
            }
        }
        return null;
    }

    private record BufferBuilderFields(Field normalField, Field polygonField) {
    }

    private static final class ShiftedQuadTriView implements TriView {
        private TriView delegate;

        private ShiftedQuadTriView() {
        }

        private ShiftedQuadTriView(TriView delegate) {
            this.delegate = delegate;
        }

        private static int mapIndex(int index) {
            return (index + 2) & 3;
        }

        @Override
        public float x(int index) {
            return delegate.x(mapIndex(index));
        }

        @Override
        public float y(int index) {
            return delegate.y(mapIndex(index));
        }

        @Override
        public float z(int index) {
            return delegate.z(mapIndex(index));
        }

        @Override
        public float u(int index) {
            return delegate.u(mapIndex(index));
        }

        @Override
        public float v(int index) {
            return delegate.v(mapIndex(index));
        }
    }
}
