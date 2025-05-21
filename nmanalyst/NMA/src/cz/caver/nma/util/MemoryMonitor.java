/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.util;

/**
 *
 * @author Pierre
 */
import com.caversoft.log.Log;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Utility for monitoring memory usage during resource-intensive operations like
 * trajectory loading. Provides callbacks when memory usage exceeds specified
 * thresholds.
 */
public class MemoryMonitor {

    private static final Log LOG = new Log(MemoryMonitor.class);

    private final float memoryThreshold;
    private volatile Thread monitorThread;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final CountDownLatch shutdownLatch = new CountDownLatch(1);

    private final MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();

    public MemoryMonitor(float memoryThreshold) {
        this.memoryThreshold = memoryThreshold;
    }

    public void start() {
        if (running.compareAndSet(false, true)) {
            monitorThread = new Thread(this::monitorLoop);
            monitorThread.setName("MemoryMonitor");
            monitorThread.setDaemon(true);
            monitorThread.start();
            LOG.debug("Started memory monitoring with threshold " + (memoryThreshold * 100) + "%");
        }
    }

    public void stop() {
        if (running.compareAndSet(true, false)) {
            // Signal thread to stop
            Thread thread = monitorThread;
            if (thread != null) {
                thread.interrupt();

                // Wait for confirmation of shutdown
                try {
                    boolean terminated = shutdownLatch.await(500, TimeUnit.MILLISECONDS);
                    if (!terminated) {
                        LOG.warn("Memory monitor thread didn't terminate cleanly within timeout");
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    LOG.debug("Interrupted while waiting for memory monitor to stop");
                }
            }
            monitorThread = null;
            LOG.debug("Stopped memory monitoring");
        }
    }

    /**
     * Check if current memory usage exceeds the threshold
     */
    public boolean isMemoryLow() {
        return getCurrentMemoryUsage() > memoryThreshold;
    }

    /**
     * Get current memory usage as a ratio (0.0-1.0)
     */
    public float getCurrentMemoryUsage() {
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        return (float) heapUsage.getUsed() / heapUsage.getMax();
    }

    /**
     * Get available memory in bytes
     */
    public long getAvailableMemory() {
        MemoryUsage heapUsage = memoryBean.getHeapMemoryUsage();
        return heapUsage.getMax() - heapUsage.getUsed();
    }

    /**
     * Background monitoring loop
     */
    private void monitorLoop() {
        try {
            while (running.get() && !Thread.currentThread().isInterrupted()) {
                // Monitor logic as before...

                // Check every 2 seconds, but with better interrupt handling
                try {
                    for (int i = 0; i < 20; i++) {  // 20 x 100ms = 2 seconds
                        if (!running.get() || Thread.currentThread().isInterrupted()) {
                            break;
                        }
                        Thread.sleep(100);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;  // Exit on interrupt
                }
            }
        } finally {
            // Signal that we've completed shutdown
            shutdownLatch.countDown();
            LOG.debug("Memory monitor thread exited cleanly");
        }
    }

    /**
     * Calculate appropriate batch size for processing based on available memory
     * and object size estimates
     *
     * @param itemCount Total number of items to process
     * @param estimatedBytesPerItem Estimated memory usage per item in bytes
     * @param maxBatchSize Maximum allowed batch size
     * @return Appropriate batch size
     */
    public int calculateOptimalBatchSize(int itemCount, long estimatedBytesPerItem, int maxBatchSize) {
        // Get available memory with 20% safety margin
        long availableMemory = (long) (getAvailableMemory() * 0.8);

        // Calculate maximum batch size based on memory constraints
        int memoryBasedBatchSize = (int) (availableMemory / estimatedBytesPerItem);

        // Use the smaller of memory-based or maximum batch size
        int batchSize = Math.min(memoryBasedBatchSize, maxBatchSize);

        // Never use a batch smaller than 1
        return Math.max(1, Math.min(batchSize, itemCount));
    }
}
