package cz.caver.nma.gui;

import cz.caver.nma.NMACombinationDataset;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataItem;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMADataset;
import cz.caver.nma.properties.NMAPropertyID;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.logging.Logger;
import javax.swing.JCheckBox;
import javax.swing.SwingUtilities;
import net.tascalate.concurrent.Promise;
import org.jfree.data.Range;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.windows.TopComponent;

/**
 * Shared behaviour for the "Include tunnel wall sway" checkbox that appears on
 * both the SNMV ({@link SingleNMATopComponent}) and the CNMV
 * ({@link CombineNMATopComponent}). Both checkboxes drive the one shared
 * {@code overlapIncludeRigidWallMotion} flag through the one async refresh, and
 * both gate their enabled state and sync their tick the same way, so the two can
 * never disagree.
 *
 * <p>This is view state only. Toggling flips the shared flag, rebuilds the SPHERE
 * OVERLAP colour range off the EDT from the already stored per-cell values, then
 * repaints. It never recomputes geometry.</p>
 *
 * @author pierreb
 */
final class WallSwaySupport {

    /**
     * Ungated logger for the SPHERE OVERLAP gate lines. Named outside the
     * cz.caver.nma subtree on purpose, so the production NMA log switch does not
     * silence these lines. Kept in for now by request.
     */
    static final Logger OVERLAP_GATE_LOG = Logger.getLogger("NMAnalyst.OverlapGate");

    /**
     * Tooltips are HTML with a fixed body width so Swing wraps them. Plain text
     * would render as one full-width band.
     */
    private static final String UNCHECKED_TIP
            = "<html><body style='width:280px'>Tunnel radius change only."
            + " Check to also include the rigid sway of the wall.</body></html>";

    private static final String CHECKED_TIP
            = "<html><body style='width:280px'>Tunnel radius change plus the rigid sway of the wall."
            + " Uncheck for radius change only.</body></html>";

    private static final String DISABLED_TIP
            = "<html><body style='width:280px'>Available only for SPHERE OVERLAP on a freshly"
            + " computed chart. Recompute if this chart was restored from a workspace.</body></html>";

    private WallSwaySupport() {
    }

    /**
     * @param property the chart's selected property
     * @return true when the selected property is SPHERE OVERLAP
     */
    static boolean isOverlapProperty(GenericProperty property) {
        if (property == null) {
            return false;
        }
        try {
            return PropertyController_OLD.getDefault().getIdentifier(property) == NMAPropertyID.SPHERE_OVERLAP;
        } catch (Exception ex) {
            return false;
        }
    }

    /**
     * @param controller the NMA controller
     * @param type which chart's dataset to sample
     * @return true when the displayed dataset carries the total (wall-sway) value.
     * Guards against a null or empty item list and never throws.
     */
    static boolean datasetCarriesOverlapTotal(NMAController controller, NMADataType type) {
        NMADataset dataset = controller.getDataset(type);
        if (dataset == null) {
            return false;
        }
        List<NMADataItem> items = dataset.getDataItems();
        if (items == null || items.isEmpty()) {
            return false;
        }
        NMADataItem first = items.get(0);
        return first != null && first.hasOverlapTotal();
    }

    /**
     * Sets one checkbox's enabled state, tooltip and tick to match the current
     * property, dataset and shared flag. Enabled only when the selected property
     * is SPHERE OVERLAP and the dataset carries totals; the tooltip explains why
     * when it is off. setSelected does not fire an ActionEvent, so the tick sync
     * cannot re-enter the toggle handler.
     *
     * @param box the checkbox
     * @param controller the NMA controller
     * @param selectedProperty the chart's selected property
     * @param datasetType which chart's dataset to sample
     */
    static void updateCheckbox(JCheckBox box, NMAController controller,
            GenericProperty selectedProperty, NMADataType datasetType) {
        boolean enable = isOverlapProperty(selectedProperty)
                && datasetCarriesOverlapTotal(controller, datasetType);
        boolean flag = controller.isOverlapIncludeRigidWallMotion();
        box.setEnabled(enable);
        // The tooltip tracks the flag, not just the enabled state, so it stops
        // describing the unchecked case once the box is checked.
        if (!enable) {
            box.setToolTipText(DISABLED_TIP);
        } else {
            box.setToolTipText(flag ? CHECKED_TIP : UNCHECKED_TIP);
        }
        if (box.isSelected() != flag) {
            box.setSelected(flag);
        }
    }

