package cz.caver.controller.algorithm.alignment;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;

/**
 * Sequence Alignment class; using dynamic programming; Needleman-Wunsch
 * algorithm for global alignment. Inspired by http://neobio.sourceforge.net/ .
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 */
public class DynamicIntervalSequenceAlignment extends IntervalAlignmentBase {

    /**
     * Linear gap penalty.
     */
    private static final int GAP_PENALTY = -4;
    
    // class specific atributes
    private List<int[][]> alignmentMatrices = new ArrayList<>(); // dynamic programming matrix

    public DynamicIntervalSequenceAlignment(Structure s1, Structure s2, List<AlignmentInterval> s1Int, List<AlignmentInterval> s2Int) {
        super(s1, s2, s1Int, s2Int);
    }

    @Override
    public void load() {
        for (int in = 0; in < s1Intervals.size(); in++) {
            AlignmentInterval s1In = s1Intervals.get(in);
            AlignmentInterval s2In = s2Intervals.get(in);

            this.loadSequences(AlignmentHelper.getResidues(s1, s1In), AlignmentHelper.getResidues(s2, s2In));
        }
    }

    /**
     * Perform alignment.
     */
    @Override
    public void align() throws NullPointerException {
        if (sequences1.isEmpty() || sequences2.isEmpty()) {
            throw new NullPointerException("Load sequences!");
        }
        alignmentMatrices.addAll(this.buildMatrices());
        alignments.addAll(this.dynamicProgramming());
    }

    /**
     * Prints alignment to console.
     */
    @Override
    public void printAlignment() {
        printToConsole("Dynamic Programming Interval Alignment: \n");

        for (IntervalSequenceAlignment isq : alignments) {
            printToConsole(isq.toString());
        }
    }

