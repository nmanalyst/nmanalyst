package cz.caver.controller.algorithm.alignment;

import java.util.List;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import javax.vecmath.Vector3f;

/**
 * Sequence alignment class; computed from CE algorithm of structure alignment.
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 */
public class CombinatorialIntervalSequenceAlignment extends IntervalAlignmentBase {

    //class specific atributes
    private List<AlignedFragmentPair[]> paths; //alpha atom path from CE
    private List<Integer> sizeAFP; //size of AFP path fragment
    private List<Integer> rScore; //score relative to full length of an alignment
    
    public CombinatorialIntervalSequenceAlignment(Structure s1, Structure s2, List<AlignmentInterval> s1Int, List<AlignmentInterval> s2Int) {
        super(s1, s2, s1Int, s2Int);

        paths = new ArrayList<>();
        sizeAFP = new ArrayList<>();
        rScore = new ArrayList<>();        
    }

    @Override
    public void load() {
        for (int in = 0; in < s1Intervals.size(); in++) {
            AlignmentInterval s1In = s1Intervals.get(in);
            AlignmentInterval s2In = s2Intervals.get(in);

            //this.loadSequences(s1.getResidues(), s2.getResidues());
            List<Residue> s1Resids = AlignmentHelper.getResidues(s1, s1In);
            List<Residue> s2Resids = AlignmentHelper.getResidues(s2, s2In);
            this.loadSequences(s1Resids, s2Resids);

            // get c-alpha coordinates of the two selected structures
            List<Atom> c1 = getAlphaCarbons(s1Resids);
            List<Atom> c2 = getAlphaCarbons(s2Resids);
            // save their coordinates
            Vector3f[] coords1 = new Vector3f[c1.size()];
            Vector3f[] coords2 = new Vector3f[c2.size()];
            for (int i = 0; i < c1.size(); i++) {
                coords1[i] = c1.get(i).getPosition(0);
            }
            for (int i = 0; i < c2.size(); i++) {
                coords2[i] = c2.get(i).getPosition(0);
            }
            // get the alignment
            CombinatorialExtensions ce = new CombinatorialExtensions(); // Lookup.getDefault().lookup(CombinatorialExtensions.class);
            StructureAlignment sa = ce.align(coords1, coords2);

            this.setPath(ce.getBestPath(), ce.getAFPSize());
        }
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

            // add trimmed residues - spaces
            int diff = ia.getFirstSeqTrimmedResids() - ia.getSecondSeqTrimmedResids();
            if (diff != 0) {
                if (ia.getFirstSeqTrimmedResids() > ia.getSecondSeqTrimmedResids()) {
                    for(int i = 0; i < diff; i++) {
                        s1FinalSequence.append(EMPTY_RESIDUE);
                    }
                } else {
                    for(int i = 0; i < -diff; i++) {
                        s2FinalSequence.append(EMPTY_RESIDUE);
                    }
                }
            }

            // add trimmed residues - only COMBINATORIAL alignment so far
            for (int i = 0; i < ia.getFirstSeqTrimmedResids(); i++) {
                Residue r = s1Residues.get(s1Pointer++);
                if (r.isAminoAcid()) {
                    s1FinalSequence.append(r.getType().getShortcut());
                    //s1LastSequenceNumber = r.getSequenceNumber();
                }
            }
            
            for (int i = 0; i < ia.getSecondSeqTrimmedResids(); i++) {
                Residue r = s2Residues.get(s2Pointer++);
                if (r.isAminoAcid()) {
                    s2FinalSequence.append(r.getType().getShortcut());
                    //s2LastSequenceNumber = r.getSequenceNumber();
                }
            }

            // add empty spaces if necessary
            balanceSequences(s1FinalSequence, s2FinalSequence);

            // add aligned sequences
            s1FinalSequence.append(ia.getFirstAlignedSequence());
            s1Pointer += ia.getFirstAlignedSequence().length();
            s1LastSequenceNumber = s1Residues.get(s1Pointer - 1).getSequenceNumber(); 
            
            s2FinalSequence.append(ia.getSecondAlignedSequence());
            s2Pointer += ia.getSecondAlignedSequence().length();
            s2LastSequenceNumber = s2Residues.get(s2Pointer - 1).getSequenceNumber(); 
            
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
     * Prints alignment to console.
     */
    @Override
    public void printAlignment() {
        printToConsole("Combinatorial Interval Alignment: \n");

        for (IntervalSequenceAlignment isq : alignments) {
            printToConsole(isq.toString());
        }
    }
    
    private List<Atom> getAlphaCarbons(List<Residue> resids) {
        List<Atom> alphaCarbons = new ArrayList<>();
        
        for(Residue r : resids) {
            for(Atom a : r.getAtoms()) {
                if(a.isAlphaCarbon()) {
                    alphaCarbons.add(a);
                }
            }
        }
        
        return alphaCarbons;
    }
    
    /**
     * Get best path from CE.
     *
     * @param p path
     * @param winSize size of AFP path fragment
     * @throws IllegalArgumentException
     */
    private void setPath(AlignedFragmentPair[] p, int winSize) throws IllegalArgumentException {
        if (p == null || winSize == 0) {
            throw new IllegalArgumentException("null argument");
        }
        AlignedFragmentPair[] arr = new AlignedFragmentPair[p.length];
        this.paths.add(arr);

        System.arraycopy(p, 0, arr, 0, p.length);
        this.sizeAFP.add(winSize);
    }

    /**
     * Perform protein alignment.
     */
    @Override
    public void align() throws NullPointerException {
        if (sequences1.isEmpty() || sequences2.isEmpty()) {
            throw new NullPointerException("Load sequences!");
        }

        for (int p = 0; p < paths.size(); p++) {
            StringBuilder firstSeq = new StringBuilder();
            StringBuilder secondSeq = new StringBuilder();

            sequence1 = sequences1.get(p);
            sequence2 = sequences2.get(p);
            
            firstSeq.append(sequence1);
            secondSeq.append(sequence2);

            int gFirst; //gap insertion
            int gSecond;

            int gSeq1 = 0; // gap counters
            int gSeq2 = 0;

            int pFirst; // gap positions
            int pSecond;

            int end = 0; //end of paths flag

            AlignedFragmentPair[] path = paths.get(p); // paths.size() - 1);

            for (int i = 0; i + 1 < path.length; i++) {
                if (path[i + 1].first == -1) {
                    end = i;
                    break;
                }

                pFirst = path[i].first + gSeq1;
                pSecond = path[i].second + gSeq2;

                gFirst = path[i + 1].first - path[i].first;
                gSecond = path[i + 1].second - path[i].second;

                if (gFirst - gSecond != 0) {
                    for (int j = 0; j < gFirst - gSecond; j++) {
                        secondSeq.insert(pSecond + sizeAFP.get(p), EMPTY_RESIDUE);
                        gSeq2++;
                    }

                    for (int j = 0; j < gSecond - gFirst; j++) {
                        firstSeq.insert(pFirst + sizeAFP.get(p), EMPTY_RESIDUE);
                        gSeq1++;
                    }
                }
            }

            firstSeq.setLength(path[end].first + gSeq1 + sizeAFP.get(p));
            secondSeq.setLength(path[end].second + gSeq2 + sizeAFP.get(p));

            firstSeq.delete(0, path[0].first);
            secondSeq.delete(0, path[0].second);

            int score = computeScore(firstSeq.toString(), secondSeq.toString());
            //SequenceAlignment align = new SequenceAlignment(firstSeq.toString(), secondSeq.toString(), score);
            //align.setFirstSeqTrimmedResids(path[0].first);
            //align.setSecondSeqTrimmedResids(path[0].second);
            
            IntervalSequenceAlignment align = new IntervalSequenceAlignment(sequence1, sequence2,
                    firstSeq.toString(), secondSeq.toString(), score,
                    s1Intervals.get(p), s2Intervals.get(p));
            align.setFirstSeqTrimmedResids(path[0].first);
            align.setSecondSeqTrimmedResids(path[0].second);
            
            alignments.add(align);
        }
    }

    /**
     * Computes score of alignment using scoring matrix; default blosum62. Score
     * is used to compare Combinatorial alignment with Dynamic alignment.
     *
     * @param s1 first aligned sequence
     * @param s2 second aligned sequence
     * @return score
     */
    public int computeScore(String s1, String s2) {
        int score = 0;
        for (int i = 0; i < s2.length(); i++) {
            score += scoringMatrix.score(s1.charAt(i), s2.charAt(i));
        }
        return score;
    }

    /**
     * Compute relative score.
     *
     * @param c length of dynamic programming alignment
     */
    public void computeRScore(int c) {
        int score = this.alignment.getScore();
        score = score * c / this.alignment.getFirstAlignedSequence().length();
        rScore.add(score);
    }

//    /**
//     * Applies alignment to CAVER.GUI;
//     */
//    @Override
//    public void applyAlignment() {
//        //int addToSeq1Beginning = alignment.getFirstSeqTrimmedResids();
//        //int addToSeq2Beginning = alignment.getSecondSeqTrimmedResids();
//
//        int addToSeq1Beginning = getSequenceStartIndex(s1, alignment.getFirstSequence(), alignment.getFirstSeqTrimmedResids());
//        int addToSeq2Beginning = getSequenceStartIndex(s2, alignment.getSecondSequence(), alignment.getSecondSeqTrimmedResids());
//
//        if (addToSeq1Beginning > addToSeq2Beginning) {
//            addToSeq2Beginning = addToSeq1Beginning - addToSeq2Beginning;
//            addToSeq1Beginning = 0;
//        } else if (addToSeq1Beginning < addToSeq2Beginning) {
//            addToSeq1Beginning = addToSeq2Beginning - addToSeq1Beginning;
//            addToSeq2Beginning = 0;
//        } else {
//            addToSeq2Beginning = 0;
//            addToSeq1Beginning = 0;
//        }
//
//        //applyAligmentToStructure(alignment.getFirstSequence(), s1, alignment.getFirstSeqTrimmedResids());
//        //applyAligmentToStructure(alignment.getSecondSequence(), s2, alignment.getSecondSeqTrimmedResids());                
//        applyAligmentToStructure(alignment.getFirstSequence(), s1, alignment.getFirstSeqTrimmedResids(), addToSeq1Beginning);
//        applyAligmentToStructure(alignment.getSecondSequence(), s2, alignment.getSecondSeqTrimmedResids(), addToSeq2Beginning);
//    }
}
