/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

/**
 *
 * @author Guest
 */
public class Modefiles {

    private static String HEADER = "Normal mode text file from CAVER Anlyst NMA\n"
            + "Row 5: eigenvalues (including first 6 trivial modes)\n"
            + "Row 6: Sequence according to input PDB file (e.g. A.Gly123, where A is chain, Gly is Glycine, and 123 is position in sequence)\n"
            + "Row 7 to last row: Normal mode vectors (columns: mode index, rows: vectors X1, Y1, Z1, ..., Xn, Yn, Zn where n is the number of atoms)";

    private static float UNITS_KB = (float) (Math.pow(1.3806513f, -23) * Math.pow(6.0221367f, 23) / 1000.0f);

    public File filename;

    public Modefiles(String myName) throws IOException {
        this.filename = new File(myName);
    }

    public float omegaSquaredToLambda(float w) {
        float lambda = (float) (Math.pow(Math.abs(w), 0.5f) / (2.0f * Math.PI));
        return lambda;
    }

    public void writeModeFile(double[] eigenvalues, double[][] eigenvectors, List<Residue> residues) {
        try (
                PrintStream output = new PrintStream(this.filename);) {
            output.println(HEADER);
            // printing eigenvalues
            String e = "";
            for (int h = 0; h < eigenvalues.length; h++) {
                e += String.format("%.9f", eigenvalues[h]) + " ";
            }
            output.println(e);
            // printing reisude sequence
            String r = "";
            for (int g = 0; g < residues.size(); g++) {
                if (residues.get(g).isAminoAcid() && !residues.get(g).isSolvent()) {
                    r += String.format("%s.%s%d", residues.get(g).getChain().getIdentifier(), StringUtils.capitalize(residues.get(g).getIdentifier().toLowerCase()), residues.get(g).getSequenceNumber()) + " ";
                }
            }
            output.println(r);
            // printing eigenvectores
            for (int i = 0; i < eigenvectors.length; i++) {
                String s = "";
                for (int j = 0; j < eigenvectors[i].length; j++) {
                    s += String.format("%.9f", eigenvectors[i][j]) + " ";
                }
                output.println(s);
            }
            output.close();
        } catch (FileNotFoundException e) {
        }
    }

}
