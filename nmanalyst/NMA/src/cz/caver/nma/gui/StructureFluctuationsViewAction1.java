package cz.caver.nma.gui;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMAFluctuationListener;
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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.Action;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.actions.BooleanStateAction;

@ActionID(category = "View", id = "cz.caver.nma.gui.StructureFluctuationsViewAction")
@ActionRegistration(displayName = "Fluctuations", lazy = false)
@ActionReferences({
    @ActionReference(path = "Menu/Visualization", position = 80),
    //@ActionReference(path = "Toolbars/Structure Visualization", position = 80)
    @ActionReference(path = "Toolbars/Tools", position = 10)
})
public final class StructureFluctuationsViewAction1 extends BooleanStateAction implements IStructureRenderingListener,
        NMAListener, NMAFluctuationListener, IStructureActivityListener {

    private static final Log log = new Log(Functions.class);
    private RenderManager rm;
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private StructureColorController structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

    @Override
    protected void initialize() {
        super.initialize();
        putValue(Action.SHORT_DESCRIPTION, "Fluctuations");
        setBooleanState(false);
        setEnabled(false);
        rm = Lookup.getDefault().lookup(RenderManager.class);
        rm.registerListener(this);
        NMAController.getDefault().registerListener(this);

        init();
    }

    private void init() {
        nmaController.registerListener(this);
        structureController.addStructureActivityListener(this);
    }

    private HashSet<Structure> getSelectedStructuresFromFirst() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() == 0) {
                return null;
            }
            return structureController.getActiveStructures();
        } else {
            return Lookup.getDefault().lookup(StructureController.class
            ).getActiveDataItems();
        }
    }

    @Override
    public String getName() {
        return "Fluctuations";
    }

    /**
     * Its own 16/24 pair rather than the chart's {@code fluctuation.png}, which exists only at 24px
     * and is also {@code FluctuationTopComponent}'s icon — shrinking that would have shrunk the NMA
     * menu item with it.
     */
    @Override
    protected String iconResource() {
        return "resources/structure_fluctuations.png";
    }

    @Override
    public HelpCtx getHelpCtx() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {

    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {

    }

    /*@Override
    public void structureRenderingTypesChanged() {
        setBooleanState(false);
    }*/
    private Boolean verifyEnabled() {
        if (structureController.getActiveStructureCount() >= 1) {

            HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
            if (selectedStructures == null || selectedStructures.isEmpty()) {
                return false;
            }

            boolean anyEnable = selectedStructures.stream()
                    .anyMatch(structure -> {
                        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                        Map<NMA, Map<Residue, Double>> fluctMap = nmaController.getFluctMapRawByMode(structure);
                        return fluctMap != null /*&& !fluctMap.isEmpty()*/
                                && nmaResult.isPresent();
                    });

            return anyEnable;
        } else {
            return false;
        }
    }

    /**
     * The colouring of one structure once the fluctuations the action had to compute first are there. Called on the
     * event thread, by actionPerformed.
     */
    static void colourAfterComputation(StructureColorController structureColorController,
            ColoringStrategy nmaColoringStrategy, Structure structure) {
        // Set on every profile through the change that also reaches the
        // sticks of a structure that is not the Coloring panel's.
        if (structureColorController.getColorProfiles(structure) != null) {
            StructureColouringChange.apply(structureColorController, nmaColoringStrategy, structure);
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        // Get all selected structures
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            return;
        }

        // Split structures into those needing computation and those with cached results
        Map<Boolean, Set<Structure>> structuresByComputationState = selectedStructures.stream()
                .filter(structure -> {
                    Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                    return nmaResult.isPresent();
                })
                .collect(Collectors.groupingBy(
                        structure -> {
                            return !nmaController.getFluctMapRawByMode(structure).isEmpty();
                        },
                        Collectors.toSet()
                ));

        Set<Structure> structuresNeedingComputation = structuresByComputationState.getOrDefault(false, Collections.emptySet());
        Set<Structure> structuresWithCachedResults = structuresByComputationState.getOrDefault(true, Collections.emptySet());

        // Get the current toggle state
        boolean newState = getBooleanState();

        if (!newState) {
            // Set global flag for fluctuation coloring
            nmaController.setIsColorStrategyFluctWanted(true);

            // Handle structures with cached results immediately
            if (!structuresWithCachedResults.isEmpty()) {
                ColoringStrategy nmaColoringStrategy = structureColorController
                        .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");

                structuresWithCachedResults.forEach(structure -> {
                    try {
                        StructureColouringChange.apply(structureColorController, nmaColoringStrategy, structure);
                        nmaController.colorChangeForStructuresAndRefresh();

                        // Update state
                        nmaController.setActionFluctuationBooleanStructMap(structure, true);
                        updateStructureState(structure, true);
                        handleChainComputations(structure);

                        // TODO fire fluctuations Changed?
                    } catch (Exception ex) {
                        log.error("Error applying cached coloring strategy to structure: " + structure.getName(), ex);
                    }
                });
            }

            // Only proceed with computation if there are structures needing it
            if (!structuresNeedingComputation.isEmpty()) {
                // ============ NEW: Filter structures that can acquire lock ============
                Set<Structure> structuresReadyForComputation = new HashSet<>();
                for (Structure structure : structuresNeedingComputation) {
                    if (nmaController.tryStartFluctuationComputation(structure)) {
                        structuresReadyForComputation.add(structure);
                        log.info("Acquired fluctuation lock for: " + structure.getName() + " (menu button)");
                    } else {
                        log.warn("Fluctuation computation already in progress for: " + structure.getName()
                                + " - skipping (menu button)");
                    }
                }

                if (structuresReadyForComputation.isEmpty()) {
                    log.info("No structures available for computation (all locked)");
                    return;
                }

                // Lock structures needing computation
                structuresNeedingComputation.forEach(structure
                        -> structureController.lockStructureWrite(structure));

                // Create promises only for structures needing computation
                List<Promise<Void>> computationPromises = structuresNeedingComputation.stream()
                        .map(structure -> {
                            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                            nmaController.setIsFromWorkspaceVolatile(false);
                            return nmaController.computeFluctuations(nmaResult.get());
                        })
                        .collect(Collectors.toList());

                // Handle newly computed results
                Promises.all(computationPromises)
                        .whenComplete((voids, throwable) -> {
                            SwingUtilities.invokeLater(() -> {
                                // Unlock all structures first
                                structuresNeedingComputation.forEach(structure
                                        -> structureController.unlockStructureWrite(structure));

                                try {
                                    if (throwable == null) {
                                        // Moving the fluctuation fireing at whenComplete
                                        nmaController.fireFluctuationsComputed(new ArrayList<>(structuresNeedingComputation));

                                        ColoringStrategy nmaColoringStrategy = structureColorController
                                                .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");

                                        // Apply coloring to each structure sequentially
                                        for (Structure structure : structuresNeedingComputation) {
                                            try {
                                                colourAfterComputation(structureColorController, nmaColoringStrategy, structure);

                                                // Update state
                                                nmaController.setActionFluctuationBooleanStructMap(structure, true);
                                                updateStructureState(structure, true);
                                                handleChainComputations(structure);

                                                structureColorController.fireColoringChanged();
                                                RenderingRefresher.requestRefresh();
                                            } catch (Exception ex) {
                                                log.error("Error applying coloring strategy to structure: " + structure.getName(), ex);
                                            }
                                        }
                                    }
                                } finally {
                                    // ============ NEW: Release locks ============
                                    structuresReadyForComputation.forEach(structure -> {
                                        nmaController.endFluctuationComputation(structure);
                                        log.info("Released fluctuation lock for: " + structure.getName() + " (menu button)");
                                    });

                                    // Update button state after all operations
                                    updateFluctuationStrategyButtonState();
                                }
                            });
                        });
            }
        } else {
            // Set global flag for fluctuation coloring
            nmaController.setIsColorStrategyFluctWanted(false);

            ColoringStrategy atomColoringStrategy = structureColorController
                    .getColoringStrategy(structureColorController.ATOM_COLORING_TYPE, "Atom element (structure)");

            // Handle toggle off for all selected structures that have computed fluctuations
            selectedStructures.forEach(structure -> {
                if (!nmaController.getFluctMapRawByMode(structure).isEmpty()) {
                    try {
                        StructureColouringChange.apply(structureColorController, atomColoringStrategy, structure);
                        nmaController.setActionFluctuationBooleanStructMap(structure, false);
                        nmaController.colorChangeForStructuresAndRefresh();
                        updateStructureState(structure, false);
                    } catch (NullPointerException ex) {
                        RenderingRefresher.requestRefresh();
                    }
                }
            });
        }

        // Refresh the rendering
        updateFluctuationStrategyButtonState();
    }

    private void updateStructureState(Structure structure, boolean isOn) {
        Boolean currentState = nmaController.getFluctuationBooleanStructMap()
                .getOrDefault(structure, false);
        if (currentState != isOn) {
            nmaController.setFluctuationBooleanStructMap(structure, isOn);
        }
    }

    private void handleChainComputations(Structure structure) {
        List<Chain> structChains = structure.getChains().stream()
                .filter(c -> {
                    if (nmaController.getTempComputedForChainListByStruct(structure) != null) {
                        return nmaController.getTempComputedForChainListByStruct(structure).contains(c.getIdentifier());
                    }
                    return true;
                })
                .collect(Collectors.toList());
        nmaController.setActiveChainFluctuationsListByStruct(structure, structChains, true);
    }

    private void updateFluctuationStrategyButtonState() {
        HashSet<Structure> selectedStructures = getSelectedStructuresFromFirst();
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            setBooleanState(false);
            return;
        }

        boolean anyActive = selectedStructures.stream()
                .filter(structure -> !nmaController.getFluctMapRawByMode(structure).isEmpty())
                .anyMatch(structure
                        -> nmaController.getFluctuationBooleanStructMap().getOrDefault(structure, false));

        setBooleanState(anyActive);
    }

    @Override
    public void structureRenderingStarted() {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
    }

    @Override
    public void structureRenderingFinished() {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
        });
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
        // no reaction
    }

    @Override
    public void onFluctuationsComputed(List<Structure> structureList) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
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
    public void onFluctuationsChanged(Structure structures) {
        SwingUtilities.invokeLater(() -> {
            updateFluctuationStrategyButtonState();
        });
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
            updateFluctuationStrategyButtonState();
        });
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        SwingUtilities.invokeLater(() -> {
            if (verifyEnabled() != null) {
                setEnabled(verifyEnabled());
            }
            updateFluctuationStrategyButtonState();
        });
    }

    @Override
    public void onComparativeModeActivated() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onComparativeModeDeactivated() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onStructuralAlignmentModeActivated() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void onStructuresAlignmentComputed() {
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
        return null;
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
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
