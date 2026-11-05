package cz.caver.nma.statistics;

import com.caversoft.statistics.table.AbstractStatisticsTableModel;
import com.caversoft.statistics.table.StatisticsTableSorter;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.swing.RowSorter;
import javax.swing.table.TableModel;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

/**
 * The Statistics tables (Overview, Residues, Bottlenecks) sorted by each column, ascending then descending, as two
 * header clicks do. Each table is a stand-in with the real table's column types, rows with ties, empty cells and
 * negative values, and one hidden column, so a column whose model index is past the visible ones is sorted too.
 * Numbers sort as numbers, text and values that are not Comparable as text, an empty cell before any value when
 * ascending and after when descending, and tied rows keep their model order both ways. The expected orders are the
 * ones the sorter this class replaced gave on the same rows.
 *
 * @author Pierre Bedoucha
 */
public class StatisticsTableSortingTest {

    /** A statistics table model holding fixed rows; one column hidden as the column chooser hides it. */
    static final class Table extends AbstractStatisticsTableModel<Object> {
        private final Object[][] rows;

        Table(Object[][] rows, int hiddenColumn, String... names) {
            super(null, null, new ArrayList<Object>());
            this.rows = rows;
            constructColumnModel(Arrays.asList(names));
            if (hiddenColumn >= 0) {
                columnModel.removeColumn(columnModel.getColumn(hiddenColumn));
            }
        }

        @Override
        public int getRowCount() {
            return rows.length;
        }

        @Override
        public Object getValueAt(int row, int column) {
            return rows[row][column];
        }

        @Override
        public Object getEntry(int row) {
            return rows[row];
        }

        @Override
        public Set<Residue> getSelectedResidues(Set<Integer> rows, Set<Integer> columns) {
            return Collections.emptySet();
        }
    }

    /** A value that is not Comparable, as a bottleneck's snapshot cell: sorted by its text. */
    static final class Snapshot {
        private final int number;

        Snapshot(int number) {
            this.number = number;
        }

        @Override
        public String toString() {
            return "snap " + number;
        }
    }

    static Table overview() {
        return new Table(new Object[][]{
            {"Tunnel 1", 1, 40, 1.25f, 12.5f, 1.10f, 0.75f},
            {"Tunnel 10", 10, 40, -0.5f, null, 1.10f, 0.20f},
            {"Tunnel 2", 2, 12, 1.25f, 8.0f, null, -0.10f},
            {"tunnel 3", 3, 7, 0.0f, 8.0f, 1.32f, 0.75f},
            {"Tunnel 2b", 4, null, 2.5f, -3.0f, 1.05f, null},
            {"Tunnel 1", 5, 12, -0.5f, 30.25f, 1.10f, 0.33f},
            {"", 6, 40, 1.0f, 8.0f, 2.0f, 0.75f},
            {null, 7, 3, null, 12.5f, 1.32f, -0.10f}
        }, 5, "Tunnel", "No.", "Snapshots", "Avg BR", "Avg L", "Avg C", "Throughput");
    }

    static Table residues() {
        return new Table(new Object[][]{
            {"Tunnel 1", 'A', ' ', 'S', 'B'},
            {"Tunnel 2", ' ', ' ', 'A', 'B'},
            {"Tunnel 3", 'B', 'S', ' ', 'B'},
            {"Tunnel 4", 'A', null, 'S', ' '},
            {"Tunnel 5", 'S', 'A', 'A', 'B'},
            {"Tunnel 6", 'A', 'B', ' ', null}
        }, 2, "Cluster", "A12", "S45", "L77", "F103");
    }

    static Table bottlenecks() {
        return new Table(new Object[][]{
            {new Snapshot(12), "Tunnel 1", 1.2f, -10.5f, "A12, S45"},
            {new Snapshot(2), "Tunnel 2", 0.9f, 3.0f, "L77"},
            {new Snapshot(12), "Tunnel 1", 1.2f, null, ""},
            {new Snapshot(100), "Tunnel 10", -0.1f, 3.0f, "F103, A12"},
            {null, "Tunnel 3", null, -2.25f, null},
            {new Snapshot(7), "tunnel 2", 0.9f, 0.0f, "a12"}
        }, 3, "Snapshot", "Tunnel", "Radius", "X", "Residues");
    }

    /** The model rows in view order after the given number of header clicks on the column. */
    static int[] order(RowSorter<TableModel> sorter, int column, int clicks) {
        for (int i = 0; i < clicks; i++) {
            sorter.toggleSortOrder(column);
        }
        int[] rows = new int[sorter.getViewRowCount()];
        for (int v = 0; v < rows.length; v++) {
            rows[v] = sorter.convertRowIndexToModel(v);
        }
        return rows;
    }

