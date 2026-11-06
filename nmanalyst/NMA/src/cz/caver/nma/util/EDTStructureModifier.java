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
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.renderer.RenderingRefresher;
import java.io.File;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Utility class for safely modifying structure data on the EDT. Ensures that
 * all structure modifications happen on the Event Dispatch Thread to prevent
 * threading issues with visualization.
 */
public class EDTStructureModifier {

    private static final Logger LOG = Logger.getLogger(EDTStructureModifier.class.getName());
    private static final int DEFAULT_TIMEOUT_SECONDS = 10;
    private static int edtOperationTimeout = DEFAULT_TIMEOUT_SECONDS;

    /**
     * Set the timeout duration for EDT operations
     *
     * @param seconds Timeout in seconds
     */
    public static void setEdtOperationTimeout(int seconds) {
        edtOperationTimeout = seconds;
    }

    /**
     * Result class to hold computation results before applying to structure
     */
    public static class TrajectoryModificationResult {

        private final List<List<Vector3f>> snapshots;
        private final List<File> sources;
        private final int mainIndex;
        private final boolean removeInitialSnapshot;

        private final int skippedSnapshotCount;
        private final int totalExpectedSnapshots;
        private final List<String> skippedCoefficients;

        /**
         * The signs the trajectory ACTUALLY applied, one per mode, in the same
         * order as the mode list the caller passed in. Null when the producer
         * did not record them.
         * <p>
         * This is the only value in this class that is not about snapshots. It
         * is here because it is the only place the applied vector can be
         * observed in process: the caller sets phases on a combination, the
         * trajectory resolves them through its own sign map, and until now
         * nothing carried the resolved result back out. A caller that must
         * assert applied-equals-requested before exporting has no other source.
         */
        private final List<Float> appliedSigns;

        public TrajectoryModificationResult(
                List<List<Vector3f>> allSnapshots, List<File> filesToSet,
                int mainIndex, boolean shouldRemoveInitialSnapshot,
                int skippedSnapshotCount, int totalExpectedSnapshots,
                List<String> skippedCoefficients) {
            this(allSnapshots, filesToSet, mainIndex, shouldRemoveInitialSnapshot,
                    skippedSnapshotCount, totalExpectedSnapshots, skippedCoefficients,
                    null);
        }

        public TrajectoryModificationResult(
                List<List<Vector3f>> allSnapshots, List<File> filesToSet,
                int mainIndex, boolean shouldRemoveInitialSnapshot,
                int skippedSnapshotCount, int totalExpectedSnapshots,
                List<String> skippedCoefficients, List<Float> appliedSigns) {
            this.snapshots = allSnapshots;
            this.sources = filesToSet;
            this.mainIndex = mainIndex;
            this.removeInitialSnapshot = shouldRemoveInitialSnapshot;

            this.skippedSnapshotCount = skippedSnapshotCount;
            this.totalExpectedSnapshots = totalExpectedSnapshots;
            this.skippedCoefficients = skippedCoefficients;
            this.appliedSigns = appliedSigns;
        }

        /**
         * @return the applied per-mode signs in caller-mode order, or null when
         * the producer did not record them
         */
        public List<Float> getAppliedSigns() {
            return appliedSigns;
        }

        public int getSkippedSnapshotCount() {
            return skippedSnapshotCount;
        }

        public int getTotalExpectedSnapshots() {
            return totalExpectedSnapshots;
        }

        public List<String> getSkippedCoefficients() {
            return skippedCoefficients;
        }

        public boolean hasSkippedSnapshots() {
            return skippedSnapshotCount > 0;
        }

        public List<List<Vector3f>> getSnapshots() {
            return snapshots;
        }

        public List<File> getSources() {
            return sources;
        }

        public int getMainIndex() {
            return mainIndex;
        }

        public boolean shouldRemoveInitialSnapshot() {
            return removeInitialSnapshot;
        }
    }

