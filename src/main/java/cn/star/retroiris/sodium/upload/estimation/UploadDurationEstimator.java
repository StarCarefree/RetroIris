package cn.star.retroiris.sodium.upload.estimation;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.AbstractMap;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

public final class UploadDurationEstimator extends ExpDecayLinear2DEstimator<Void> {
    private static final double NEW_DATA_RATIO = 0.05;
    private static final int INITIAL_SAMPLE_TARGET = 100;
    private static final int MIN_BATCH_SIZE = 100;
    private static final long INITIAL_UPLOAD_TIME_ESTIMATE = 100_000L;

    public UploadDurationEstimator() {
        super(NEW_DATA_RATIO, INITIAL_SAMPLE_TARGET, MIN_BATCH_SIZE, INITIAL_UPLOAD_TIME_ESTIMATE);
    }

    public long estimateUploadDuration(long size) {
        return this.predict(null, size);
    }

    private static final class VoidKeyMap<T> implements Map<Void, T> {
        private T value;

        @Override
        public int size() {
            return this.value == null ? 0 : 1;
        }

        @Override
        public boolean isEmpty() {
            return this.value == null;
        }

        @Override
        public boolean containsKey(Object key) {
            return key == null;
        }

        @Override
        public boolean containsValue(Object value) {
            return this.value != null && this.value.equals(value);
        }

        @Override
        public T get(Object key) {
            return key == null ? this.value : null;
        }

        @Override
        public @Nullable T put(Void key, T value) {
            T oldValue = this.value;
            this.value = value;
            return oldValue;
        }

        @Override
        public T remove(Object key) {
            if (key != null) {
                return null;
            }
            T oldValue = this.value;
            this.value = null;
            return oldValue;
        }

        @Override
        public void putAll(@NotNull Map<? extends Void, ? extends T> map) {
            if (map.containsKey(null)) {
                this.value = map.get(null);
            }
        }

        @Override
        public void clear() {
            this.value = null;
        }

        @Override
        public @NotNull Set<Void> keySet() {
            return this.value == null ? Set.of() : Collections.singleton(null);
        }

        @Override
        public @NotNull Collection<T> values() {
            return this.value == null ? Collections.emptyList() : Collections.singleton(this.value);
        }

        @Override
        public @NotNull Set<Entry<Void, T>> entrySet() {
            return this.value == null
                    ? Collections.emptySet()
                    : Collections.singleton(new AbstractMap.SimpleEntry<>(null, this.value));
        }
    }

    @Override
    protected <T> Map<Void, T> createMap() {
        return new VoidKeyMap<>();
    }
}