    /**
     * Applies the SPHERE OVERLAP display variant for both charts. The flag is a
     * volatile write kept on the EDT before dispatch so the display accessor and
     * the background recompute both see the new value; the O(items) range
     * recompute runs on the controller's shared executor; the repaint, the plot
     * reset, the gate logging and the checkbox sync return to the EDT.
     *
     * @param controller the NMA controller
     * @param includeRigid the new flag value
     */
    static void applyToggle(NMAController controller, boolean includeRigid) {
        controller.setOverlapIncludeRigidWallMotion(includeRigid);
        OVERLAP_GATE_LOG.info("Overlap variant toggled: includeRigidWallMotion=" + includeRigid
                + " (" + (includeRigid ? "TOTAL" : "DEFORMATION") + ")");

        // Sync immediately on the EDT so the tooltip and both ticks track the flag
        // straight away, even if the async refresh is later superseded or fails.
        syncOpenCheckboxes();

        // Same progress-handle idiom the heavier computations use, so the work shows
        // in the usual bottom-right status area. The initial delay means a fast
        // toggle finishes before the bar would ever appear.
        final ProgressHandle progress = ProgressHandleFactory.createHandle(
                "Updating tunnel wall sway view");
        progress.setInitialDelay(300);
        progress.start();
        progress.switchToIndeterminate();

        Promise<NMAController.OverlapRefreshResult> promise = controller.refreshOverlapVariantRangesAsync();
        promise.whenComplete((result, error)
                -> SwingUtilities.invokeLater(() -> {
                    // finish() in a finally, so a superseded, cancelled or failed
                    // refresh can never leave an orphaned progress bar behind.
                    try {
                        complete(controller, result, error);
                    } finally {
                        progress.finish();
                    }
                }));
    }

    /**
     * EDT completion for a toggle: applies only the latest toggle's ranges (older
     * ones were superseded by generation or cancelled), logs the final range for
     * each refreshed chart, resets the SNMV plot so it rescales deterministically,
     * repaints, and re-syncs both checkboxes. Runs on the EDT.
     */
    private static void complete(NMAController controller,
            NMAController.OverlapRefreshResult result, Throwable error) {
        if (error != null) {
            if (error instanceof CancellationException
                    || error.getCause() instanceof CancellationException) {
                return;
            }
            OVERLAP_GATE_LOG.info("Overlap variant refresh failed: " + error.getMessage());
            return;
        }
        if (result == null || result.getGeneration() != controller.getOverlapRefreshGeneration()) {
            return;
        }

        NMADataset nmaDataset = controller.getDataset(NMADataType.NMA);
        if (nmaDataset != null && result.hasSnmv()) {
            logRange("SNMV", result.getSnmvRange());
            for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
                if (tc instanceof SingleNMATopComponent) {
                    ((SingleNMATopComponent) tc).resetSingleNMAPlotRenderingState();
                }
            }
            nmaDataset.repaintJFreeChart();
        }

        NMACombinationDataset combineDataset = controller.getDataset(NMADataType.COMBINE);
        if (combineDataset != null && result.hasCnmv()) {
            logRange("CNMV", result.getCnmvRange());
            combineDataset.repaintJFreeChart();
        }

        syncOpenCheckboxes();
    }

    /**
     * Re-syncs every open SNMV and CNMV checkbox from the shared flag, so both
     * stay consistent when both charts are open. Call on the EDT.
     */
    static void syncOpenCheckboxes() {
        for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
            if (tc instanceof SingleNMATopComponent) {
                ((SingleNMATopComponent) tc).refreshWallSwayCheckbox();
            } else if (tc instanceof CombineNMATopComponent) {
                ((CombineNMATopComponent) tc).refreshWallSwayCheckbox();
            }
        }
    }

    private static void logRange(String view, Range range) {
        if (range != null) {
            OVERLAP_GATE_LOG.info(view + " SPHERE OVERLAP range after refresh: ["
                    + range.getLowerBound() + ", " + range.getUpperBound() + "]");
        } else {
            OVERLAP_GATE_LOG.info(view + " SPHERE OVERLAP range after refresh: null");
        }
    }
}