    /**
     * Applies trajectory modifications to a structure on the EDT and ensures
     * proper notification to all relevant components.
     *
     * @param structure The structure to modify
     * @param result The trajectory computation result to apply
     * @return A CompletableFuture that completes when modifications are applied
     */
    public static CompletableFuture<Void> applyTrajectoryModifications(
            Structure structure, TrajectoryModificationResult result) {

        CompletableFuture<Void> future = new CompletableFuture<>();

        // Add timeout handler
        ScheduledExecutorService timeoutExecutor = Executors.newSingleThreadScheduledExecutor();
        ScheduledFuture<?> timeoutFuture = timeoutExecutor.schedule(() -> {
            if (!future.isDone()) {
                LOG.log(Level.WARNING, "EDT operation timed out after {0} seconds", edtOperationTimeout);
                future.completeExceptionally(new TimeoutException(
                        "EDT operation timed out after " + edtOperationTimeout + " seconds"));
            }
        }, edtOperationTimeout, TimeUnit.SECONDS);

        // Ensure we run on EDT
        if (SwingUtilities.isEventDispatchThread()) {
            try {
                applyModificationsWithNotification(structure, result);
                future.complete(null);
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Error applying trajectory modifications", e);
                future.completeExceptionally(e);
            }
        } else {
            SwingUtilities.invokeLater(() -> {
                try {
                    applyModificationsWithNotification(structure, result);
                    future.complete(null);
                } catch (Exception e) {
                    LOG.log(Level.SEVERE, "Error applying trajectory modifications", e);
                    future.completeExceptionally(e);
                }
            });
        }

        // Clean up timeout
        future.whenComplete((v, e) -> {
            timeoutFuture.cancel(false);
            timeoutExecutor.shutdownNow();
        });

        return future;
    }

    /**
     * Applies modifications with proper notification to all components. Must be
     * called on EDT.
     */
    private static void applyModificationsWithNotification(Structure structure, TrajectoryModificationResult result) {
        if (!SwingUtilities.isEventDispatchThread()) {
            LOG.severe("applyModificationsWithNotification called off EDT - this is a bug");
            throw new IllegalStateException("Must be called on EDT");
        }

        // Get controllers
        StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
        TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);

        AtomPositions ap = structure.getAtomPositions();
        int initialSnapshotCount = ap.getSnapshotCount();
        int mainIndex = result.getMainIndex();

        LOG.info("Applying trajectory modifications to structure " + structure.getName()
                + ", initial snapshot count: " + initialSnapshotCount
                + ", main index: " + mainIndex);

        // A frame is read by atom id: a frame of another size would give atoms their neighbours' places
        if (initialSnapshotCount > 0) {
            int storeAtoms = ap.getSnapshot(0).size();
            for (int i = 0; i < result.getSnapshots().size(); i++) {
                int frameAtoms = result.getSnapshots().get(i).size();
                if (frameAtoms != storeAtoms) {
                    throw new IllegalStateException("Frame " + i + " of the trajectory of " + structure.getName()
                            + " holds " + frameAtoms + " atoms, the structure holds " + storeAtoms
                            + " atoms: no frame was stored");
                }
            }
        }

        // Always preserve the reference snapshot (mainIndex) in the NMAController 
        // before making any changes to ensure future computations have access to original positions
        if (nmaController != null && initialSnapshotCount > 0) {
            int referenceSnapshotIndex = Math.min(mainIndex, ap.getSnapshotCount() - 1);
            LOG.info("Ensuring reference positions are saved at index " + referenceSnapshotIndex);
            nmaController.getInitialPositionMapByStruct(structure, referenceSnapshotIndex);
        }

        // Clear all existing snapshots
        LOG.info("Clearing all existing snapshots for fresh computation");
        while (ap.getSnapshotCount() > 1) {
            ap.removeSnapshot(ap.getSnapshotCount() - 1);
        }

        // Add all computed snapshots in the correct order
        LOG.info("Adding " + result.getSnapshots().size() + " new snapshots");
        for (List<Vector3f> snapshot : result.getSnapshots()) {
            ap.addSnapshot(snapshot);
        }

        // Remove initial snapshot if required (for oscillation)
        if (result.shouldRemoveInitialSnapshot() && ap.getSnapshotCount() > 1) {
            LOG.info("Removing initial PDB snapshot for proper oscillation effect");
            try {
                ap.removeSnapshot(0);
            } catch (Exception e) {
                LOG.warning("Error removing initial snapshot: " + e.getMessage());
            }
        }

        // Update sources
        if (result.getSources() != null) {
            structure.setSources(result.getSources());
        }

        // Update tunnel parameters
        if (tunnelController != null) {
            tunnelController.getParams().setEndFrame(structure.getSnapshotCount());
        }

        // Notify the structure controller about the changes
        if (structureController != null) {
            LOG.info("Notifying structure controller of changes");
            structureController.updateStructure(structure);
        }

        // Request refresh
        RenderingRefresher.requestRefresh();

