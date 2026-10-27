package cz.caver.nma;

import java.util.Locale;
import java.util.function.LongSupplier;

/**
 * The heap a correlation matrix needs, for a load from a file and for a computation, and whether the heap can still
 * give it.
 * <p>
 * Every pair of residues is one item of the heat map, and an item, with its share of the dataset (list, sets, both
 * lookups), the correlation map and the load's checks, keeps {@link #BYTES_PER_ITEM} bytes (measured on Java 8 with
 * compressed references: 1,786 to 1,806 bytes at 407, 650, 1,000 and 1,500 residues). While a matrix is built the heap
 * holds more than it keeps: {@link #PEAK_FACTOR} times as much. A build of 1,000 residues finished with a 2.3 GB heap
 * and not with 2.1 GB (1.34 times what it keeps); the factor leaves room above that.
 */
final class CorrelationMemoryEstimate {

    static final long BYTES_PER_ITEM = 1_800;
    static final double PEAK_FACTOR = 1.5;

    /** The setting a user raises, with the menu path to it, the same on every system. */
    static final String HEAP_SETTING = "Maximum Heap Size (File > Application Settings > General)";

    /** The heap the JVM can still give: its maximum less what is in use. */
    static LongSupplier availableHeap = () -> {
        Runtime runtime = Runtime.getRuntime();
        return runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory());
    };

    /** The heap's maximum. */
    static LongSupplier maximumHeap = () -> Runtime.getRuntime().maxMemory();

    /** Asks the JVM to collect garbage before a matrix is refused, so that garbage alone never refuses one. */
    static Runnable collectGarbage = System::gc;

    private CorrelationMemoryEstimate() {
    }

    /** The heap the build of a matrix of this many items needs. */
    static long requiredBytes(long items) {
        return (long) Math.ceil(items * BYTES_PER_ITEM * PEAK_FACTOR);
    }

    /**
     * Null when a matrix of this many items fits the heap; else the message that refuses it. The heap is measured a
     * second time after a garbage collection before a matrix is refused.
     */
    static String refusal(String structureName, long items) {
        long required = requiredBytes(items);
        if (required <= availableHeap.getAsLong()) {
            return null;
        }
        collectGarbage.run();
        long available = availableHeap.getAsLong();
        if (required <= available) {
            return null;
        }
        return String.format(Locale.ROOT,
                "The correlations of %s (%,d pairs of residues) need about %,d MB of memory (%,d bytes per pair x %.1f),"
                + " but only %,d MB of the %,d MB maximum is free. Raise the %s and start NMAnalyst again.",
                structureName, items, mb(required), BYTES_PER_ITEM, PEAK_FACTOR, mb(available),
                mb(maximumHeap.getAsLong()), HEAP_SETTING);
    }

    /** The message of a build that ran out of memory although it was let through. */
    static String outOfMemory(String structureName, long items) {
        return String.format(Locale.ROOT,
                "The correlations of %s (%,d pairs of residues) ran out of memory while they were built (about %,d MB"
                + " needed, %,d MB maximum). Nothing was kept. Raise the %s and start NMAnalyst again.",
                structureName, items, mb(requiredBytes(items)), mb(maximumHeap.getAsLong()), HEAP_SETTING);
    }

    private static long mb(long bytes) {
        return bytes / (1024L * 1024L);
    }
}
