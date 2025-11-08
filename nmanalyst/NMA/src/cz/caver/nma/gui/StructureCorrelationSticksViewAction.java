package cz.caver.nma.gui;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.CorrelationComputationManager;
import cz.caver.nma.CorrelationToggleSyncManager;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import javax.swing.Action;
import javax.swing.SwingUtilities;
import org.apache.commons.lang3.tuple.Pair;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Cancellable;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;
import org.openide.windows.WindowManager;

/**
 * Action that toggles the correlation sticks visualization for protein
 * structures. Controls computation, display, and cancellation of structural
 * correlations.
 */
@ActionID(category = "View", id = "cz.caver.nma.gui.StructureCorrelationSticksViewAction")
@ActionRegistration(displayName = "Correlation Sticks", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 80),
    @ActionReference(path = "Toolbars/Structure Visualization", position = 80)
})
public final class StructureCorrelationSticksViewAction extends BooleanStateAction implements IStructureRenderingListener, NMACorrelationListener,
        NMAListener, IStructureActivityListener {

    private final RenderManager rm;
    private final StructureController structureController;
    private final NMAController nmaController;
    private static final Log log = new Log(Functions.class);

    // For debouncing UI updates
    private Timer debounceTimer;
    private static final long DEBOUNCE_DELAY_MS = 150;

    public StructureCorrelationSticksViewAction() {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        rm = Lookup.getDefault().lookup(RenderManager.class);
    }

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Correlation Sticks");
        setBooleanState(false);
        setEnabled(false);

        // Register listeners
        rm.registerListener(this);
        nmaController.registerListener(this);
        structureController.addStructureActivityListener(this);

        // Register with the toggle sync manager
        CorrelationToggleSyncManager.getInstance().registerMenuBarAction(this);

        // Add listener to update button when notified from other controls
        CorrelationToggleSyncManager.getInstance().addToggleListener((isSelected, affectedStructures) -> {
            // Only update if the state differs
            if (getBooleanState() != isSelected) {
                setBooleanState(isSelected);
                RenderingRefresher.requestRefresh();
            }
        });
    }

    private HashSet<Structure> getSelectedStructuresFromFirst() {
        if (structureController == null) {
            return null;
        }
        if (structureController.getActiveStructureCount() == 0) {
            return null;
        }
        return structureController.getActiveStructures();
    }

    @Override
    public String getName() {
        return "Correlation Sticks";
    }

    @Override
    protected String iconResource() {
        return "resources/corr_sticks_2.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    /**
     * Called when the user clicks the menu/toolbar button. Handles toggling
     * correlation computation on/off with improved thread safety, progress
     * tracking, and UI state management.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        boolean toggleOn = !getBooleanState();

        log.info("Correlation toggle action: " + (toggleOn ? "ON" : "OFF")
                + " for structures: " + selectedStructures.stream()
                        .map(Structure::getName).collect(Collectors.joining(", ")));

        // STEP 1: Record user intent (HIGH-LEVEL API)
        nmaController.setCorrelationToggleStateForAll(selectedStructures, toggleOn);

        if (toggleOn) {
            // STEP 2: Try to activate correlations
            Set<Structure> structuresWithCache = new HashSet<>();
            Set<Structure> structuresNeedingComputation = new HashSet<>();

            for (Structure structure : selectedStructures) {
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                if (!nmaResult.isPresent()) {
                    continue;
                }

                List<String> currentChains = nmaResult.get().getNMAs().getComputedForChainList();

                // Check cache
                if (nmaController.hasCorrelationCacheForChains(structure, currentChains)) {
                    structuresWithCache.add(structure);
                } else {
                    structuresNeedingComputation.add(structure);
                }
            }

            // Switch to cached (instant) - UPDATED TO MATCH BUTTON
            if (!structuresWithCache.isEmpty()) {
                for (Structure structure : structuresWithCache) {
                    try {
                        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                        if (nmaResult.isPresent()) {
                            List<String> chains = nmaResult.get().getNMAs().getComputedForChainList();
                            nmaController.switchToCorrelationCache(structure, chains);

                            // LOW-LEVEL: Enable rendering
                            nmaController.setCorrelationStickStateForStructure(structure, true);
                        }
                    } catch (Exception ex) {
                        log.error("Error switching to cached correlation for structure: "
                                + structure.getName(), ex);
                    }
                }
                RenderingRefresher.requestRefresh();
            }

            // Filter out structures that already have computations in progress
            structuresNeedingComputation = structuresNeedingComputation.stream()
                    .filter(structure -> !nmaController.isCorrelationComputationActive(structure))
                    .collect(Collectors.toSet());

            // 3) Compute correlation for those that need it
            if (!structuresNeedingComputation.isEmpty()) {
                // Create progress handle with defined work units
                final ProgressHandle batchProgress = ProgressHandleFactory.createHandle(
                        "Computing correlations for " + structuresNeedingComputation.size() + " structures",
                        new Cancellable() {
                    @Override
                    public boolean cancel() {
                        nmaController.cancelCorrelationComputation();
                        return true;
                    }
                }
                );
                batchProgress.start(structuresNeedingComputation.size());

                final int structureSize = structuresNeedingComputation.size() - 1;

                // Add a progress listener for detailed updates
                CorrelationComputationManager.ProgressListener progressListener
                        = (structure, percentage, message) -> {
                            // Update UI on EDT to prevent UI freezes
                            SwingUtilities.invokeLater(() -> {
                                try {
                                    if (batchProgress != null) {
                                        // Update both progress handle and button state
                                        batchProgress.progress(structure.getName() + ": " + message,
                                                Math.min(structureSize,
                                                        percentage / 100));
                                    }

                                    // Update button state as computation progresses
                                    if (percentage >= 100) {
                                        updateCorrelationStrategyButtonState();
                                    }
                                } catch (Exception ex) {
                                    log.error("Error updating progress UI: " + ex.getMessage());
                                }
                            });
                        };

                // Register the progress listener
                nmaController.getCorrelationManager().addProgressListener(progressListener);

                // Start computation
                nmaController.computeCorrelations(
                        structuresNeedingComputation,
                        () -> {
                            // Cleanup progress
                            try {
                                nmaController.getCorrelationManager().removeProgressListener(progressListener);
                                if (batchProgress != null) {
                                    batchProgress.finish();
                                }
                            } catch (Exception ex) {
                                log.error("Error during progress cleanup: " + ex.getMessage());
                            }

                            // Update UI
                            RenderingRefresher.requestRefresh();
                            updateCorrelationStrategyButtonState();
                        }
                ).whenComplete((r, t) -> {
                    try {
                        if (t == null) {
                            // ============ CRITICAL FIX ============
                            for (Pair<Structure, CorrelationDataset> resultPair : r) {
                                if (resultPair != null && resultPair.getKey() != null && resultPair.getValue() != null) {
                                    final Structure structure = resultPair.getKey();
                                    final CorrelationDataset dataset = resultPair.getValue();

                                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                                        try {
                                            // Get chains for this structure
                                            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                                            List<String> chains = nmaResult.isPresent()
                                                    ? nmaResult.get().getNMAs().getComputedForChainList()
                                                    : null;

                                            // Call with explicit chains ✓
                                            nmaController.processComputationResult(dataset, structure, chains);
                                        } catch (Exception ex) {
                                            log.error("Error processing correlation result for structure: "
                                                    + structure.getName(), ex);
                                        }
                                    });
                                }
                            }
                            // =====================================
                        } else {
                            // Handle error cases with more robust error reporting
                            Throwable rootCause = t;
                            while (rootCause instanceof CompletionException && rootCause.getCause() != null) {
                                rootCause = rootCause.getCause();
                            }

                            if (rootCause instanceof InterruptedException
                                    || rootCause instanceof CancellationException) {
                                log.warn("Correlation computation was interrupted or cancelled.");
                            } else {
                                log.error("Error during correlation computation: " + t.getMessage());
                            }
                        }
                    } finally {
                        // Always ensure progress indicators are cleaned up
                        WindowManager.getDefault().invokeWhenUIReady(() -> {
                            try {
                                nmaController.getCorrelationManager().removeProgressListener(progressListener);
                                if (batchProgress != null) {
                                    batchProgress.finish();
                                }
                                updateCorrelationStrategyButtonState();
                            } catch (Exception ex) {
                                log.error("Error during final cleanup: " + ex.getMessage());
                            }
                        });
                    }
                });
            }
        } else {
            // --- Toggle OFF: Use non-blocking cancellation ---
            // First, check if any selected structures have active computations
            Set<Structure> computingStructures = selectedStructures.stream()
                    .filter(nmaController::isCorrelationComputationActive)
                    .collect(Collectors.toSet());

            // Create a separate CompletableFuture for cancellation to avoid blocking the EDT
            final CompletableFuture<Void> cancellationTask = new CompletableFuture<>();

            if (!computingStructures.isEmpty()) {
                log.info("Cancelling active computations for " + computingStructures.size() + " structures");

                // Create a progress dialog for cancellation
                final ProgressHandle cancelProgress = ProgressHandleFactory.createHandle(
                        "Stopping correlation computations...",
                        (Cancellable) null // Explicitly cast null to Cancellable
                );
                cancelProgress.start();
                cancelProgress.switchToIndeterminate();

                // Handle cancellation in a background thread
                CompletableFuture.runAsync(() -> {
                    try {
                        // Cancel each computation individually with small delays to avoid deadlocks
                        for (Structure structure : computingStructures) {
                            try {
                                log.info("Cancelling computation for: " + structure.getName());
                                nmaController.cancelCorrelationComputationForStructure(structure);
                                // Short delay helps avoid deadlocks
                                Thread.sleep(50);
                            } catch (Exception ex) {
                                log.error("Error cancelling computation for structure: "
                                        + structure.getName(), ex);
                            }
                        }

                        // Complete the cancellation task
                        cancellationTask.complete(null);
                    } catch (Exception ex) {
                        log.error("Error during batch cancellation: " + ex.getMessage());
                        cancellationTask.completeExceptionally(ex);
                    } finally {
                        // Always cleanup the progress dialog on EDT
                        SwingUtilities.invokeLater(() -> {
                            try {
                                cancelProgress.finish();
                            } catch (Exception ex) {
                                log.error("Error finishing cancel progress", ex);
                            }
                        });
                    }
                });
            } else {
                // No active computations
                cancellationTask.complete(null);
            }

            // Run this part after cancellation is done
            cancellationTask.thenRunAsync(() -> {
                // Turn off correlations for all structures with data
                for (Structure structure : selectedStructures) {
                    if (hasCorrelationData(structure)) {
                        nmaController.setCorrelationStickStateForStructure(structure, false);
                        nmaController.setActiveCorrelationChartResult(structure, null);
                    }
                }

                // Update UI on EDT
                SwingUtilities.invokeLater(() -> {
                    RenderingRefresher.requestRefresh();
                    updateCorrelationStrategyButtonState();
                });
            });
        }
    }

    /**
     * "Has correlation data" means the correlation map is non-null and
     * non-empty, or any logic you use to check correlation readiness.
     */
    private boolean hasCorrelationData(Structure structure) {
        return nmaController.getCorrMapByStruct(structure) != null
                && !nmaController.getCorrMapByStruct(structure).isEmpty();
    }

    /**
     * Updates the toggle button state with debounce protection to avoid UI
     * flicker during rapid updates.
     */
    private void updateCorrelationStrategyButtonState() {
        // Avoid rapid UI updates using debounce
        if (debounceTimer != null) {
            debounceTimer.cancel();
            debounceTimer.purge();
        }

        // Create new timer task with delay to prevent UI flicker
        debounceTimer = new Timer();
        debounceTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                // This runs off EDT, so dispatch to EDT
                SwingUtilities.invokeLater(() -> {
                    updateCorrelationStrategyButtonStateNow();
                });
            }
        }, DEBOUNCE_DELAY_MS);
    }

    /**
     * Updates the toggle button state to more accurately reflect currently
     * selected structures and computation status.
     */
    private void updateCorrelationStrategyButtonStateNow() {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            // Force state to be off when no structures selected
            boolean oldState = getBooleanState();
            setBooleanState(false);
            setEnabled(false);
            updateTooltip(null);

            // Force a UI refresh if state changed
            if (oldState) {
                RenderingRefresher.requestRefresh();
            }

            // Update all toggle controls through the sync manager
            CorrelationToggleSyncManager.getInstance().updateAllTogglesState(
                    Collections.emptySet(), nmaController);
            return;
        }

        // Always enable the button if there are selected structures with NMA results
        boolean hasStructuresWithNMA = selectedStructures.stream()
                .anyMatch(s -> nmaController.getLatestCompletedNMAResultByStructure(s).isPresent());
        setEnabled(hasStructuresWithNMA);

        // Enhanced status display
        StringBuilder tooltip = new StringBuilder("Correlation computation: ");
        List<String> activeStructures = new ArrayList<>();
        List<String> completeStructures = new ArrayList<>();
        List<String> pendingStructures = new ArrayList<>();

        // Strict check for CURRENTLY SELECTED structures only
        for (Structure structure : selectedStructures) {
            String name = structure.getName();

            if (nmaController.isCorrelationComputationActive(structure)) {
                activeStructures.add(name);
            } else if (hasCorrelationData(structure)
                    && nmaController.getCorrelationStickBooleanStructMap().getOrDefault(structure, false)) {
                completeStructures.add(name);
            } else if (nmaController.getLatestCompletedNMAResultByStructure(structure).isPresent()) {
                pendingStructures.add(name);
            }
        }

        // Determine toggle state with enhanced logic - only focused on CURRENTLY selected structures
        boolean shouldBeOn = !activeStructures.isEmpty() || !completeStructures.isEmpty();

        // Save previous state to detect changes
        boolean oldState = getBooleanState();

        // Build detailed tooltip
        if (!activeStructures.isEmpty()) {
            tooltip.append("\nActive: ").append(String.join(", ", activeStructures));
        }
        if (!completeStructures.isEmpty()) {
            tooltip.append("\nComplete: ").append(String.join(", ", completeStructures));
        }
        if (!pendingStructures.isEmpty()) {
            tooltip.append("\nPending: ").append(String.join(", ", pendingStructures));
        }

        // Update button state and tooltip
        setBooleanState(shouldBeOn);
        updateTooltip(tooltip.toString());

        // Update all toggle controls through the sync manager
        CorrelationToggleSyncManager.getInstance().updateAllTogglesState(
                selectedStructures, nmaController);

        // Force a UI refresh if state changed
        if (oldState != shouldBeOn) {
            RenderingRefresher.requestRefresh();
        }

        // Log detailed state for debugging
        log.debug("Button state updated - selected: " + selectedStructures.size()
                + ", active: " + activeStructures.size()
                + ", complete: " + completeStructures.size()
                + ", pending: " + pendingStructures.size()
                + ", toggle: " + shouldBeOn);
    }

    /**
     * Update the button tooltip with detailed status
     */
    private void updateTooltip(String text) {
        putValue(Action.SHORT_DESCRIPTION, text != null ? text : "Correlation Sticks");
    }

    /**
     * Verifies if the action should be enabled based on selected structures.
     */
    private Boolean verifyEnabled() {
        // Same logic or refined:
        if (structureController.getActiveStructureCount() == 0) {
            return false;
        }
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return false;
        }
        // If ANY structure can possibly do correlation, we enable the action
        boolean anyStructureEligible = selectedStructures.stream()
                .anyMatch(s -> nmaController.getLatestCompletedNMAResultByStructure(s).isPresent());
        return anyStructureEligible;
    }

    /* ----------------------------------------------------------------------
     *  IStructureRenderingListener / NMACorrelationListener / 
     *  IStructureActivityListener methods
     * ---------------------------------------------------------------------*/
    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
    }

    @Override
    public void structureRenderingStarted() {
        SwingUtilities.invokeLater(() -> {
            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }
        });
    }

    @Override
    public void structureRenderingFinished() {
        SwingUtilities.invokeLater(() -> {
            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }
        });
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        // No-op
    }

    @Override
    public void onCorrelationThresholdChanged() {
        // No-op or handle if needed
    }

    @Override
    public void onCorrelationsComputed(Structure structure) {
        // Possibly re-enable or update the button
        SwingUtilities.invokeLater(() -> {
            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }
            updateCorrelationStrategyButtonState();
        });
    }

    @Override
    public void onCorrelationSticksChanged(Structure structure) {
        // If correlation was turned on/off outside this action, update the toggle
        SwingUtilities.invokeLater(this::updateCorrelationStrategyButtonState);
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            log.debug("Active structures added: "
                    + structures.stream().map(Structure::getName).collect(Collectors.joining(", ")));

            // Force immediate button state update with newly selected structures
            // Cancel any pending debounce update
            if (debounceTimer != null) {
                debounceTimer.cancel();
                debounceTimer.purge();
                debounceTimer = null;
            }

            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }

            // Update without debounce when structure selection changes
            updateCorrelationStrategyButtonStateNow();

            // Force UI refresh
            RenderingRefresher.requestRefresh();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            log.debug("Active structures removed: "
                    + structures.stream().map(Structure::getName).collect(Collectors.joining(", ")));

            // Force immediate button state update when structures are removed
            // Cancel any pending debounce update
            if (debounceTimer != null) {
                debounceTimer.cancel();
                debounceTimer.purge();
                debounceTimer = null;
            }

            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }

            // Update without debounce when structure selection changes
            updateCorrelationStrategyButtonStateNow();

            // Force UI refresh
            RenderingRefresher.requestRefresh();
        });
    }

    @Override
    public void activeStructuresRemoved() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureLockStateChanged(StructureRenderingEvent event) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeNMASetsChanged() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public IDataType getDataType() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
        return null;
    }

    @Override
    public void onDatasetReplaced(IDataType visType, IDataset<? extends IDataItem_OLD> dataset) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void nmaBatchProcessingComplete() {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
    }
}
