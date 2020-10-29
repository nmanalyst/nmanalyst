package cz.caver.controller.algorithm.alignment;

/**
 * Residue mapping between aligned sequences. Enables residue indices from the first
 * sequence to be translated for the second sequence and vice versa.
 * 
 * TODO might not work when used with CombinatorialSequenceAlignment
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SequenceMapping {

    public static final int NOT_FOUND = -1;
    
    private final SequenceAlignment alignment;
    private int[] firstIndices;
    private int[] secondIndices;
    
    public SequenceMapping(SequenceAlignment alignment) {
        this.alignment = alignment;
        mapIndices();
    }
    
    private void mapIndices() {
        firstIndices = new int[alignment.getSecondSequence().length()];
        secondIndices = new int[alignment.getFirstSequence().length()];
        
        int length = alignment.getFirstAlignedSequence().length();
        int firstIdx = 0;
        int secondIdx = 0;
        for (int i = 0; i < length; i++) {
            char first = alignment.getFirstAlignedSequence().charAt(i);
            char second = alignment.getSecondAlignedSequence().charAt(i);
            if (first == second) {
                secondIndices[firstIdx] = secondIdx;
                firstIndices[secondIdx] = firstIdx;
                firstIdx++;
                secondIdx++;
            } else if (first == '-' && second != '-') { // insertion in s1
                firstIndices[secondIdx] = NOT_FOUND;
                secondIdx++;
            } else if (first != '-' && second == '-') { // insertion in s2
                secondIndices[firstIdx] = NOT_FOUND;
                firstIdx++;
            } else { // mismatch
                secondIndices[firstIdx] = secondIdx;
                firstIndices[secondIdx] = firstIdx;
                firstIdx++;
                secondIdx++;
            }
        }
    }
    
    public int getFirstSequenceIndex(int secondIdx) {
        return firstIndices[secondIdx];
    }
    
    public int getSecondSequenceIndex(int firstIdx) {
        return secondIndices[firstIdx];
    }
    
}
