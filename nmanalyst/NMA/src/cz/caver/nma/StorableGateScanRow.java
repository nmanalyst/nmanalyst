package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.List;

/**
 * Storable counterpart of one row of the offline gate-scan table.
 *
 * <p>One row per canonical sign combination, 32 of them for a six-mode set. The
 * table is produced offline by {@code NMA/test/validation/signscan_allatom.py}
 * and imported through {@code cz.caver.nma.batch.GateScanTableImport}; this
 * class is what carries it into a saved workspace so the chart never has to
 * read the external JSON again.</p>
 *
 * <h2>EVERY VALUE FIELD IS A REFERENCE TYPE, DELIBERATELY</h2>
 *
 * Two of the thirty-two rows have no clean in-window peak, and for those SIX
 * fields are absent together: {@code peakCoeff}, {@code gateRadius},
 * {@code openingPct}, {@code constraintAtom}, {@code inLining} and
 * {@code windowEdge}. A primitive {@code double} or {@code boolean} cannot say
 * "absent" -- it would report 0.0 and false, which read as a real measurement of
 * a closed gate rather than as no measurement at all.
 *
 * <p>This is the same trap {@code StorableCombineNMAChart.conformerAmplitude}
 * fell into: it is a {@code float}, so a workspace predating the field
 * deserializes as 0.0f and the load path has to treat zero as "absent" (see the
 * comment on that field and the branch in
 * {@code NMAController.updateCombineChartSettings}). A genuine zero and a
 * missing value are indistinguishable there. Not repeated here.</p>
 *
 * <p>{@code cleanInWindow} is never null in data written by the importer, and
 * {@code run} is the empty string rather than null for the twenty-five
 * combinations that do not correspond to a documented run. Both are kept as
 * reference types anyway, so that the whole row reads uniformly and so that a
 * row deserialized from a partially-written workspace is recognisable.</p>
 *
 * @author pierreb
 */
@WorkspaceType(uuid = "16276e8d-df67-4d46-bbf0-f2ec3279d79d",
        fieldOrder = {"key", "phases", "peakCoeff", "gateRadius", "openingPct",
            "constraintAtom", "inLining", "windowEdge", "cleanInWindow", "run"})
public class StorableGateScanRow {

    /**
     * The canonical folder string, e.g. {@code comb_p11_p33_p36_m61_p63_p69}.
     * <p>
     * This is the identity the offline table and the live chart share. It is
     * the string {@code SignScanBatch.folderName} wrote, built by walking
     * {@code getNmaSet()} in order and emitting {@code p}/{@code m} plus the
     * 1-based mode number, so it encodes the mode ORDER and not merely the set.
     */
    @XStreamAlias("key")
    public String key;

    /**
     * The six signed 1-based mode numbers, in {@code getNmaSet()} order, e.g.
     * {@code [11, 33, 36, -61, 63, 69]}. Redundant with {@link #key} by
     * construction; kept because it is what a comparator can read without
     * re-parsing a string.
     */
    @XStreamAlias("phases")
    public List<Integer> phases;

    /**
     * The signed coefficient of the peak frame, in the TRAJECTORY convention
     * (coefficient applied per mode, no {@code 1/sqrt(M)} division). Canonical:
     * a chart column whose first phase is negative reaches this same frame at
     * {@code -peakCoeff}. Null when there is no clean in-window peak.
     */
    @XStreamAlias("peakCoeff")
    public Double peakCoeff;

    /** All-atom gate radius at the peak frame, Angstrom. Null when no peak. */
    @XStreamAlias("gateRadius")
    public Double gateRadius;

    /** Gate opening at the peak frame, percent of the reference radius. Null when no peak. */
    @XStreamAlias("openingPct")
    public Double openingPct;

    /** The atom setting the gate radius at the peak frame, e.g. {@code HIS176:CB}. Null when no peak. */
    @XStreamAlias("constraintAtom")
    public String constraintAtom;

    /**
     * {@code false} when the peak frame's constraining atom is outside the
     * reference lining, i.e. the application's own lining-pool estimate
     * over-reports the opening there. Null when no peak.
     */
    @XStreamAlias("inLining")
    public Boolean inLining;

    /** {@code true} when the peak sits at the harmonic-window edge. Null when no peak. */
    @XStreamAlias("windowEdge")
    public Boolean windowEdge;

    /** Whether this combination has any clean peak inside the harmonic window. */
    @XStreamAlias("cleanInWindow")
    public Boolean cleanInWindow;

    /** The documented run label (D, 2, B, C, A, N, 1) or the empty string. Never null. */
    @XStreamAlias("run")
    public String run;

    public StorableGateScanRow() {
        // For deserialization
    }
}
