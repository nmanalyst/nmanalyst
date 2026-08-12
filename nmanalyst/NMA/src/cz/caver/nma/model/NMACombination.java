package cz.caver.nma.model;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.gui.NMATopComponent;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import java.awt.Color;
import java.util.*;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 *
 * @author
 */
public class NMACombination extends DefaultDataItem_OLD implements Iterable<NMACombination>, Comparable<NMACombination> {

    private final LinkedHashSet<NMA> nmaSet;
    private List<Float> phases = new ArrayList<>();
    private Color color;
    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    private final TunnelController tunnelController = Lookup.getDefault().lookup(TunnelController.class);
    private final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private int internalId;
    private static List<NMACombination> selectedObj = new ArrayList<>();
    private Structure structure; // Added Structure attribute
    private static final Log LOG_NMA = new Log(NMACombination.class);

    public NMACombination(int id, Structure structure, LinkedHashSet<NMA> nmaSet, Color color) {
        if (nmaSet == null || nmaSet.size() < 2) {
            throw new IllegalArgumentException("nmaSet cannot be null and must contain at least two NMAs");
        }

        // Verify all NMAs have the same structure
        Iterator<NMA> iterator = nmaSet.iterator();

        while (iterator.hasNext()) {
            NMA nma = iterator.next();
            if (!structure.equals(nma.getStructure())) {
                throw new IllegalArgumentException("All NMAs must have the same structure");
            }
        }

        this.nmaSet = new LinkedHashSet<>(nmaSet);
        this.color = color;
        this.internalId = id;
        this.structure = structure; // Initialize structure from NMAs
    }

    public void addToNmaSet(Collection<NMA> nmasToAdd) {
        if (nmasToAdd == null || nmasToAdd.isEmpty()) {
            throw new IllegalArgumentException("nmasToAdd cannot be null or empty");
        }

        // Verify all NMAs to be added have the same structure as this NMACombination
        for (NMA nmaToAdd : nmasToAdd) {
            if (nmaToAdd == null) {
                throw new IllegalArgumentException("nmaToAdd cannot be null");
            }
            if (!this.structure.equals(nmaToAdd.getStructure())) {
                throw new IllegalArgumentException("NMA must have the same structure as this NMACombination");
            }
            nmaSet.add(nmaToAdd);
        }
    }

    public void removeFromNmaSet(Collection<NMA> nmasToRemove) {
        if (nmasToRemove == null || nmasToRemove.isEmpty()) {
            throw new IllegalArgumentException("nmasToRemove cannot be null or empty");
        }
        // Calculate if removal would make nmaSet size less than 2
        Set<NMA> tempSet = new HashSet<>(nmaSet);
        tempSet.removeAll(nmasToRemove);
        if (tempSet.size() < 2) {
            // Cannot remove as it would make nmaSet size less than 2
            // Do nothing
        } else {
            // Safe to remove NMAs
            nmaSet.removeAll(nmasToRemove);
        }
    }

    public Set<NMA> getNmaSet() {
        return Collections.unmodifiableSet(nmaSet);
    }

    // Getter and setter for structure
    public Structure getStructure() {
        return structure;
    }

    // Removed setNmaSet method to prevent setting the set to size less than 2
    public int getActiveModeCombinationCount() {
        return nmaSet.size();
    }

    public boolean isActive(NMA mt) {
        return nmaSet.contains(mt);
    }

    public List<Float> getPhases() {
        return phases;
    }

    public void setPhases(List<Float> phases) {
        if (phases == null) {
            throw new IllegalArgumentException("phases cannot be null");
        }
        this.phases = phases;
    }

    public Color getColor() {
        return color;
    }

