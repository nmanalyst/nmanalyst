package cz.caver.controller.algorithm.alignment;

/**
 * Class representing sequence alignment of two proteins.
 *
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SequenceAlignment implements Comparable<SequenceAlignment> {

    private String seq1;
    private String seq2;
    private String aligned1;
    private String aligned2;
    private int score;
    private int seq1TrimmedResids = 0;
    private int seq2TrimmedResids = 0;

    public SequenceAlignment(String seq1, String seq2, String aligned1, String aligned2, int score) {
        if (seq1 == null || seq2 == null) {
            throw new IllegalArgumentException("seq1 or seq2 is null");
        }
        if (aligned1 == null || aligned2 == null) {
            throw new IllegalArgumentException("aligned1 or aligned2 is null");
        }

        this.seq1 = seq1;
        this.seq2 = seq2;
        this.aligned1 = aligned1;
        this.aligned2 = aligned2;
        this.score = score;
    }

    public void setFirstSeqTrimmedResids(int val) {
        this.seq1TrimmedResids = val;
    }

    public int getFirstSeqTrimmedResids() {
        return seq1TrimmedResids;
    }

    public void setSecondSeqTrimmedResids(int val) {
        this.seq2TrimmedResids = val;
    }

    public int getSecondSeqTrimmedResids() {
        return seq2TrimmedResids;
    }

    public String getFirstSequence() {
        return seq1;
    }
    
    public String getSecondSequence() {
        return seq2;
    }
    
    public String getFirstAlignedSequence() {
        return aligned1;
    }

    public String getSecondAlignedSequence() {
        return aligned2;
    }

    public void setScore(int s) {
        score = s;
    }

    public int getScore() {
        return score;
    }

    @Override
    public String toString() {
        return seq1 + "\n" + seq2 + "\n" + "Score: " + score;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof SequenceAlignment)) {
            return false;
        }
        SequenceAlignment another = (SequenceAlignment) obj;

        if (!seq1.equals(another.seq1)) {
            return false;
        }
        if (!seq2.equals(another.seq2)) {
            return false;
        }
        if (!aligned1.equals(another.aligned1)) {
            return false;
        }
        if (!aligned2.equals(another.aligned2)) {
            return false;
        }
        if (score != another.score) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash;
        int multi = 17;
        int prime = 137;

        hash = seq1.hashCode() * multi + prime;
        hash += seq2.hashCode() * multi + prime;
        hash += aligned1.hashCode() * multi + prime;
        hash += aligned2.hashCode() * multi + prime;
        hash += score * multi + prime;

        return hash;
    }

    @Override
    public int compareTo(SequenceAlignment s) {
        return score - s.score;
    }
    
}