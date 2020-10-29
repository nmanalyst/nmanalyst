package cz.caver.controller.algorithm.alignment;

import com.caversoft.console.Console;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import com.caversoft.structure.Structure;
import com.caversoft.structure.comparators.SequenceResidueComparator;
import com.caversoft.structure.primary.Residue;
import java.awt.EventQueue;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Implementation of global sequence alignment algorithm (Needleman-Wunsch).
 * This implementation supports affine gap scoring function. It is memory
 * efficient in terms of not using traceback matrix.
 * 
 * <p>
 * See {@link http://pages.cs.wisc.edu/~bsettles/ibs08/lectures/02-alignment.pdf}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class AffineGlobalSequenceAlignment extends AlignmentBase {
    
    private static final int DEFAULT_GOP = 10;
    private static final int DEFAULT_GEP = 1;
    
    private static final int MIN_INFINITY = Integer.MIN_VALUE;
    
    private static final int M = 0;
    private static final int R = 1;
    private static final int C = 2;
    
    private final int gop;
    private final int gep;
    
    private final Blosum substitution;
    
    private final SortedMap<Residue, Residue> anchors;
    
    public AffineGlobalSequenceAlignment(Structure s1, Structure s2) {
        this(s1, s2, DEFAULT_GOP, DEFAULT_GEP);
    }
    
    /**
     * Performs sequence alignment between structures {@code s1} and {@code s2}.
     * 
     * @param s1
     * @param s2
     * @param gop gap open penalty; positive value
     * @param gep gap extension penalty; positive value
     */
    public AffineGlobalSequenceAlignment(Structure s1, Structure s2, int gop, int gep) {
        this(s1, s2, gop, gep, Blosum.BLOSUM62, Collections.emptyMap());
    }
    
    /**
     * Performs sequence alignment between structures {@code s1} and {@code s2}.
     * 
     * @param s1
     * @param s2
     * @param gop gap open penalty; positive value
     * @param gep gap extension penalty; positive value
     * @param substitution substitution score matrix
     * @param anchors user defined anchors, i.e., already aligned residues
     */
    public AffineGlobalSequenceAlignment(Structure s1, Structure s2, int gop, int gep, Blosum substitution, Map<Residue, Residue> anchors) {
        super(s1, s2);
        this.gop = gop;
        this.gep = gep;
        this.substitution = substitution;
        this.anchors = sort(anchors);
    }

    private static SortedMap<Residue, Residue> sort(Map<Residue, Residue> anchors) {
        if (anchors.isEmpty()) {
            return Collections.emptySortedMap();
        }
        
        Structure s = anchors.keySet().stream().findAny().get().getStructure();
        
        SortedMap<Residue, Residue> sorted = new TreeMap<>(new SequenceResidueComparator(s.getChains()));
        sorted.putAll(anchors);
        
        return sorted;
    }
    
    @Override
    public void load() {
        loadSequences(s1.getResidues(), s2.getResidues());
    }
    
    /**
     * Performs alignment.
     */
    @Override
    public void align() {
        if (anchors.isEmpty()) {
            alignment = align(sequence1, sequence2, substitution, gop, gep);
        } else {
            // consider anchors
            StringBuilder aligned1 = new StringBuilder();
            StringBuilder aligned2 = new StringBuilder();
            int score = 0;
            
            // compute interval alignments
            int begin1 = 0;
            int begin2 = 0;
            for (Map.Entry<Residue, Residue> a : anchors.entrySet()) {
                String seq1 = getSequence(s1, begin1, a.getKey());
                String seq2 = getSequence(s2, begin2, a.getValue());
                
                SequenceAlignment sa = align(seq1, seq2, substitution, gop, gep);
                
                char ch1 = a.getKey().getType().getShortcut().charAt(0);
                char ch2 = a.getValue().getType().getShortcut().charAt(0);
                
                aligned1.append(sa.getFirstAlignedSequence())
                        .append(ch1);
                aligned2.append(sa.getSecondAlignedSequence())
                        .append(ch2);
                score += sa.getScore();
                score += substitution.score(ch1, ch2);
                
                begin1 += seq1.length() + 1;
                begin2 += seq2.length() + 1;
            }
            
            // align trailing parts of sequences if present
            String trail1 = StringUtils.substring(sequence1, begin1);
            String trail2 = StringUtils.substring(sequence2, begin2);
            if (!trail1.isEmpty() || !trail2.isEmpty()) {
                SequenceAlignment sa = align(trail1, trail2, substitution, gop, gep);
                
                aligned1.append(sa.getFirstAlignedSequence());
                aligned2.append(sa.getSecondAlignedSequence());
                score += sa.getScore();
            }
            
            alignment = new SequenceAlignment(sequence1, sequence2,
                    aligned1.toString(), aligned2.toString(), score);
        }
    }
    
    private static String getSequence(Structure s, int begin, Residue end) {
        StringBuilder sb = new StringBuilder();
        
        int cur = begin;
        Residue residue = s.getResidues().get(cur);
        while (residue.getSequenceNumber() < end.getSequenceNumber()) {
            if (residue.isAminoAcid()) {
                sb.append(residue.getType().getShortcut());
            }
            cur++;
            residue = s.getResidues().get(cur);
        }
        
        return sb.toString();
    }
    
    public static SequenceAlignment align(String sequence1, String sequence2, Blosum substitution, int gop, int gep) {
        if (sequence1 == null || sequence2 == null) {
            throw new IllegalArgumentException("sequence1 or sequence2 is null");
        }
        
        Matrices matrices = buildMatrix(sequence1, sequence2, substitution, gop, gep);
        
        return dynamicProgramming(sequence1, sequence2, matrices, substitution, gop, gep);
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
     * Applies alignment to CAVER.GUI.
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
            Matrices matrices, Blosum substitution, int gop, int gep) {
        int[][][] matrix = matrices.matrix;
//        int[][][] traceback = matrices.traceback;

        int r = matrix.length - 1;
        int c = matrix[0].length - 1;
        
        // negate penalties
        gop = -gop;
        gep = -gep;
        
        int current;
        int alignedScore;
        if (matrix[r][c][M] >= matrix[r][c][R] && matrix[r][c][M] >= matrix[r][c][C]) { // max is in M
            current = M;
            alignedScore = matrix[r][c][M];
        } else if (matrix[r][c][R] >= matrix[r][c][C]) { // max is in R
            current = R;
            alignedScore = matrix[r][c][R];
        } else { // max is in C
            current = C;
            alignedScore = matrix[r][c][C];
        }
        
        int score = alignedScore;
        StringBuilder aligned1 = new StringBuilder();
        StringBuilder aligned2 = new StringBuilder();
        while (r > 0 || c > 0) { // till we reach position 0, 0 in matrix
            // xjurc: recomputing instead of using traceback matrix, saving memory
//            int prev = traceback[r][c][current];
//            if (current == M) {
//                // move to next row and column
//                aligned1.insert(0, sequence1.charAt(r - 1));
//                aligned2.insert(0, sequence2.charAt(c - 1));
//                r = r - 1;
//                c = c - 1;
//            } else if (current == R) {
//                // move to next row
//                aligned1.insert(0, sequence1.charAt(r - 1));
//                aligned2.insert(0, EMPTY_RESIDUE);
//                r = r - 1;
//            } else { // current == C
//                // must move to next column
//                aligned1.insert(0, EMPTY_RESIDUE);
//                aligned2.insert(0, sequence2.charAt(c - 1));
//                c = c - 1;
//            }
//            current = prev;

            // not at the begining of matrix
            if (current == M) {
                int s = substitution.score(sequence1.charAt(r - 1), sequence2.charAt(c - 1));
                if (score - s == matrix[r - 1][c - 1][M]) {
                    score = matrix[r - 1][c - 1][M];
                    current = M;
                } else if (score - s == matrix[r - 1][c - 1][R]) {
                    score = matrix[r - 1][c - 1][R];
                    current = R;
                } else if (score - s == matrix[r - 1][c - 1][C]) {
                    score = matrix[r - 1][c - 1][C];
                    current = C;
                }
                // move to next row and column
                aligned1.insert(0, sequence1.charAt(r - 1));
                aligned2.insert(0, sequence2.charAt(c - 1));
                r = r - 1;
                c = c - 1;
            } else if (current == C) {
                if (score - gop - gep == matrix[r][c - 1][M]) {
                    score = matrix[r][c - 1][M];
                    current = M;
                } else if (score - gop - gep == matrix[r][c - 1][R]) { // rare, but can happen
                    score = matrix[r][c - 1][R];
                    current = R;
                } else { // score - gapPenalty == matrix[r][c - 1][C]
                    score = matrix[r][c - 1][C];
                    current = C;
                }
                // move to next column
                aligned1.insert(0, EMPTY_RESIDUE);
                aligned2.insert(0, sequence2.charAt(c - 1));
                c = c - 1;
            } else { // current == R
                if (score - gop - gep == matrix[r - 1][c][M]) {
                    score = matrix[r - 1][c][M];
                    current = M;
                } else if (score - gep == matrix[r - 1][c][R]) {
                    score = matrix[r - 1][c][R];
                    current = R;
                } else { // rare, but can happen
                    score = matrix[r - 1][c][C];
                    current = C;
                }
                // must move in a row
                aligned1.insert(0, sequence1.charAt(r - 1));
                aligned2.insert(0, EMPTY_RESIDUE);
                r = r - 1;
            }
        }
        
        return new SequenceAlignment(sequence1, sequence2,
                aligned1.toString(), aligned2.toString(), alignedScore);
    }

    /**
     * Builds dynamic programming matrix of two sequences of size MxN, where M =
     * length of first sequence and N = length of second sequence
     *
     * @return alignment matrix
     */
    private static Matrices buildMatrix(String sequence1, String sequence2, Blosum substitution, int gop, int gep) {
        int r, c; //row, column
        
        r = sequence1.length() + 1;
        c = sequence2.length() + 1;
        
        int[][][] matrix = new int[r][c][3];
//        int[][][] traceback = new int[r][c][3];

        // negate penalties
        gop = -gop;
        gep = -gep;

        // initialize matrices
        matrix[0][0][M] = 0;
        matrix[0][0][R] = gop;
        matrix[0][0][C] = gop;
        
        for (int i = 1; i < c; i++) { // first row
            matrix[0][i][M] = MIN_INFINITY;
            matrix[0][i][R] = MIN_INFINITY;
            matrix[0][i][C] = gop + i * gep;
//            traceback[0][i][C] = C;
        }

        for (int i = 1; i < r; i++) { // first column
            matrix[i][0][M] = MIN_INFINITY;
            matrix[i][0][R] = gop + i * gep;
            matrix[i][0][C] = MIN_INFINITY;
//            traceback[i][0][R] = R;
        }

        for (int i = 1; i < r; i++) { // fill rest of the matrices
            for (int j = 1; j < c; j++) {
                int s = substitution.score(sequence1.charAt(i - 1), sequence2.charAt(j - 1));
                int sub = minInfinityAdd(matrix[i - 1][j - 1][M], s);
                int ins = minInfinityAdd(matrix[i - 1][j - 1][R], s);
                int del = minInfinityAdd(matrix[i - 1][j - 1][C], s);

                if (sub >= ins && sub >= del) { // sub is max
                    matrix[i][j][M] = sub;
//                    traceback[i][j][M] = M;
                } else if (ins >= del) { // ins is max
                    matrix[i][j][M] = ins;
//                    traceback[i][j][M] = R;
                } else { // del is max
                    matrix[i][j][M] = del;
//                    traceback[i][j][M] = C;
                }
                
                int ext = minInfinityAdd(matrix[i - 1][j][R], gep);
                int openR = minInfinityAdd(matrix[i - 1][j][M], gop + gep);
                int openC = minInfinityAdd(matrix[i - 1][j][C], gop + gep);
                
                if (ext >= openR && ext >= openC) { // ext is max
                    matrix[i][j][R] = ext;
//                    traceback[i][j][R] = R;
                } else if (openR >= openC) { // openR is max
                    matrix[i][j][R] = openR;
//                    traceback[i][j][R] = M;
                } else { // openC is max
                    matrix[i][j][R] = openC;
//                    traceback[i][j][R] = C;
                }
                
                ext = minInfinityAdd(matrix[i][j - 1][C], gep);
                openR = minInfinityAdd(matrix[i][j - 1][R], gop + gep);
                openC = minInfinityAdd(matrix[i][j - 1][M], gop + gep);
                
                if (ext >= openR && ext >= openC) { // ext is max
                    matrix[i][j][C] = ext;
//                    traceback[i][j][C] = C;
                } else if (openR >= openC) { // openR is max
                    matrix[i][j][C] = openR;
//                    traceback[i][j][C] = R;
                } else { // openC is max
                    matrix[i][j][C] = openC;
//                    traceback[i][j][C] = M;
                }
            }
        }

        // DEBUG write as one matrix to CSV
//        debugWriteCSV(matrix, traceback);
        
        return new Matrices(matrix, null /*, traceback*/);
    }
    
    private static int minInfinityAdd(int a, int b) {
        if (a == MIN_INFINITY || b == MIN_INFINITY) {
            return MIN_INFINITY;
        }
        return a + b;
    }
    
    private static class Matrices {
        
        int[][][] matrix;
        int[][][] traceback;

        public Matrices(int[][][] matrix, int[][][] traceback) {
            this.matrix = matrix;
            this.traceback = traceback;
        }
        
    }
    
    private static void debugWriteCSV(int[][][] matrix, int[][][] traceback) {
        String[] T = { "M", "R", "C" };
        
        StringBuilder sb = new StringBuilder();
        List<String> lines = new ArrayList<>();
        for (int r = 0; r < matrix.length; r++) {
            for (int i = M; i <= C; i++) {
                sb.setLength(0);
                for (int c = 0; c < matrix[0].length; c++) {
                    sb.append(matrix[r][c][i]);
                    sb.append(";");
//                    sb.append(T[traceback[r][c][i]]);
//                    sb.append(";");
                }
                lines.add(sb.toString());
            }
            lines.add("");
        }
        
        try {
            Files.write(Paths.get("score.csv"), lines);
        } catch (IOException ex) {
            Logger.getLogger(AffineGlobalSequenceAlignment.class.getName()).log(Level.SEVERE, null, ex);
        }
    }
    
}
