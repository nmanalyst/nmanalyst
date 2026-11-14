package cz.caver.nma;

import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.model.NMACombination;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The imported gate-scan table for one structure: a provenance block and the
 * rows it vouches for, held together.
 *
 * <p>ONE OBJECT RATHER THAN TWO PARALLEL MAPS, so the two halves cannot get out
 * of step. Rows without their provenance cannot be verified against the loaded
 * workspace, and provenance without rows describes nothing; there is no state in
 * which one is meaningful alone, so there is no state in which they should be
 * separately assignable.</p>
 *
 * <p>Immutable once built. The importer constructs one after both of its guards
 * pass, and the controller then holds it verbatim; nothing mutates it
 * afterwards.</p>
 *
 * @author pierreb
 */
public final class GateScanTable {

    private final StorableGateScanProvenance provenance;
    private final List<StorableGateScanRow> rows;
    private final Map<String, StorableGateScanRow> rowsByKey;

    /**
     * @param provenance the block describing which run the rows came from, not null
     * @param rows the canonical rows, not null; the list is defensively copied
     */
    public GateScanTable(StorableGateScanProvenance provenance, List<StorableGateScanRow> rows) {
        if (provenance == null) {
            throw new IllegalArgumentException("provenance cannot be null");
        }
        if (rows == null) {
            throw new IllegalArgumentException("rows cannot be null");
        }
        this.provenance = provenance;
        this.rows = Collections.unmodifiableList(new java.util.ArrayList<>(rows));

        // Insertion-ordered so the lookup map iterates in the file's ranked
        // order, which is what makes a logged dump comparable to the offline
        // table a reviewer read.
        Map<String, StorableGateScanRow> index = new LinkedHashMap<>(rows.size() * 2);
        for (StorableGateScanRow row : this.rows) {
            if (row != null && row.key != null) {
                index.put(row.key, row);
            }
        }
        this.rowsByKey = Collections.unmodifiableMap(index);
    }

    public StorableGateScanProvenance getProvenance() {
        return provenance;
    }

    /**
     * The tunnel a restored table was made for, at run time only (nothing stored): a tunnel of another tunnel set
     * with the same name and CAVER id is not this table's. Null for a table not tied to one (read by name and id).
     */
    private volatile Tunnel tunnel;

    public Tunnel getTunnel() {
        return tunnel;
    }

    public void setTunnel(Tunnel tunnel) {
        this.tunnel = tunnel;
    }

    /** The rows in the order they were imported, which is the offline ranked order. */
    public List<StorableGateScanRow> getRows() {
        return rows;
    }

    /**
     * Looks a row up by its canonical folder string.
     *
     * <p>THE CALLER FOLDS, NOT THIS METHOD. A live chart has 2^M columns while
     * the table has 2^(M-1) rows, because a sign vector and its all-flipped
     * negation are the same sweep traversed in reverse. A column whose first
     * phase is negative must have all its signs negated before the key is built,
     * and must then flip the sign of {@code peakCoeff} for display. That folding
     * is a property of the column being asked about, not of the table, so it is
     * deliberately not done here.</p>
     *
     * @param canonicalKey e.g. {@code comb_p11_p33_p36_m61_p63_p69}
     * @return the row, or null when the key is not in the table
     */
    public StorableGateScanRow getRow(String canonicalKey) {
        return canonicalKey == null ? null : rowsByKey.get(canonicalKey);
    }

    public int size() {
        return rows.size();
    }

    // =====================================================================
    // The key producer. ONE definition, read side and write side.
    // =====================================================================
    /**
     * The folder string for a signed mode vector: {@code comb_p11_m33_p36_…}.
     *
     * <p>THE SINGLE DEFINITION. The batch writes its per-combination folders
     * with this, the table is keyed by it, and the chart rebuilds it from a live
     * combination to look a row up. Two implementations of this string would be
     * two chances to disagree silently — a lookup that misses returns null, which
     * is indistinguishable from "no row for that combination".</p>
     *
     * @param modeNumbers1Based mode numbers as displayed, i.e. {@code getNumber() + 1}
     * @param signs one per mode, negative meaning {@code m}
     */
    public static String canonicalKey(int[] modeNumbers1Based, float[] signs) {
        StringBuilder sb = new StringBuilder("comb");
        for (int i = 0; i < modeNumbers1Based.length; i++) {
            sb.append('_').append(signs[i] < 0f ? 'm' : 'p').append(modeNumbers1Based[i]);
        }
        return sb.toString();
    }

    /**
     * The key for a live combination, as it stands — no folding.
     *
     * <p>Walks {@code getNmaSet()} paired positionally with {@code getPhases()},
     * the same alignment {@code getColumnKeyDataItem} and {@code binaryPhaseValue}
     * rely on. A null or NaN phase counts as positive, matching
     * {@code binaryPhaseValue}'s guard, so an odd state produces a key rather
     * than an exception.</p>
     *
     * @return the key, or null when the combination carries no modes or phases
     */
    public static String canonicalKey(NMACombination combination) {
        return buildKey(combination, false);
    }

    /**
     * The key of the canonical HALF of the fold: the sign vector with its first
     * mode positive.
     *
     * <p>WHY THE FOLD EXISTS. A live chart has 2^M columns; the table has
     * 2^(M-1) rows, because a sign vector and its all-flipped negation are the
     * same sweep traversed in reverse. The batch enumerates only the half with
     * the first sign positive, so a column whose first phase is negative has no
     * row of its own and must be looked up under its negation. The lookup then
     * always resolves.</p>
     *
     * <p>What the caller must still do: the row's {@code peakCoeff} describes the
     * canonical direction, so it is displayed NEGATED for a folded column.
     * {@code gateRadius}, {@code openingPct} and {@code constraintAtom} are
     * properties of the frame reached, identical in either traversal direction,
     * and are NOT flipped.</p>
     */
    public static String foldedKey(NMACombination combination) {
        return buildKey(combination, isFolded(combination));
    }

    /**
     * True when this column's first phase is negative, i.e. it is the mirror
     * half of the fold and its {@code peakCoeff} must be shown negated.
     */
    public static boolean isFolded(NMACombination combination) {
        if (combination == null || combination.getPhases() == null
                || combination.getPhases().isEmpty()) {
            return false;
        }
        Float first = combination.getPhases().get(0);
        return first != null && !Float.isNaN(first) && first < 0f;
    }

    private static String buildKey(NMACombination combination, boolean flip) {
        if (combination == null || combination.getNmaSet() == null
                || combination.getPhases() == null) {
            return null;
        }
        java.util.Iterator<cz.caver.nma.model.NMA> modes = combination.getNmaSet().iterator();
        java.util.Iterator<Float> phases = combination.getPhases().iterator();
        int[] numbers = new int[combination.getPhases().size()];
        float[] signs = new float[numbers.length];
        int n = 0;
        while (modes.hasNext() && phases.hasNext() && n < numbers.length) {
            numbers[n] = modes.next().getNumber() + 1;
            Float phase = phases.next();
            boolean positive = phase == null || Float.isNaN(phase) || phase >= 0f;
            if (flip) {
                positive = !positive;
            }
            signs[n] = positive ? 1f : -1f;
            n++;
        }
        if (n == 0) {
            return null;
        }
        if (n < numbers.length) {
            numbers = java.util.Arrays.copyOf(numbers, n);
            signs = java.util.Arrays.copyOf(signs, n);
        }
        return canonicalKey(numbers, signs);
    }
}