    /**
     * Computes alignment from the matrix, starting at last position (left,
     * bottom); building backwards.
     *
     * @return aligned sequence
     */
    public List<IntervalSequenceAlignment> dynamicProgramming() {
        List<IntervalSequenceAlignment> aligns = new ArrayList<>();
        for (int a = 0; a < alignmentMatrices.size(); a++) {
            sequence1 = sequences1.get(a);
            sequence2 = sequences2.get(a);
            
            StringBuilder aligned1 = new StringBuilder();
            StringBuilder aligned2 = new StringBuilder();

            int r, c; // row, column
            int score; // aligment score

            int[][] alignmentMatrix = alignmentMatrices.get(a);

            r = alignmentMatrix.length - 1;
            c = alignmentMatrix[r].length - 1;
            score = alignmentMatrix[r][c];

            while (r > 0 || c > 0) // till we reach position 0,0 in matrix
            {
                if (c > 0) // not at end of column
                {
                    if (alignmentMatrix[r][c] == alignmentMatrix[r][c - 1] + GAP_PENALTY) {
                        aligned1.insert(0, EMPTY_RESIDUE);
                        aligned2.insert(0, sequence2.charAt(c - 1));

                        c = c - 1;
                        continue; // move to next column
                    }
                }

                if (r > 0 && c > 0) // not at the end of matrix
                {
                    if (alignmentMatrix[r][c] == alignmentMatrix[r - 1][c - 1] + scoringMatrix.score(sequence1.charAt(r - 1), sequence2.charAt(c - 1))) {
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

            aligns.add(new IntervalSequenceAlignment(sequence1, sequence2,
                    aligned1.toString(), aligned2.toString(), score,
                    s1Intervals.get(a), s2Intervals.get(a)));
        }

        return aligns;
    }

    /**
     * Applies alignment to CAVER.GUI;
     */
    @Override
    public void applyAlignment() {
        StringBuilder s1FinalSequence = new StringBuilder();
        StringBuilder s2FinalSequence = new StringBuilder();

        List<Residue> s1Residues = s1.getResidues();
        List<Residue> s2Residues = s2.getResidues();

        int s1LastSequenceNumber = 0;
        int s2LastSequenceNumber = 0;
        for (int a = 0; a < alignments.size(); a++) {
            IntervalSequenceAlignment ia = alignments.get(a);

            // insert all residues from sequences beginnings
            int s1Pointer;
            for (s1Pointer = 0; s1Pointer < s1Residues.size(); s1Pointer++) {
                Residue r = s1Residues.get(s1Pointer);
                if (r.getSequenceNumber() <= s1LastSequenceNumber) {
                    continue;
                }
                if (r.getSequenceNumber() < ia.getS1Align().getStartSequenceNumber()) {
                    if (r.isAminoAcid()) {
                        s1FinalSequence.append(r.getType().getShortcut());
                        s1LastSequenceNumber = r.getSequenceNumber();
                    }
                } else {
                    break;
                }
            }

            int s2Pointer;
            for (s2Pointer = 0; s2Pointer < s2Residues.size(); s2Pointer++) {
                Residue r = s2Residues.get(s2Pointer);
                if (r.getSequenceNumber() <= s2LastSequenceNumber) {
                    continue;
                }
                if (r.getSequenceNumber() < ia.getS2Align().getStartSequenceNumber()) {
                    if (r.isAminoAcid()) {
                        s2FinalSequence.append(r.getType().getShortcut());
                        s2LastSequenceNumber = r.getSequenceNumber();
                    }
                } else {
                    break;
                }
            }

            // add empty spaces if necessary
            balanceSequences(s1FinalSequence, s2FinalSequence);

            // add aligned sequences
            s1FinalSequence.append(ia.getFirstAlignedSequence());
            s1LastSequenceNumber = ia.getS1Align().getEndSequenceNumber();
            
            s2FinalSequence.append(ia.getSecondAlignedSequence());
            s2LastSequenceNumber = ia.getS2Align().getEndSequenceNumber();
            
            // add empty spaces if necessary
            balanceSequences(s1FinalSequence, s2FinalSequence);
        }

        // insert all residues that remain - first structure
        for (int i = 0; i < s1Residues.size(); i++) {
            Residue r = s1Residues.get(i);
            if (r.getSequenceNumber() <= s1LastSequenceNumber) {
                continue;
            }
            if (r.isAminoAcid()) {
                s1FinalSequence.append(r.getType().getShortcut());
            }
        }

        // and the second structure
        for (int i = 0; i < s2Residues.size(); i++) {
            Residue r = s2Residues.get(i);
            if (r.getSequenceNumber() <= s2LastSequenceNumber) {
                continue;
            }
            if (r.isAminoAcid()) {
                s2FinalSequence.append(r.getType().getShortcut());
            }
        }

        // test print to the console - WILL BE REMOVED
        printToConsole(s1FinalSequence.toString());
        printToConsole(s2FinalSequence.toString());

        // apply alignment to the structure
        applyAligmentToStructure(s1FinalSequence.toString(), s1);
        applyAligmentToStructure(s2FinalSequence.toString(), s2);
    }
    
    /**
     * Builds dynamic programming matrix of two sequences of size MxN, where M =
     * length of first sequence and N = length of second sequence
     *
     * @return alignment matrix
     */
    public List<int[][]> buildMatrices() {
        List<int[][]> matrices = new ArrayList<>();

        for (int s = 0; s < sequences1.size(); s++) {
            sequence1 = sequences1.get(s);
            sequence2 = sequences2.get(s);

            int r, c; //row, column

            r = sequence1.length() + 1;
            c = sequence2.length() + 1;

            int[][] matrix = new int[r][c];

            matrix[0][0] = 0;
            for (int i = 1; i < c; i++) // first row
            {
                matrix[0][i] = matrix[0][i - 1] + GAP_PENALTY;
            }

            for (int i = 1; i < r; i++) // first column
            {
                matrix[i][0] = matrix[i - 1][0] + GAP_PENALTY;
            }

            for (int i = 1; i < r; i++) // fill rest of the matrix
            {
                for (int j = 1; j < c; j++) {
                    int ins = matrix[i][j - 1] + GAP_PENALTY;
                    int del = matrix[i - 1][j] + GAP_PENALTY;
                    int sub = matrix[i - 1][j - 1] + scoringMatrix.score(sequence1.charAt(i - 1), sequence2.charAt(j - 1));

                    matrix[i][j] = Math.max(ins, Math.max(del, sub));
                }
            }

            matrices.add(matrix);
        }
        return matrices;
    }
    
}
