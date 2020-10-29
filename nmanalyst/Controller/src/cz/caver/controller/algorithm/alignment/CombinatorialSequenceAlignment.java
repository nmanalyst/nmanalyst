package cz.caver.controller.algorithm.alignment;

import java.util.List;
import com.caversoft.console.Console;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import java.awt.EventQueue;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Sequence alignment class; computed from CE algorithm of structure alignment.
 *
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 */
public class CombinatorialSequenceAlignment extends AlignmentBase {

    //class specific atributes
    private AlignedFragmentPair[] path; //alpha atom path from CE
    private int sizeAFP = 0; //size of AFP path fragment
    private int rScore = 0; //score relative to full length of an alignment

    public CombinatorialSequenceAlignment(Structure s1, Structure s2) {
        super(s1, s2);
    }

    @Override
    public void load() {
        this.loadSequences(s1.getResidues(), s2.getResidues());

        // get c-alpha coordinates of the two selected structures
        List<Atom> c1 = s1.getCAlphaAtoms();
        List<Atom> c2 = s2.getCAlphaAtoms();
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
        final CombinatorialExtensions ce = Lookup.getDefault().lookup(CombinatorialExtensions.class);
        ce.align(coords1, coords2);

        this.setPath(ce.getBestPath(), ce.getAFPSize());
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
        this.path = new AlignedFragmentPair[p.length];

        System.arraycopy(p, 0, this.path, 0, p.length);
        this.sizeAFP = winSize;
    }

    /**
     * Print Alignment to console.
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
                c.println("Combinatorial Alignment: \n" + alignment.toString() + "\nRelative Score: " + rScore);
            }
        });
    }

    /**
     * Perform protein alignment.
     */
    @Override
    public void align() {
        if (sequence1 == null || sequence2 == null) {
            throw new IllegalArgumentException("sequence1 or sequence2 is null");
        }

        StringBuilder firstSeq = new StringBuilder();
        StringBuilder secondSeq = new StringBuilder();

        firstSeq.append(sequence1);
        secondSeq.append(sequence2);

        int gFirst; // gap insertion
        int gSecond;

        int gSeq1 = 0; // gap counters
        int gSeq2 = 0;

        int pFirst; // gap positions
        int pSecond;

        int end = 0; // end of paths flag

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
                    secondSeq.insert(pSecond + sizeAFP, EMPTY_RESIDUE);
                    gSeq2++;
                }

                for (int j = 0; j < gSecond - gFirst; j++) {
                    firstSeq.insert(pFirst + sizeAFP, EMPTY_RESIDUE);
                    gSeq1++;
                }
            }
        }

        firstSeq.setLength(path[end].first + gSeq1 + sizeAFP);
        secondSeq.setLength(path[end].second + gSeq2 + sizeAFP);

        firstSeq.delete(0, path[0].first);
        secondSeq.delete(0, path[0].second);

        int score = computeScore(firstSeq.toString(), secondSeq.toString());
        alignment = new SequenceAlignment(sequence1, sequence2,
                firstSeq.toString(), secondSeq.toString(), score);
        alignment.setFirstSeqTrimmedResids(path[0].first);
        alignment.setSecondSeqTrimmedResids(path[0].second);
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
        rScore = score;
    }

    /**
     * Applies alignment to CAVER.GUI;
     */
    @Override
    public void applyAlignment() {
        //int addToSeq1Beginning = alignment.getFirstSeqTrimmedResids();
        //int addToSeq2Beginning = alignment.getSecondSeqTrimmedResids();

        int addToSeq1Beginning = getSequenceStartIndex(s1, alignment.getFirstAlignedSequence(), alignment.getFirstSeqTrimmedResids());
        int addToSeq2Beginning = getSequenceStartIndex(s2, alignment.getSecondAlignedSequence(), alignment.getSecondSeqTrimmedResids());
        
        if (addToSeq1Beginning > addToSeq2Beginning) {
            addToSeq2Beginning = addToSeq1Beginning - addToSeq2Beginning;
            addToSeq1Beginning = 0;
        } else if (addToSeq1Beginning < addToSeq2Beginning) {
            addToSeq1Beginning = addToSeq2Beginning - addToSeq1Beginning;
            addToSeq2Beginning = 0;
        } else {
            addToSeq2Beginning = 0;
            addToSeq1Beginning = 0;
        }

        //applyAligmentToStructure(alignment.getFirstSequence(), s1, alignment.getFirstSeqTrimmedResids());
        //applyAligmentToStructure(alignment.getSecondSequence(), s2, alignment.getSecondSeqTrimmedResids());                
        applyAligmentToStructure(alignment.getFirstAlignedSequence(), s1, alignment.getFirstSeqTrimmedResids(), addToSeq1Beginning);
        applyAligmentToStructure(alignment.getSecondAlignedSequence(), s2, alignment.getSecondSeqTrimmedResids(), addToSeq2Beginning);
    }
}
