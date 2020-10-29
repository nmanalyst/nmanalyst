package cz.caver.controller.algorithm.alignment;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public abstract class IntervalAlignmentBase extends AlignmentBase {

    protected List<AlignmentInterval> s1Intervals = new ArrayList<>();
    protected List<AlignmentInterval> s2Intervals = new ArrayList<>();
    protected List<String> sequences1 = new ArrayList<>();
    protected List<String> sequences2 = new ArrayList<>();
    protected List<IntervalSequenceAlignment> alignments = new ArrayList<>();

    public IntervalAlignmentBase(Structure s1, Structure s2, List<AlignmentInterval> s1Intervals, List<AlignmentInterval> s2Intervals) {
        super(s1, s2);

        this.s1Intervals = s1Intervals;
        this.s2Intervals = s2Intervals;
    }

    public List<AlignmentInterval> getS1Intervals() {
        return s1Intervals;
    }

    public List<AlignmentInterval> getS2Intervals() {
        return s2Intervals;
    }

    /**
     * Load Protein Sequences.
     *
     * @param r1 list of residues of first protein
     * @param r2 list of residues of second protein
     * @throws IllegalArgumentException
     */
    @Override
    protected void loadSequences(List<Residue> r1, List<Residue> r2) throws IllegalArgumentException {
        if (r1.isEmpty() || r2.isEmpty()) {
            throw new IllegalArgumentException();
        }

        StringBuffer seq1, seq2;
        seq1 = new StringBuffer();
        seq2 = new StringBuffer();

        for (int i = 0; i < r1.size(); i++) {
            Residue r = r1.get(i);
            if (r.isAminoAcid()) {
                ResidueType rt = r.getType();
                seq1.append(rt.getShortcut());
            }
        }

        for (int i = 0; i < r2.size(); i++) {
            Residue r = r2.get(i);
            if (r.isAminoAcid()) {
                ResidueType rt = r.getType();
                seq2.append(rt.getShortcut());
            }
        }

        sequences1.add(seq1.toString());
        sequences2.add(seq2.toString());
    }

    /**
     * Make both sequence of the same length by adding '-' chars to the end.
     * @param s1
     * @param s2 
     */
    protected void balanceSequences(StringBuilder s1, StringBuilder s2) {
        int diff = s1.length() - s2.length();

        if (diff != 0) {
            if (diff < 0) { // s2FinalSequence is longer
                for (int e = 0; e < -diff; e++) {
                    s1.append(EMPTY_RESIDUE);
                }
            } else {
                for (int e = 0; e < diff; e++) {
                    s2.append(EMPTY_RESIDUE);
                }
            }
        }
    }
}