    public void setColor(Color color) {
        if (color == null) {
            throw new IllegalArgumentException("color cannot be null");
        }
        this.color = color;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof NMACombination)) {
            return false;
        }

        NMACombination other = (NMACombination) obj;
        return this.internalId == other.internalId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(internalId);
    }

    /**
     * Returns an internal ID.
     */
    public int getInternalId() {
        return internalId;
    }

    @Override
    public Iterator<NMACombination> iterator() {
        // Implement the iterator if needed, or throw UnsupportedOperationException if not applicable
        throw new UnsupportedOperationException("Iterator not supported for NMACombination");
    }

    @Override
    public int compareTo(NMACombination o) {
        return Integer.compare(this.internalId, o.internalId);
    }

    /**
     * Returns a human-readable representation of this combination for tooltip
     * display: the signed mode numbers in bracket form, e.g.
     * {@code [13, -14, 15]}. Mode numbers are 1-indexed to match the
     * user-facing convention used everywhere else in the UI (mode labels,
     * readout label, NMA.name).
     * <p>
     * Overrides the default {@link DefaultDataItem_OLD#getToolTipText()} which
     * would otherwise dump the item's raw property map — useful for debugging
     * but not meaningful for end users hovering a column header.
     */
    @Override
    public String getToolTipText() {
        if (nmaSet == null || phases == null || nmaSet.isEmpty() || phases.isEmpty()) {
            return super.getToolTipText();
        }
        StringBuilder sb = new StringBuilder("[");
        java.util.Iterator<NMA> modeIt = nmaSet.iterator();
        java.util.Iterator<Float> phaseIt = phases.iterator();
        boolean first = true;
        while (modeIt.hasNext() && phaseIt.hasNext()) {
            if (!first) {
                sb.append(", ");
            }
            int modeNumber = modeIt.next().getNumber() + 1;
            Float phase = phaseIt.next();
            boolean neg = phase != null && !Float.isNaN(phase) && phase < 0f;
            sb.append(neg ? "-" : "").append(modeNumber);
            first = false;
        }
        sb.append("]");

        // Predicted-RMSD readout, on HOVER.
        //
        // It cannot live next to the conformer amplitude control as a live readout
        // for the SELECTED column, because the click that selects a column is the
        // same click that launches the trajectory asynchronously (see
        // onSelectionChanged below). There is no "selected but not yet computing"
        // state to read from, so hover is the only point at which the user can see
        // a column's number before committing to it.
        //
        // ONE LINE, RMSD ONLY. The combination itself is already shown by the
        // panel's own readout label, which the same hover updates, so repeating it
        // here made the tooltip wide enough to overhang the chart. K and the Calpha
        // count also live on that label; the tooltip carries only the number the
        // user is hovering to find.
        //
        // Pure read: getPredictedK touches only map lookups, an atom stream filter
        // and NMA.getVibrationalAtomMap(). It does not reach compSphereVecLocal, it
        // starts no trajectory and it computes no snapshot.
        Double k = nmaController.getPredictedK(this);
        if (k == null || Double.isNaN(k)) {
            return "Hovered combination: predicted RMSD not available";
        }
        float trajAmp = nmaController.getConformerAmplitude();
        return String.format("Hovered combination: predicted Calpha RMSD %.3f A at amplitude %.2f",
                Math.abs(trajAmp) * k, trajAmp);
    }

    @Override
    protected void onSelectionChanged() {
        super.onSelectionChanged();
        NMACombination currentNmaComb = this;

        // Make sure we run on EDT for UI updates
        java.awt.EventQueue.invokeLater(() -> {
            LOG_NMA.debug((isSelected() ? "selected: " : "deselected: ") + this.toString());
            NMADataset nmaDataset = nmaController.getDataset(NMADataType.COMBINE);
            if (nmaDataset != null) {
                if (isSelected()) {
                    // Update selection state
                    for (NMACombination nmc : selectedObj) {
                        nmc.setSelected(false, true);
                    }
                    selectedObj.clear();
                    selectedObj.add(currentNmaComb);

                    // Update dataset items
                    for (NMADataItem d : nmaDataset.getDataItems()) {
                        if (d.getModeCombination() != null
                                && d.getModeCombination() == currentNmaComb) {
                            d.setSelected(true, true);
                        } else {
                            d.setSelected(false, true);
                        }
                    }

                    // REMOVED: Don't set phase selection here — it triggers overlay
                    // computation that races with trajectory. Moved to whenComplete above
                    // ============ FIX: Track CNMV phase selection for 3D coloring ============
                    // If this NMACombination has phases set (i.e., it came from a CNMV column header),
                    // store it so the 3D tunnel overlay uses these exact phases.
                    if (currentNmaComb.getPhases() != null && !currentNmaComb.getPhases().isEmpty()) {
                        nmaController.setActiveCnmvPhaseSelection(currentNmaComb);
                    }

                    // Stop animation if playing. Guard against:
                    //   - no active structure (NPE on .getFirstActiveDataItem())
                    //   - DynamicsController in a state where .stop() trips on null internals
                    //     when nothing is currently playing (pre-existing issue in the
                    //     controller, surfaces when the user Ctrl+clicks a CNMV column
                    //     before ever starting a trajectory).
                    try {
                        Structure active = structureController.getFirstActiveDataItem();
                        if (active != null && active.isDynamic()) {
                            DynamicsController.getDefault().stop();
                        }
                    } catch (NullPointerException npe) {
                        // DynamicsController.stop() can throw if it's asked to stop when
                        // nothing is running. Safe to swallow — the goal of the call was to
                        // halt any active trajectory, and there isn't one.
                        LOG_NMA.debug("Skipping trajectory stop — nothing to stop: " + npe.getMessage());
                    }

                    // Disable UI components during computation
                    StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                            .findTopComponent(StructureTopComponent.UNIQUE_ID);
                    if (stc != null) {
                        stc.getStructurePanel(
                                structureController.getFirstActiveDataItem()).setCloseEnabled(false);
                    }

                    // Compute trajectory with the new EDT-safe implementation
                    try {
                        nmaController.computeCombineTrajFromChart()
                                .whenComplete((r, t) -> {
                                    // Re-enable all GUI components after computation on EDT
                                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                                        // Re-enable UI components
                                        ((NMATopComponent) WindowManager.getDefault()
                                                .findTopComponent(NMATopComponent.UNIQUE_NAME))
                                                .setGUIEnabled(true, false, false);

                                        // Re-enable structure removal
                                        StructureTopComponent stc2 = (StructureTopComponent) WindowManager.getDefault()
                                                .findTopComponent(StructureTopComponent.UNIQUE_ID);
                                        if (stc2 != null) {
                                            stc2.getStructurePanel(
                                                    structureController.getFirstActiveDataItem()).setCloseEnabled(true);
                                        }
                                    });

                                    // ============ FIX: Trigger overlay AFTER trajectory is done ============
                                    // The overlay uses shared sphereAtomMap/sphereDispMap which are
                                    // also used by the trajectory computation. Setting the phase
                                    // selection here ensures the overlay only starts when shared
                                    // maps are no longer in use.
                                    if (t == null) { // Only if trajectory succeeded
                                        if (currentNmaComb.getPhases() != null
                                                && !currentNmaComb.getPhases().isEmpty()) {
                                            nmaController.setActiveCnmvPhaseSelection(currentNmaComb);
                                        }
                                    }
                                });
                    } catch (Exception ex) {
                        Exceptions.printStackTrace(ex);

                        // Re-enable UI on exception
                        WindowManager.getDefault().invokeWhenUIReady(() -> {
                            ((NMATopComponent) WindowManager.getDefault()
                                    .findTopComponent(NMATopComponent.UNIQUE_NAME))
                                    .setGUIEnabled(true, false, false);

                            // Re-enable structure removal
                            if (stc != null) {
                                stc.getStructurePanel(
                                        structureController.getFirstActiveDataItem()).setCloseEnabled(true);
                            }
                        });
                    }

                    // Fire dataset event
                    nmaDataset.fireDatasetItemsSelectionModifiedEvent(nmaDataset.getDataItems());
                } else {
                    // Handle deselection
                    //
                    // Drop this combination from the selected list. Without it
                    // the list keeps naming a combination that is no longer
                    // selected, and the next time the SAME column is selected
                    // the loop in the branch above runs over that stale entry
                    // and calls setSelected(false, true) on the combination
                    // that was just selected. That write is not silent: only
                    // onSelectionChanged is suppressed by the flag, while
                    // fireDataItemSelectionChangedEvent still fires (see
                    // DefaultDataItem_OLD.setSelected), so the column paints
                    // selected and then immediately deselected within the one
                    // gesture.
                    //
                    // Pruned here rather than skipped in the reader: the list
                    // is meant to name what is currently selected, and leaving
                    // it stale while working around it at the point of use
                    // leaves the same trap for the next reader. equals() is by
                    // internalId, so remove() matches this instance.
                    selectedObj.remove(currentNmaComb);

                    for (NMADataItem d : nmaDataset.getDataItems()) {
                        if (d.getModeCombination() != null
                                && d.getModeCombination() == currentNmaComb) {
                            d.setSelected(false, true);
                        }
                    }
                    nmaDataset.fireDatasetItemsSelectionModifiedEvent(nmaDataset.getDataItems());
                    nmaController.setActiveCombinationByStruct(
                            nmaController.getSelectedStructure(), null, true, false);
                    nmaController.clearActiveCnmvPhaseSelection();
                }
            }
        });
    }
}
