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
import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

public class CorrelationsExport {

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
                    writer.write(String.format("%.5f", value) + " ");
                }
                writer.newLine();
            }
        }
    }
}