    /** Table, column and direction, then the model rows in view order. */
    private static final Object[][] EXPECTED = {
        {"Bottlenecks|0|ASCENDING", new int[]{4, 3, 0, 2, 1, 5}},
        {"Bottlenecks|0|DESCENDING", new int[]{5, 1, 0, 2, 3, 4}},
        {"Bottlenecks|1|ASCENDING", new int[]{0, 2, 3, 5, 1, 4}},
        {"Bottlenecks|1|DESCENDING", new int[]{4, 1, 5, 3, 0, 2}},
        {"Bottlenecks|2|ASCENDING", new int[]{4, 3, 1, 5, 0, 2}},
        {"Bottlenecks|2|DESCENDING", new int[]{0, 2, 1, 5, 3, 4}},
        {"Bottlenecks|3|ASCENDING", new int[]{2, 0, 4, 5, 1, 3}},
        {"Bottlenecks|3|DESCENDING", new int[]{1, 3, 5, 4, 0, 2}},
        {"Bottlenecks|4|ASCENDING", new int[]{4, 2, 5, 0, 3, 1}},
        {"Bottlenecks|4|DESCENDING", new int[]{1, 3, 0, 5, 2, 4}},
        {"Overview|0|ASCENDING", new int[]{7, 6, 0, 5, 1, 2, 4, 3}},
        {"Overview|0|DESCENDING", new int[]{3, 4, 2, 1, 0, 5, 6, 7}},
        {"Overview|1|ASCENDING", new int[]{0, 2, 3, 4, 5, 6, 7, 1}},
        {"Overview|1|DESCENDING", new int[]{1, 7, 6, 5, 4, 3, 2, 0}},
        {"Overview|2|ASCENDING", new int[]{4, 7, 3, 2, 5, 0, 1, 6}},
        {"Overview|2|DESCENDING", new int[]{0, 1, 6, 2, 5, 3, 7, 4}},
        {"Overview|3|ASCENDING", new int[]{7, 1, 5, 3, 6, 0, 2, 4}},
        {"Overview|3|DESCENDING", new int[]{4, 0, 2, 6, 3, 1, 5, 7}},
        {"Overview|4|ASCENDING", new int[]{1, 4, 2, 3, 6, 0, 7, 5}},
        {"Overview|4|DESCENDING", new int[]{5, 0, 7, 2, 3, 6, 4, 1}},
        {"Overview|5|ASCENDING", new int[]{2, 4, 0, 1, 5, 3, 7, 6}},
        {"Overview|5|DESCENDING", new int[]{6, 3, 7, 0, 1, 5, 4, 2}},
        {"Overview|6|ASCENDING", new int[]{4, 2, 7, 1, 5, 0, 3, 6}},
        {"Overview|6|DESCENDING", new int[]{0, 3, 6, 5, 1, 2, 7, 4}},
        {"Residues|0|ASCENDING", new int[]{0, 1, 2, 3, 4, 5}},
        {"Residues|0|DESCENDING", new int[]{5, 4, 3, 2, 1, 0}},
        {"Residues|1|ASCENDING", new int[]{1, 0, 3, 5, 2, 4}},
        {"Residues|1|DESCENDING", new int[]{4, 2, 0, 3, 5, 1}},
        {"Residues|2|ASCENDING", new int[]{3, 0, 1, 4, 5, 2}},
        {"Residues|2|DESCENDING", new int[]{2, 5, 4, 0, 1, 3}},
        {"Residues|3|ASCENDING", new int[]{2, 5, 1, 4, 0, 3}},
        {"Residues|3|DESCENDING", new int[]{0, 3, 1, 4, 2, 5}},
        {"Residues|4|ASCENDING", new int[]{5, 3, 0, 1, 2, 4}},
        {"Residues|4|DESCENDING", new int[]{0, 1, 2, 4, 3, 5}}
    };

    @Test
    public void everyColumnSortsBothWaysAsBefore() {
        Map<String, int[]> expected = new HashMap<>();
        for (Object[] entry : EXPECTED) {
            expected.put((String) entry[0], (int[]) entry[1]);
        }
        StringBuilder differences = new StringBuilder();
        int checked = 0;
        Object[][] tables = {{"Overview", overview()}, {"Residues", residues()}, {"Bottlenecks", bottlenecks()}};
        for (Object[] named : tables) {
            Table table = (Table) named[1];
            int columns = table.getColumnModel().getColumnCount() + 1;
            for (int column = 0; column < columns; column++) {
                for (int clicks = 1; clicks <= 2; clicks++) {
                    int[] now = order(new StatisticsTableSorter(table), column, clicks);
                    String key = named[0] + "|" + column + "|" + (clicks == 1 ? "ASCENDING" : "DESCENDING");
                    checked++;
                    if (!Arrays.equals(expected.get(key), now)) {
                        differences.append(key).append(": expected ").append(Arrays.toString(expected.get(key)))
                            .append(", got ").append(Arrays.toString(now)).append('\n');
                    }
                }
            }
        }
        assertEquals("", differences.toString());
        assertEquals("every expected order checked", EXPECTED.length, checked);
    }
}
