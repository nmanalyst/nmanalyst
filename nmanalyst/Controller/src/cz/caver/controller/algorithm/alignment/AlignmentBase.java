package cz.caver.controller.algorithm.alignment;

import com.caversoft.console.Console;
import com.caversoft.console.gui.ConsoleCallbackComponent;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.comparators.SequenceResidueComparator;
import com.caversoft.structure.primary.Residue;
import java.awt.EventQueue;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Basic sequence alignment abstract class.
 *
 * @author Jakub Vallo <author08@nmanalyst.invalid>
 */
public abstract class AlignmentBase {

    public static final char EMPTY_RESIDUE = '-'; // gap character
    
    protected Blosum scoringMatrix; // blosum matrix; blosum62 default
    protected String sequence1; // first sequence
    protected String sequence2; // second sequence
    protected SequenceAlignment alignment; // final aligment
    protected Structure s1 = null;
    protected Structure s2 = null;

    public AlignmentBase(Structure s1, Structure s2) {
        scoringMatrix = Blosum.BLOSUM62;

        this.s1 = s1;
        this.s2 = s2;
    }

    public Structure getStructure1() {
        return s1;
    }

    public Structure getStructure2() {
        return s2;
    }

    /**
     * Loads protein sequences which are to be aligned.
     */
    public abstract void load();

    /**
     * Performs alignment.
     */
    public abstract void align();

    /**
     * Prints alignment to console.
     */
    public abstract void printAlignment();

    /**
     * Applies alignment to CAVER.GUI;
     */
    public abstract void applyAlignment();

    /**
     * Load Protein Sequences.
     *
     * @param r1 list of residues of first protein
     * @param r2 list of residues of second protein
     * @throws IllegalArgumentException
     */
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

        sequence1 = seq1.toString();
        sequence2 = seq2.toString();
    }
    
    /**
     * Get alignment.
     *
     * @return alignment
     */
    public SequenceAlignment getAlignment() {
        return alignment;
    }

    public static int getSequenceStartIndex(Structure structure, String sequence) {
        return getSequenceStartIndex(structure, sequence, -1);
    }
    
    public static int getSequenceStartIndex(Structure structure, String sequence, int startSearchIndex) {
       // finds index of sequence in th structure
       int matchCount = Math.min(10, sequence.length());
       
       Set<Residue> residues = new TreeSet<>(new SequenceResidueComparator(structure.getChains()));
       residues.addAll(structure.getResidues());
       List<Residue> sortedResidues = new ArrayList<>(residues);
       
       for(int r = Math.max(0, startSearchIndex); r < sortedResidues.size(); r++) {
           int numGaps = 0;
           for(int i = 0; i < matchCount; i++) {
               Residue residue = sortedResidues.get(r);    
               
               while(sequence.charAt(i + numGaps) == EMPTY_RESIDUE)
                   numGaps++;
               
               if(residue.getType().getShortcut().charAt(0) != sequence.charAt(i + numGaps)) {
                   break;
               }    
               
               if(i == matchCount - 1) {
                   return r - matchCount + 1;                   
               }
               
               r++;
           }
       }        
       
       return startSearchIndex;
    }
    
    protected void applyAligmentToStructure(String sequence, Structure structure) {
        applyAligmentToStructure(sequence, structure, 0, 0);
    }
    
    /**
     * Fills necessary gaps into the sequence. Useful when no substring is
     * removed from the beginning of the sequence, i.e., Combinatorial etc.
     * 
     * @param sequence
     * @param structure
     * @param trimmedResids
     * @param emptySpacesAtBeginning
     */
    protected void applyAligmentToStructure(String sequence, Structure structure, int trimmedResids, int emptySpacesAtBeginning) {
        structure.getSequenceGaps().clear();

        if (trimmedResids > 0 && emptySpacesAtBeginning > 0) {
            Residue res = structure.getResidues().get(0);

            // fill empty space at the beginning - in case some residues are trimmed
            structure.getSequenceGaps().put(res.getChain().getIdentifier() + ":" + res.getSequenceNumber(), emptySpacesAtBeginning);
        }

        int seqPointer = 0;
        for (int r = trimmedResids; r < structure.getResidueCount(); r++) {
            Residue res = structure.getResidues().get(r);

            if (res == null) {
                continue;
            } else if (res.isLigand() || res.isSolvent()) {
                // append trailing gaps if present
                int gaps = 0;
                while (seqPointer < sequence.length() && sequence.charAt(seqPointer) == EMPTY_RESIDUE) {
                    gaps++;
                    seqPointer++;
                }
                if (gaps > 0) {
                    structure.getSequenceGaps().put(res.getChainSequenceIdef(), gaps);
                }
                continue;
            }
            
            for (int i = seqPointer; i < sequence.length(); i++) {
                seqPointer++;
                char ch = sequence.charAt(i);
                
                if (res.getType() != null && res.getType().getShortcut().charAt(0) == ch) {
                    // skip aligned residue
                    break;
                }

                if (ch == EMPTY_RESIDUE) {
                    String resSeqN;

                    //if (res == null) { // after the very last residue
                    //    resSeqN = structure.getResidues().get(structure.getResidueCount() - 1).getChain().getIdentifier() + ":" + structure.getResidues().get(structure.getResidueCount() - 1).getSequenceNumber();
                    //} else {
                        resSeqN = res.getChainSequenceIdef();
                    //}

                    Integer gaps = structure.getSequenceGaps().get(resSeqN);
                    if (gaps == null) {
                        gaps = 0;
                    }
                    structure.getSequenceGaps().put(resSeqN, gaps + 1);
                }
            }
        }
    }
    
    protected void printToConsole(final String text) {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Console c = new Console();
                WindowManager wm = Lookup.getDefault().lookup(WindowManager.class);
                ConsoleCallbackComponent tc = (ConsoleCallbackComponent) wm.findTopComponent("ConsoleTopComponent");
                c.setCallback(tc);
                c.println(text);
            }
        });
    }
}
