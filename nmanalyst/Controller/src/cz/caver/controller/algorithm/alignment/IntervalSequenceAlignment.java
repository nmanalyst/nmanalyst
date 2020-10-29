package cz.caver.controller.algorithm.alignment;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class IntervalSequenceAlignment extends SequenceAlignment {
    
    private AlignmentInterval s1Align;
    private AlignmentInterval s2Align;
    
    public IntervalSequenceAlignment(String seq1, String seq2, String s1, String s2, int sc, AlignmentInterval s1Align, AlignmentInterval s2Align) {
        super(seq1, seq2, s1, s2, sc);
        
        this.s1Align = s1Align;
        this.s2Align = s2Align;
    }

    public AlignmentInterval getS1Align() {
        return s1Align;
    }

    public AlignmentInterval getS2Align() {
        return s2Align;
    }
    
}
