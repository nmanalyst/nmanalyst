package cz.caver.controller.algorithm.alignment;

import com.caversoft.console.Console;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import com.caversoft.structure.Structure;
import java.awt.EventQueue;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Sequence Alignment class; using dynamic programming; Needleman-Wunsch
 * algorithm for global alignment.
 * Inspired by {@link http://neobio.sourceforge.net/}.
 *
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class DynamicSequenceAlignment extends AlignmentBase {

    /**
     * Linear gap penalty.
     */
    private static final int GAP_PENALTY = -4;

    public DynamicSequenceAlignment(Structure s1, Structure s2) {
        super(s1, s2);
    }

    @Override
    public void load() {
        loadSequences(s1.getResidues(), s2.getResidues());
    }
    
    /**
     * Perform alignment.
     */
    @Override
    public void align() {
        alignment = align(sequence1, sequence2);
    }
    
    public static SequenceAlignment align(String sequence1, String sequence2) {
        if (sequence1 == null || sequence2 == null) {
            throw new IllegalArgumentException("sequence1 or sequence2 is null");
        }
        
        Blosum scoringMatrix = Blosum.BLOSUM62;
        int[][] alignmentMatrix = buildMatrix(sequence1, sequence2, scoringMatrix);
        
        return dynamicProgramming(sequence1, sequence2, alignmentMatrix, scoringMatrix);
    }

    /**
     * Prints alignment to console.
     */
    @Override
    public void printAlignment() {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Console c = new Console();
                WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
                ConsoleCallbackComponent tc = (ConsoleCallbackComponent) wm.findTopComponent("ConsoleTopComponent");
                c.setCallback(tc);
                c.println("Dynamic Programming Alignment: \n" + alignment.toString());
            }
        });
    }

    /**
     * Applies alignment to CAVER.GUI;
     */
    @Override
    public void applyAlignment() { 
        applyAligmentToStructure(alignment.getFirstAlignedSequence(), s1);        
        applyAligmentToStructure(alignment.getSecondAlignedSequence(), s2);        
    }   

    /**
     * Computes alignment from the matrix, starting at last position (left,
     * bottom); building backwards.
     *
     * @return aligned sequence
     */
    private static SequenceAlignment dynamicProgramming(String sequence1, String sequence2,
            int[][] alignmentMatrix, Blosum scoringMatrix) {
        StringBuilder aligned1 = new StringBuilder();
        StringBuilder aligned2 = new StringBuilder();

        int r, c; // row, column
        int score; // aligment score

        r = alignmentMatrix.length - 1;
        c = alignmentMatrix[r].length - 1;
        score = alignmentMatrix[r][c];

        while (r > 0 || c > 0) { // till we reach position 0,0 in matrix
            if (c > 0) { // not at end of column
                int si = GAP_PENALTY;
                if (alignmentMatrix[r][c] == alignmentMatrix[r][c - 1] + si) {
                    aligned1.insert(0, EMPTY_RESIDUE);
                    aligned2.insert(0, sequence2.charAt(c - 1));

                    c = c - 1;
                    continue; // move to next column
                }
            }

            if (r > 0 && c > 0) { // not at the end of matrix
                int ss = scoringMatrix.score(sequence1.charAt(r - 1), sequence2.charAt(c - 1));
                if (alignmentMatrix[r][c] == alignmentMatrix[r - 1][c - 1] + ss) {
                    aligned1.insert(0, sequence1.charAt(r - 1));
                    aligned2.insert(0, sequence2.charAt(c - 1));

                    r = r - 1;
                    c = c - 1;
                    continue; // move to next row and column
                }
            }

            // must move in a row
            aligned1.insert(0, sequence1.charAt(r - 1));
            aligned2.insert(0, EMPTY_RESIDUE);

            r = r - 1;
        }

        return new SequenceAlignment(sequence1, sequence2,
                aligned1.toString(), aligned2.toString(), score);
    }

    /**
     * Builds dynamic programming matrix of two sequences of size MxN, where M =
     * length of first sequence and N = length of second sequence
     *
     * @return alignment matrix
     */
    private static int[][] buildMatrix(String sequence1, String sequence2, Blosum scoringMatrix) {
        int r, c; // row, column

        r = sequence1.length() + 1;
        c = sequence2.length() + 1;

        int[][] matrix = new int[r][c];

        matrix[0][0] = 0;
        for (int i = 1; i < c; i++) { // first row
            matrix[0][i] = matrix[0][i - 1] + GAP_PENALTY;
        }

        for (int i = 1; i < r; i++) { // first column
            matrix[i][0] = matrix[i - 1][0] + GAP_PENALTY;
        }

        for (int i = 1; i < r; i++) { // fill rest of the matrix
            for (int j = 1; j < c; j++) {
                int ins = matrix[i][j - 1] + GAP_PENALTY;
                int del = matrix[i - 1][j] + GAP_PENALTY;
                int sub = matrix[i - 1][j - 1] + scoringMatrix.score(sequence1.charAt(i - 1), sequence2.charAt(j - 1));

                matrix[i][j] = Math.max(ins, Math.max(del, sub));
            }
        }

        return matrix;
    }
    
}
