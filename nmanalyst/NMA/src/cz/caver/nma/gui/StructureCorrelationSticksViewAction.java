package cz.caver.nma.gui;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.CorrelationComputationManager;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.gui.correlation.CorrelationDataset;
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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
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
     * Called when the user clicks the menu/toolbar button. We'll either turn
     * correlation "on" (and compute if needed) or turn it "off."
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        // The user wants to toggle correlation on/off
        boolean toggleOn = !getBooleanState();

        if (toggleOn) {
            // --- Toggle ON: compute correlation for structures that need it, enable correlation for all that have it ---
            // Partition the selected structures into [already have correlation data] vs. [need data]
            Map<Boolean, Set<Structure>> structuresByCorrState = selectedStructures.stream()
                    .filter(structure -> nmaController.getLatestCompletedNMAResultByStructure(structure)
                    .isPresent())
                    .collect(Collectors.groupingBy(
                            this::hasCorrelationData,
                            Collectors.toSet()));

            Set<Structure> structuresWithCorrelation
                    = structuresByCorrState.getOrDefault(true, Collections.emptySet());
            Set<Structure> structuresNeedingComputation
                    = structuresByCorrState.getOrDefault(false, Collections.emptySet());

            // 1) Immediately enable correlation for structures that already have data
            if (!structuresWithCorrelation.isEmpty()) {
                structuresWithCorrelation.forEach(structure -> {
                    try {
                        nmaController.setCorrelationStickStateForStructure(structure, true);
                    } catch (Exception ex) {
                        log.error("Error applying cached correlation to structure: "
                                + structure.getName(), ex);
                    }
                });
                RenderingRefresher.requestRefresh();
            }

            // 2) Compute correlation for those that need it
            if (!structuresNeedingComputation.isEmpty()) {
                // Create progress handle for the batch computation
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
                batchProgress.start();
                batchProgress.switchToIndeterminate();

                // Add a progress listener for detailed updates
                CorrelationComputationManager.ProgressListener progressListener
                        = (structure, percentage, message) -> {
                            SwingUtilities.invokeLater(() -> {
                                batchProgress.progress(structure.getName() + ": " + message, percentage);
                            });
                        };

                // Register the progress listener
                nmaController.getCorrelationManager().addProgressListener(progressListener);

                // Start computation
                nmaController.computeCorrelations(
                        structuresNeedingComputation,
                        () -> {
                            // Cleanup progress
                            nmaController.getCorrelationManager().removeProgressListener(progressListener);
                            batchProgress.finish();

                            // Update UI
                            RenderingRefresher.requestRefresh();
                            updateCorrelationStrategyButtonState();
                        }
                ).whenComplete((r, t) -> {
                    try {
                        if (t == null) {
                            for (Pair<Structure, CorrelationDataset> resultCorrelationDataset : r) {
                                if (resultCorrelationDataset != null
                                        && resultCorrelationDataset.getKey() != null
                                        && resultCorrelationDataset.getValue() != null) {

                                    final Structure structure = resultCorrelationDataset.getKey();
                                    final CorrelationDataset dataset = resultCorrelationDataset.getValue();

                                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                                        try {
                                            nmaController.processComputationResult(dataset, structure);
                                        } catch (Exception ex) {
                                            log.error("Error processing result for structure: "
                                                    + structure.getName(), ex);
                                        }
                                    });
                                }
                            }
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
                            nmaController.getCorrelationManager().removeProgressListener(progressListener);
                            batchProgress.finish();
                            updateCorrelationStrategyButtonState();
                        });
                    }
                });
            }
        } else {
            // --- Toggle OFF: disable correlation for all selected structures that currently have correlation data ---
            selectedStructures.forEach(structure -> {
                if (hasCorrelationData(structure)) {
                    nmaController.setCorrelationStickStateForStructure(structure, false);
                }
            });
            RenderingRefresher.requestRefresh();
            updateCorrelationStrategyButtonState();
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
     * Updates the boolean state of this action to "on" if ANY selected
     * structure has correlation turned on. This ensures consistency with your
     * "any-on => toggle-on" approach.
     */
    private void updateCorrelationStrategyButtonState() {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            setBooleanState(false);
            return;
        }

        // If any structure has correlation turned on => the toggle is on
        boolean anyOn = selectedStructures.stream()
                .anyMatch(s -> nmaController.getCorrelationStickBooleanStructMap()
                .getOrDefault(s, false));

        setBooleanState(anyOn);

        RenderingRefresher.requestRefresh();
    }

    /**
     * Optionally refine if you want to enable/disable this action only when
     * correlation is truly feasible. For example, at least one structure can
     * have correlation.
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
            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }
            updateCorrelationStrategyButtonState();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            Boolean canEnable = verifyEnabled();
            if (canEnable != null) {
                setEnabled(canEnable);
            }
            updateCorrelationStrategyButtonState();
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
}
