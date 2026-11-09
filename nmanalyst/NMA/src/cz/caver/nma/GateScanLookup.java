package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.model.NMACombination;

/**
 * One combination's gate-scan row, resolved against the loaded workspace and
 * verified before it is handed out.
 *
 * <p>WHY THIS EXISTS RATHER THAN A DIRECT MAP GET. The controller's table is
 * cleared on the combinations lifecycle, not on mode change, so a user who
 * changes modes after a scan still holds a stale table. A raw
 * {@code table.getRow(foldedKey(combo))} would happily return another
 * combination's numbers under this combination's name. The provenance check is
 * what stops that, and it is the SAME check the column comparator applies —
 * {@link NMACombinationDataset#provenanceMatches} — not a second copy of the
 * rule that could drift from it.</p>
 *
 * <p>WHY IT LIVES IN THIS PACKAGE. {@code provenanceMatches} is package-private.
 * Placing the helper beside it reuses the one implementation; placing it in
 * {@code cz.caver.nma.gui} would have forced either a visibility change on the
 * comparator's class or a duplicate of the rule. Neither is worth a tooltip.</p>
 *
 * <p>INDEPENDENT OF THE COLUMN ORDER, deliberately. {@link
 * NMACombinationDataset#getGateOrdering()} is null whenever the chart is in
 * mode-number order, because nothing needs ranking colours there. A reader
 * asking what a column measured is asking the same question in either order, so
 * this path resolves from the table directly and answers in both.</p>
 *
 * <p>Read-only: nothing here mutates the table, the controller or the dataset.</p>
 *
 * @author pierreb
 */
public final class GateScanLookup {

    private GateScanLookup() {
    }

    /**
     * The outcome of one lookup. Always non-null so a caller never has to
     * distinguish "no table" from "no row" by catching a null.
     */
    public static final class Result {

        /** The verified row, or null when there is none to show. */
        public final StorableGateScanRow row;
        /** True when this column is the mirror half and {@code peakCoeff} displays negated. */
        public final boolean folded;
        /** Why there is no row, for the caller to show; null when {@link #row} is set. */
        public final String unavailableReason;

        private Result(StorableGateScanRow row, boolean folded, String unavailableReason) {
            this.row = row;
            this.folded = folded;
            this.unavailableReason = unavailableReason;
        }

        public boolean hasRow() {
            return row != null;
        }

        /**
         * The peak coefficient as this column displays it: sign-flipped for a
         * folded column, because the stored row describes the canonical half.
         * The frame properties — gate radius, opening, constraining atom — are
         * NOT flipped; they describe a geometry, not a direction.
         *
         * @return the signed coefficient, or null when unavailable
         */
        public Double displayPeakCoeff() {
            if (row == null || row.peakCoeff == null) {
                return null;
            }
            return folded ? -row.peakCoeff : row.peakCoeff;
        }
    }

    private static final Result NO_TABLE = new Result(null, false, "no gate-scan table loaded");
    private static final Result STALE = new Result(null, false, "gate-scan table describes a different chart");
    private static final Result NO_ROW = new Result(null, false, "no clean in-window peak for this combination");

    /**
     * Whether a gate-scan table is loaded AND describes THIS chart.
     *
     * <p>Separate from {@link #resolve} because the two answer different
     * questions. This one asks whether ranking is available at all — the
     * question the column-order control has to answer before offering it — and
     * is true even for a combination the scan could not measure cleanly.
     * {@code resolve} then asks what that table says about one column.</p>
     *
     * <p>Needs a sample combination only because the provenance check compares
     * the ORDERED mode vector; any column of the chart carries the same one.</p>
     *
     * @param sample any combination from the chart; may be null
     * @return true when the loaded table vouches for this structure, tunnel and
     * mode set
     */
    public static boolean tableMatchesChart(NMACombination sample) {
        NMAController controller = NMAController.getDefault();
        if (controller == null || sample == null) {
            return false;
        }
        Structure structure = controller.getSelectedStructure();
        if (structure == null) {
            return false;
        }
        GateScanTable table = controller.getGateScanTableByStruct(structure);
        if (table == null) {
            return false;
        }
        // the shown CNMV chart's own tunnel (its display record), not the active tunnel: a tunnel switch that keeps the
        // chart on screen leaves its readouts as they were; the active tunnel only when no record names the chart
        // (B2c-3, T39)
        cz.caver.nma.model.TunnelChartResult shown = controller.getShownCnmvChartKey(structure);
        Tunnel tunnel = shown != null && shown.getTunnel() != null ? shown.getTunnel()
                : controller.getActiveTunnelByStruct(structure);
        return NMACombinationDataset.provenanceMatches(table, structure, tunnel, sample);
    }

    /**
     * Resolves the gate-scan row for one chart column.
     *
     * <p>Cheap enough for a repaint: one map get for the table, a six-element
     * provenance comparison, one key build and one map get for the row.</p>
     *
     * @param combination the column's combination; may be null
     * @return the verified row, or a Result carrying the reason there is none;
     * never null
     */
    public static Result resolve(NMACombination combination) {
        if (combination == null) {
            return NO_TABLE;
        }
        NMAController controller = NMAController.getDefault();
        if (controller == null) {
            return NO_TABLE;
        }
        Structure structure = controller.getSelectedStructure();
        if (structure == null) {
            return NO_TABLE;
        }
        GateScanTable table = controller.getGateScanTableByStruct(structure);
        if (table == null) {
            return NO_TABLE;
        }
        if (!tableMatchesChart(combination)) {
            return STALE;
        }

        // The folded key, so the mirror half reads the canonical row it belongs
        // to rather than missing. isFolded records which half asked, which is
        // what decides the displayed sign.
        StorableGateScanRow row = table.getRow(GateScanTable.foldedKey(combination));
        if (row == null) {
            return NO_ROW;
        }
        return new Result(row, GateScanTable.isFolded(combination), null);
    }
}
