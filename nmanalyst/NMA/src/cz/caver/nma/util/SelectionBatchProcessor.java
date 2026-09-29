/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.util;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import java.util.*;
import java.util.logging.Logger;
import java.util.logging.Level;
import javax.swing.SwingUtilities;
import javax.swing.JList;
import javax.swing.DefaultListModel;
import org.openide.windows.WindowManager;

/**
 * Processes accumulated selection changes in batch after workspace loading.
 * This class applies all pending selections atomically to avoid visual
 * flickering and progressive selection during loading.
 */
public class SelectionBatchProcessor {

    private static final Logger LOG = Logger.getLogger(SelectionBatchProcessor.class.getName());

    private final NMAController controller;
    private final LoadingContextManager contextManager;

    public SelectionBatchProcessor(NMAController controller) {
        this.controller = controller;
        this.contextManager = LoadingContextManager.getInstance();
    }

    /**
     * Applies all pending selections for all structures. This should be called
     * on the EDT after workspace loading is complete.
     */
    public void applyAllPendingSelections() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::applyAllPendingSelections);
            return;
        }

        LOG.log(Level.INFO, "Starting batch application of pending selections");

        // Set batch processing flag to prevent re-entrance
        contextManager.setBatchProcessing(true);

        try {
            Set<Structure> structuresWithChanges = contextManager.getStructuresWithPendingChanges();
            LOG.log(Level.INFO, "Processing pending selections for {0} structures",
                    structuresWithChanges.size());

            // Process each structure
            for (Structure structure : structuresWithChanges) {
                applyPendingSelectionsForStructure(structure);
            }

            // Single repaint of all affected charts
            repaintAllAffectedCharts();

        } finally {
            contextManager.setBatchProcessing(false);
            contextManager.clearAllPendingStates();
            LOG.log(Level.INFO, "Batch selection application complete");
        }
    }

    /**
     * Applies pending selections for a specific structure
     */
    private void applyPendingSelectionsForStructure(Structure structure) {
        LoadingContextManager.PendingSelectionState state
                = contextManager.getPendingState(structure);

        if (state == null || !state.hasPendingChanges()) {
            return;
        }

        LOG.log(Level.FINE, "Applying pending selections for structure {0}", structure.getName());

        // Calculate final selection state
        SelectionResult finalState = calculateFinalSelectionState(structure, state);

        // Apply the final state without triggering intermediate events
        applyFinalSelectionState(structure, finalState);

        // Update UI components
        updateUIComponents(structure, finalState);
    }

    /**
     * Represents the final calculated selection state
     */
    private static class SelectionResult {

        final Set<NMA> modesToSelect;
        final Set<NMA> modesToDeselect;
        final NMACombination activeCombination;

        SelectionResult(Set<NMA> modesToSelect, Set<NMA> modesToDeselect,
                NMACombination activeCombination) {
            this.modesToSelect = modesToSelect;
            this.modesToDeselect = modesToDeselect;
            this.activeCombination = activeCombination;
        }
    }

    /**
     * Calculates the final selection state from the pending changes. Nothing about the chart is
     * an input: the modes selected are the modes the changes select, and the header marks of the
     * active set are then written by the controller's refreshHeaderMarks.
     */
    private SelectionResult calculateFinalSelectionState(Structure structure,
            LoadingContextManager.PendingSelectionState state) {

        Set<NMA> modesToSelect = new LinkedHashSet<>(state.getModesToSelect());
        Set<NMA> modesToDeselect = new LinkedHashSet<>(state.getModesToDeselect());
        NMACombination activeCombination = state.getTargetCombination();

        return new SelectionResult(modesToSelect, modesToDeselect, activeCombination);
    }

    /**
     * Applies the final selection state to NMA objects without triggering
     * events
     */
    private void applyFinalSelectionState(Structure structure, SelectionResult result) {
        // First, deselect all modes that need deselection
        for (NMA mode : result.modesToDeselect) {
            if (mode.isSelected()) {
                // Use silent method to avoid triggering events
                setModeSelectionSilent(mode, false);
            }
        }

        // Then, select modes that need selection
        for (NMA mode : result.modesToSelect) {
            if (!mode.isSelected()) {
                setModeSelectionSilent(mode, true);
            }
        }

        // Set the active combination if present
        if (result.activeCombination != null) {
            controller.setActiveCombinationByStruct(structure, result.activeCombination, false, false);
        }

        LOG.log(Level.FINE,
                "Applied final state for structure {0}: {1} selected, {2} deselected",
                new Object[]{structure.getName(), result.modesToSelect.size(), result.modesToDeselect.size()});
    }

    /**
     * Sets mode selection without triggering events. This method bypasses the
     * normal event system during batch processing.
     */
    private void setModeSelectionSilent(NMA mode, boolean selected) {
        // This is a critical method that needs to set selection without triggering onSelectionChanged
        // We need to access the internal state directly
        try {
            // Use reflection or a special method to set selection without events
            // For now, we'll use the existing method with the silent flag
            mode.setSelected(selected, true);  // true = silent mode
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to set silent selection for mode " + mode.getName(), e);
        }
    }

    /**
     * Updates UI components to reflect the final selection state
     */
    private void updateUIComponents(Structure structure, SelectionResult result) {
        NMATopComponent ntc = (NMATopComponent) WindowManager.getDefault()
                .findTopComponent(NMATopComponent.UNIQUE_NAME);

        if (ntc == null) {
            return;
        }

        // Update testListSel to reflect final state
        JList<NMA> testListSel = ntc.getTestListSel();
        if (testListSel != null) {
            updateListSelection(testListSel, result);
        }
    }

    /**
     * Updates JList selection to match the final state
     */
    private void updateListSelection(JList<NMA> list, SelectionResult result) {
        DefaultListModel<NMA> model = (DefaultListModel<NMA>) list.getModel();

        // Clear current selection
        list.clearSelection();

        // Build selection indices
        List<Integer> indicesToSelect = new ArrayList<>();

        for (int i = 0; i < model.getSize(); i++) {
            NMA mode = model.getElementAt(i);
            if (result.modesToSelect.contains(mode)
                    || (result.activeCombination != null
                    && result.activeCombination.getNmaSet().contains(mode))) {
                indicesToSelect.add(i);
            }
        }

        // Apply selection in one operation
        if (!indicesToSelect.isEmpty()) {
            int[] indices = indicesToSelect.stream().mapToInt(i -> i).toArray();
            list.setSelectedIndices(indices);
        }
    }

    /**
     * Triggers a single repaint of all affected charts
     */
    private void repaintAllAffectedCharts() {
        // Repaint the SingleNMA chart
        IDataset<? extends IDataItem_OLD> nmaDataset = controller.getDataset(NMADataType.NMA);
        if (nmaDataset != null) {
            nmaDataset.repaintJFreeChart();
        }

        // Repaint correlation chart if present
        IDataset<? extends IDataItem_OLD> correlationDataset = controller.getDataset(NMADataType.CORRELATION);
        if (correlationDataset != null) {
            correlationDataset.repaintJFreeChart();
        }

        LOG.log(Level.FINE, "Triggered repaint of all affected charts");
    }
}
