package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.openide.util.Lookup;

public class CorrelationsExport {

    private final NMAController nmaController = Lookup.getDefault().lookup(NMAController.class);
    
    /**
     * Exports the cross-correlation matrix to a .dat file.
     *
     * @param matrix The cross-correlation matrix.
     * @param fileName The name of the output file.
     * @param description Description of the file format.
     * @throws IOException If an I/O error occurs.
     */
    public static void exportCrossCorrelationMatrix(double[][] matrix, String fileName, String description) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            // Write the description header
            writer.write("# Cross-correlation matrix of normal modes from NMAnalyst");
            writer.newLine();
            writer.write("# Description: " + description);
            writer.newLine();
            writer.write("# Format: Row-first. Each entry corresponds to the correlation value between residues");
            writer.newLine();
            writer.write("# Matrix size: " + matrix.length + " x " + matrix.length);
            writer.newLine();
            writer.write("# Rows and columns correspond to residue indices starting from 0");
            writer.newLine();

            // Write the matrix
            for (double[] row : matrix) {
                for (double value : row) {
                    writer.write(String.format("%.8f", value) + " ");
                }
                writer.newLine();
            }
        }
    }

    /**
     * Saves the correlation data to a .dat file.
     *
     * @param structure The protein structure.
     * @param file The output file.
     * @param dataset The correlation dataset.
     * @param nmaController The NMAController instance.
     * @throws IOException If an I/O error occurs.
     */
    public static void saveCorrelationData(Structure structure, String fileName, CorrelationDataset dataset, NMAController nmaController) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            List<Residue> residues = structure.getResidues();
            int size = residues.size();
            writer.write("# Cross-correlation matrix of normal modes from NMAnalyst");
            writer.newLine();
            writer.write("# Matrix size: " + size);
            writer.newLine();
            writer.write("# Format: Residue1 Residue2 CorrelationValue within8Angstroms");
            writer.newLine();

            // Getting the corrMapByStruct for the within distance check
            Map<Residue, Map<Residue, Double>> corrMap = nmaController.getCorrMapByStruct(structure);

            // The lines in one order whatever the dataset's: by row residue id, then column residue id
            List<CorrelationDataItem> items = new ArrayList<>(dataset.getDataItems());
            items.sort(Comparator.comparingInt((CorrelationDataItem i) -> i.getRowResidue().getResidue().getId())
                    .thenComparingInt(i -> i.getColumnResidue().getResidue().getId()));
            for (CorrelationDataItem item : items) {
                Residue res1 = item.getRowResidue().getResidue();
                Residue res2 = item.getColumnResidue().getResidue();
                double correlationValue = item.getCorrelation();
                boolean within8Angstroms = corrMap.containsKey(res1) && corrMap.get(res1).containsKey(res2);

                writer.write(res1.getId() + " " + res2.getId() + " " + correlationValue + " " + within8Angstroms);
                writer.newLine();
            }
        }
    }
}
