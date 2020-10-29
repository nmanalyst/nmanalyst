package cz.caver.controller.algorithm.alignment;

/**
 * Representation of a so called Aligned Fragment Pair - pair of releted 
 * residues' sequence numbers.
 */
public class AlignedFragmentPair {

    /** ID of the first residue. */
    public int first;
    /** ID of the second residue. */
    public int second;

    public AlignedFragmentPair() {
    }

    public AlignedFragmentPair(int first, int second) {
        this.first = first;
        this.second = second;
    }
}
