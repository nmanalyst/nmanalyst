package cz.caver.nma;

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
}
