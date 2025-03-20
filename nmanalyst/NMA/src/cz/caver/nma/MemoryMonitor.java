/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */

import com.caversoft.log.Log;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Utility for monitoring memory usage during resource-intensive operations
 * like trajectory loading. Provides callbacks when memory usage exceeds
 * specified thresholds.
 */
public class MemoryMonitor {
    
    private static final Log LOG = new Log(MemoryMonitor.class);
    
    // The threshold at which to trigger memory alerts (0.0-1.0)
    private final float memoryThreshold;
    
    // Background thread for monitoring
    private Thread monitorThread;
    
    // Flag to control the monitoring thread
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    // Memory management beans
    private final MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
    
    /**
     * Create a memory monitor with the specified threshold
     * 
     * @param memoryThreshold The threshold (0.0-1.0) at which to trigger alerts
     */
    public MemoryMonitor(float memoryThreshold) {
        this.memoryThreshold = memoryThreshold;
    }
    
    /**
     * Start monitoring memory usage
     */
    public void start() {
        if (running.compareAndSet(false, true)) {
            monitorThread = new Thread(this::monitorLoop);
            monitorThread.setName("MemoryMonitor");
            monitorThread.setDaemon(true);
            monitorThread.start();
            LOG.debug("Started memory monitoring with threshold " + (memoryThreshold * 100) + "%");
        }
    }
    
    /**
     * Stop monitoring memory usage
     */
    public void stop() {
        if (running.compareAndSet(true, false)) {
            if (monitorThread != null) {
                monitorThread.interrupt();
                monitorThread = null;
            }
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
                float usage = getCurrentMemoryUsage();
                
                if (usage > memoryThreshold) {
                    LOG.warn(String.format("Memory usage alert: %.1f%% (threshold: %.1f%%)", 
                            usage * 100, memoryThreshold * 100));
                    
                    // Request garbage collection
                    System.gc();
                }
                
                // Check every 2 seconds
                Thread.sleep(2000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            LOG.debug("Memory monitor interrupted");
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
        long availableMemory = (long)(getAvailableMemory() * 0.8);
        
        // Calculate maximum batch size based on memory constraints
        int memoryBasedBatchSize = (int)(availableMemory / estimatedBytesPerItem);
        
        // Use the smaller of memory-based or maximum batch size
        int batchSize = Math.min(memoryBasedBatchSize, maxBatchSize);
        
        // Never use a batch smaller than 1
        return Math.max(1, Math.min(batchSize, itemCount));
    }
}
