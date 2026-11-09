package cz.caver.nma.model;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import java.awt.Color;
import java.util.*;
import org.openide.util.Lookup;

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
        // HOVER IS NO LONGER THE ONLY CHANCE TO READ A COLUMN. This used to say it
        // was, because selecting a column was the same click that launched the
        // trajectory, leaving no "selected but not yet computing" state to read
        // from. onSelectionChanged no longer computes anything, so the CNMV's
        // conformer readout now covers the selected column and this covers the one
        // merely under the cursor. Both are still worth having: hovering answers
        // "what would this column give me" without disturbing the selection.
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

    /**
     * This column's canonical gate-scan key, for the selection log lines.
     * <p>
     * The UNFOLDED key, deliberately: the log records which column the operator
     * clicked, not which table row it would be looked up under. Never throws —
     * {@code canonicalKey} returns null for a combination with no modes or
     * phases, which is rendered rather than propagated.
     */
    private String canonicalKeyForLog() {
        String key = cz.caver.nma.GateScanTable.canonicalKey(this);
        return key == null ? "unresolved" : key;
    }

    /**
     * Deselects this column on the chart without its selection event, as the controller's clear of the structure's
     * column reaches the chart (B2e: the chart showed a column the controller no longer held).
     */
    public void deselectQuietly() {
        selectedObj.remove(this);
        setSelected(false, true);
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

                    // SELECTION ONLY. Selecting a column used to launch the conformer
                    // trajectory from this very block: it stopped any running
                    // animation, disabled the GUI, called computeCombineTrajFromChart
                    // and moved the 3D view, all on one Option+click.
                    //
                    // WHY THAT HAD TO GO. It made "look at this column" and "commit to
                    // building it" the same gesture, so there was no state in which a
                    // column was chosen but not yet computing — which is precisely the
                    // state the conformer readout and the gate tooltip have to read
                    // from. It also meant an operator scanning across ranked columns
                    // paid a full trajectory per glance.
                    //
                    // The trajectory now belongs to the explicit "Compute conformer
                    // trajectory" button on the CNMV, which runs the same chain
                    // (computeCombineTrajFromChart) against the same state this block
                    // still establishes: activeCnmvPhaseSelection above, and the
                    // dataset selection event below.
                    //
                    // NOTHING ELSE IS REMOVED. The phase write, the per-item selection
                    // flags and the event that repaints the header all still happen, so
                    // the blue box and every downstream reader behave exactly as before.
                    LOG_NMA.info("CNMV_COLUMN_SELECTED key=" + canonicalKeyForLog()
                            + " phases=" + getPhases()
                            + " — selection only, no trajectory computed");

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

                    LOG_NMA.info("CNMV_COLUMN_DESELECTED key=" + canonicalKeyForLog());

                    for (NMADataItem d : nmaDataset.getDataItems()) {
                        if (d.getModeCombination() != null
                                && d.getModeCombination() == currentNmaComb) {
                            d.setSelected(false, true);
                        }
                    }
                    nmaDataset.fireDatasetItemsSelectionModifiedEvent(nmaDataset.getDataItems());
                    nmaController.setActiveCombinationByStruct(
                            nmaController.getSelectedStructure(), null, true, false);
                    nmaController.clearActiveCnmvPhaseSelection(getStructure());
                }
            }
        });
    }
}
