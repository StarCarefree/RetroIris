package cn.star.retroiris.sodium.metrics;

import it.unimi.dsi.fastutil.longs.LongComparator;
import it.unimi.dsi.fastutil.longs.LongComparators;
import it.unimi.dsi.fastutil.longs.LongHeaps;
import it.unimi.dsi.fastutil.objects.Reference2LongArrayMap;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

public final class FrameTimeStatistics {
    private static final int SAMPLE_COUNT = 1000;
    private static final long REFRESH_INTERVAL_NS = 1_000_000_000L;

    public record Percentile(String name, int window, float p) {
    }

    private static final Percentile[] PERCENTILES = {
            new Percentile("p50", 200, 0.5f),
            new Percentile("p98", Integer.MAX_VALUE, 0.98f),
            new Percentile("p99.5", Integer.MAX_VALUE, 0.995f)
    };
    private static final Percentile[] CALCULATION_ORDER = computeCalculationOrder();
    private static final LongComparator HEAP_COMPARATOR = LongComparators.OPPOSITE_COMPARATOR;

    public static final FrameTimeStatistics INSTANCE = new FrameTimeStatistics();

    private final long[] samples = new long[SAMPLE_COUNT];
    private int writeIndex;
    private int sampleSize;
    private long[] heap;
    private volatile Reference2LongArrayMap<Percentile> cached;
    private long lastComputeAtNs;

    private FrameTimeStatistics() {
    }

    public Reference2LongArrayMap<Percentile> get() {
        long now = System.nanoTime();
        if (this.cached == null || now - this.lastComputeAtNs >= REFRESH_INTERVAL_NS) {
            this.cached = this.compute();
            this.lastComputeAtNs = now;
        }
        return this.cached;
    }

    public void logSample(long frameDuration) {
        this.samples[this.writeIndex] = frameDuration;
        this.writeIndex = (this.writeIndex + 1) % SAMPLE_COUNT;
        if (this.sampleSize < SAMPLE_COUNT) {
            this.sampleSize++;
        }
    }

    public void invalidate() {
        this.cached = null;
    }

    public String formatSummary() {
        Reference2LongArrayMap<Percentile> stats = this.get();
        if (stats == null || stats.isEmpty()) {
            return null;
        }
        double p50Ms = stats.getOrDefault(PERCENTILES[0], -1L) / 1_000_000.0;
        double p98Ms = stats.getOrDefault(PERCENTILES[1], -1L) / 1_000_000.0;
        double p995Ms = stats.getOrDefault(PERCENTILES[2], -1L) / 1_000_000.0;
        if (p50Ms < 0.0) {
            return null;
        }
        return String.format(Locale.ROOT, "RetroIris Frame: p50=%.2fms | p98=%.2fms | p99.5=%.2fms",
                p50Ms, p98Ms, p995Ms);
    }

    private Reference2LongArrayMap<Percentile> compute() {
        int sampleCount = this.sampleSize;
        if (sampleCount <= 0) {
            return null;
        }
        if (this.heap == null) {
            this.heap = new long[SAMPLE_COUNT];
        }

        Reference2LongArrayMap<Percentile> results = new Reference2LongArrayMap<>(PERCENTILES.length);
        for (Percentile percentile : PERCENTILES) {
            results.put(percentile, -1L);
        }

        int currentWindow = 0;
        int heapSize = 0;
        for (Percentile percentile : CALCULATION_ORDER) {
            int window = Math.min(percentile.window(), sampleCount);
            if (window > currentWindow) {
                this.copyMostRecentSamples(this.heap, currentWindow, window - currentWindow);
                LongHeaps.makeHeap(this.heap, window, HEAP_COMPARATOR);
                currentWindow = window;
                heapSize = window;
            }

            heapSize = popDownTo(this.heap, heapSize, window - rankFromTop(percentile.p(), window));
            results.put(percentile, this.heap[0]);
        }
        return results;
    }

    private void copyMostRecentSamples(long[] destination, int destinationOffset, int count) {
        if (count <= 0) {
            return;
        }
        int sourceStart = Math.floorMod(this.writeIndex - destinationOffset - count, SAMPLE_COUNT);
        int firstChunk = Math.min(count, SAMPLE_COUNT - sourceStart);
        System.arraycopy(this.samples, sourceStart, destination, destinationOffset, firstChunk);
        if (firstChunk < count) {
            System.arraycopy(this.samples, 0, destination, destinationOffset + firstChunk, count - firstChunk);
        }
    }

    private static Percentile[] computeCalculationOrder() {
        Percentile[] order = Arrays.copyOf(PERCENTILES, PERCENTILES.length);
        Comparator<Percentile> comparator = Comparator
                .comparingInt(Percentile::window)
                .thenComparing(Percentile::p, Comparator.reverseOrder());
        Arrays.sort(order, comparator);
        return order;
    }

    private static int rankFromTop(double percentile, int size) {
        int rank = (int) Math.floor((1.0 - percentile) * size);
        if (rank < 0) {
            return 0;
        }
        return Math.min(rank, size - 1);
    }

    private static int popDownTo(long[] heap, int heapSize, int targetSize) {
        while (heapSize > targetSize) {
            heapSize--;
            heap[0] = heap[heapSize];
            if (heapSize > 0) {
                LongHeaps.downHeap(heap, heapSize, 0, HEAP_COMPARATOR);
            }
        }
        return heapSize;
    }
}
