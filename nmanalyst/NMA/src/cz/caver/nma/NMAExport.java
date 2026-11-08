package cz.caver.nma;

import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMA;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;
import com.caversoft.log.Log;

public class NMAExport {
    
    private static final Log log = new Log(NMAExport.class);

    public static void exportNMAResult(NMAResult nmaResult, File file) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Write header and structure information
            writer.write("Normal modes text file from NMAnalyst\n");
            writer.write("Row 5: Eigenvalues (including first 6 trivial modes)\n");
            writer.write("Row 6: Sequence according to input PDB file (e.g., A.Gly123)\n");
            writer.write("Row 7 to last row: Normal modes vectors (columns: modes index, rows: vectors X1,Y1,Z1, ..., Xn,Yn,Zn where n is the number of atoms)\n");

            // Write trivial and actual eigenvalues, each as text that reads back to the same double (T33)
            List<Double> eigenvalues = nmaResult.getNMAs().getEigenvalues();
            for (Double val : eigenvalues) {
                writer.write(Double.toString(val) + " ");
            }
            writer.newLine();

            // Write amino acid sequence (only those included in the NMA calculation)
            List<String> aaSequence = nmaResult.getNMAs().getAaLetters();
            for (String aa : aaSequence) {
                writer.write(aa.trim() + " ");
            }
            writer.newLine();

            // FIX: Use the actual number of residues in the NMA calculation
            // This should match the aaSequence size and the mode array sizes
            int numberOfModes = eigenvalues.size();
            List<NMA> nmaList = nmaResult.getNMAs().getNMAList();
            
            // The correct number of atoms should be the size of the AA sequence
            // which represents the residues actually included in NMA calculation
            int numberOfAtomsInNMA = aaSequence.size();
            
            // Validate against the actual mode array size
            if (!nmaList.isEmpty() && nmaList.get(0) != null) {
                int actualModeArraySize = nmaList.get(0).getModeArraySize();
                
                if (numberOfAtomsInNMA != actualModeArraySize) {
                    log.warn("AA sequence size (" + numberOfAtomsInNMA 
                        + ") differs from mode array size (" + actualModeArraySize + ")");
                    // Use the smaller value to be safe
                    numberOfAtomsInNMA = Math.min(numberOfAtomsInNMA, actualModeArraySize);
                }
            }
            
            log.info("Exporting NMA data for " + numberOfAtomsInNMA + " residues (chain-specific)");

            // Write normal modes vectors - only for residues in the NMA calculation
            for (int atom = 0; atom < numberOfAtomsInNMA; atom++) {
                for (int coord = 0; coord < 3; coord++) {  // X, Y, Z coordinates
                    for (int mode = 0; mode < numberOfModes; mode++) {
                        NMA currentMode = nmaList.get(mode);
                        
                        float value;
                        switch (coord) {
                            case 0:
                                value = currentMode.getX(atom);
                                break;
                            case 1:
                                value = currentMode.getY(atom);
                                break;
                            case 2:
                                value = currentMode.getZ(atom);
                                break;
                            default:
                                throw new IllegalStateException("Unexpected coordinate index: " + coord);
                        }
                        // text that reads back to the same float (T33); was six decimals
                        writer.write(Float.toString(value) + " ");
                    }
                    writer.newLine();
                }
            }
        }
    }
}