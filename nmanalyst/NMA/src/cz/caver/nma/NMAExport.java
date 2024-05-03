/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import cz.caver.nma.model.NMAResult;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;

public class NMAExport {

    public static void exportNMAResult(NMAResult nmaResult, File file) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Write header and structure information
            writer.write("Normal modes text file from NMAnalyst\n");
            writer.write("Row 5: Eigenvalues (including first 6 trivial modes)\n");
            writer.write("Row 6: Sequence according to input PDB file (e.g., A.Gly123)\n");
            writer.write("Row 7 to last row: Normal modes vectors (columns: modes index, rows: vectors X1,Y1,Z1, ..., Xn,Yn,Zn where n is the number of atoms)\n");

            // Write trivial and actual eigenvalues
            writer.write("0.0 0.0 0.0 0.0 0.0 0.0 ");  // trivial modes
            List<Double> eigenvalues = nmaResult.getNMAs().getEigenvalues();
            for (Double val : eigenvalues) {
                writer.write(String.format("%.6f ", val));
            }
            writer.newLine();

            // Write amino acid sequence
            List<String> aaSequence = nmaResult.getNMAs().getAaLetters();
            for (String aa : aaSequence) {
                writer.write(aa + " ");
            }
            writer.newLine();

            // Write normal modes vectors
            int numberOfModes = eigenvalues.size();
            int numberOfAtoms = nmaResult.getNMAs().getAminoAcidsLen();
            for (int atom = 0; atom < numberOfAtoms; atom++) {
                for (int coord = 0; coord < 3; coord++) {  // X, Y, Z coordinates
                    for (int mode = 0; mode < numberOfModes; mode++) {
                        float value;
                        switch (coord) {
                            case 0:
                                value = nmaResult.getNMAs().getNMAList().get(mode).getX(atom);
                                break;
                            case 1:
                                value = nmaResult.getNMAs().getNMAList().get(mode).getY(atom);
                                break;
                            case 2:
                                value = nmaResult.getNMAs().getNMAList().get(mode).getZ(atom);
                                break;
                            default:
                                throw new IllegalStateException("Unexpected coordinate index: " + coord);
                        }
                        writer.write(String.format("%.6f ", value));
                    }
                    writer.newLine();
                }
            }
        }
    }
}