        LOG.info("Successfully applied trajectory modifications to structure "
                + structure.getName() + ": final snapshot count: " + ap.getSnapshotCount());
    }

    /**
     * Applies trajectory modifications in batches to avoid blocking the EDT for
     * too long
     *
     * @param structure The structure to modify
     * @param result The trajectory computation result to apply
     * @param batchSize Number of snapshots to process in each batch
     * @param progressCallback Optional callback for progress reporting
     * @return A CompletableFuture that completes when all modifications are
     * applied
     */
    public static CompletableFuture<Void> applyTrajectoryModificationsInBatches(
            Structure structure, TrajectoryModificationResult result,
            int batchSize, Consumer<Integer> progressCallback) {

        CompletableFuture<Void> future = new CompletableFuture<>();
        List<List<Vector3f>> snapshots = result.getSnapshots();
        AtomicInteger processedCount = new AtomicInteger(0);

        // Process initial setup on EDT
        SwingUtilities.invokeLater(() -> {
            try {
                // Clear existing snapshots
                AtomPositions ap = structure.getAtomPositions();
                while (ap.getSnapshotCount() > 1) {
                    if (ap.getSnapshotCount() == result.getMainIndex() + 1) {
                        // the last snapshot is the main one, kept: the clearing ends here (it used to loop forever)
                        break;
                    }
                    ap.removeSnapshot(ap.getSnapshotCount() - 1);
                }

                // Schedule batch processing
                processBatch(structure, snapshots, 0, batchSize, processedCount,
                        snapshots.size(), future, progressCallback);

                // Update sources
                if (result.getSources() != null) {
                    structure.setSources(result.getSources());
                }

                // Remove initial snapshot if required
                if (result.shouldRemoveInitialSnapshot() && ap.getSnapshotCount() > 1) {
                    ap.removeSnapshot(0);
                }
            } catch (Exception e) {
                future.completeExceptionally(e);
            }
        });

        return future;
    }

    /**
     * Process a batch of snapshots on the EDT
     */
    private static void processBatch(Structure structure, List<List<Vector3f>> snapshots,
            int startIndex, int batchSize, AtomicInteger processed,
            int total, CompletableFuture<Void> future,
            Consumer<Integer> progressCallback) {

        SwingUtilities.invokeLater(() -> {
            try {
                int endIndex = Math.min(startIndex + batchSize, snapshots.size());
                AtomPositions ap = structure.getAtomPositions();

                // Apply batch of snapshots
                for (int i = startIndex; i < endIndex; i++) {
                    ap.addSnapshot(snapshots.get(i));
                    processed.incrementAndGet();

                    // Report progress
                    if (progressCallback != null) {
                        int progress = (int) (100 * processed.get() / total);
                        progressCallback.accept(progress);
                    }
                }

                // Schedule next batch or complete
                if (endIndex < snapshots.size()) {
                    processBatch(structure, snapshots, endIndex, batchSize,
                            processed, total, future, progressCallback);
                } else {
                    // Final tasks
                    if (processed.get() == total) {
                        future.complete(null);
                    }
                }
            } catch (Exception e) {
                future.completeExceptionally(e);
            }
        });
    }

    /**
     * Add a single snapshot to a structure on the EDT
     */
    public static CompletableFuture<Void> addSnapshot(
            Structure structure, List<Vector3f> snapshot) {

        CompletableFuture<Void> future = new CompletableFuture<>();

        if (SwingUtilities.isEventDispatchThread()) {
            structure.getAtomPositions().addSnapshot(snapshot);
            future.complete(null);
        } else {
            SwingUtilities.invokeLater(() -> {
                try {
                    structure.getAtomPositions().addSnapshot(snapshot);
                    future.complete(null);
                } catch (Exception e) {
                    future.completeExceptionally(e);
                }
            });
        }

        return future;
    }

    /**
     * Remove a snapshot from a structure on the EDT
     */
    public static CompletableFuture<Void> removeSnapshot(
            Structure structure, int index) {

        CompletableFuture<Void> future = new CompletableFuture<>();

        if (SwingUtilities.isEventDispatchThread()) {
            structure.getAtomPositions().removeSnapshot(index);
            future.complete(null);
        } else {
            SwingUtilities.invokeLater(() -> {
                try {
                    structure.getAtomPositions().removeSnapshot(index);
                    future.complete(null);
                } catch (Exception e) {
                    future.completeExceptionally(e);
                }
            });
        }

        return future;
    }
}
