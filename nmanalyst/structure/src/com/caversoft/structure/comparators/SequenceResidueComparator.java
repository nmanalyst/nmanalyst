package com.caversoft.structure.comparators;

import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compares residues using provided chain order and their sequence numbers.
 * Unknown, e.g. removed, residues are compared in the following way:
 * <ul>
 *   <li>they appear after known residues in the sequence,</li>
 *   <li>they are compared using chain:sequence identifiers among each other.</li>
 * </ul>
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
//@WorkspaceType(uuid = "629cfbd4-6cbc-49a9-a5d4-2e96669fa206")
public class SequenceResidueComparator implements Comparator<Residue> {

    private Map<String, Integer> chainIndices = new HashMap<>();
    
    /**
     * Creates a new sequence residue comparator which uses the provided
     * {@code chains} sequence to sort the known residues.
     * 
     * @param chains chain order
     */
    public SequenceResidueComparator(List<Chain> chains) {
        for (int i = 0; i < chains.size(); i++) {
            chainIndices.put(chains.get(i).getIdentifier(), i);
        }
    }
    
    @Override
    public int compare(Residue o1, Residue o2) {
        Integer chainIdx1 = chainIndices.get(o1.getChain().getIdentifier());
        Integer chainIdx2 = chainIndices.get(o2.getChain().getIdentifier());
        
        if (chainIdx1 != null) {
            if (chainIdx2 != null) {
                int result = Integer.compare(chainIdx1, chainIdx2);
                if (result == 0) {
                    return Integer.compare(o1.getSequenceNumber(), o2.getSequenceNumber());
                }
                return result;
            } else { // chainIdx2 == null, r2 probably removed
                return -1;
            }
        } else if (chainIdx2 != null) { // chainIdx1 == null, r1 probably removed
            return 1;
        } else { // r1 and r2 probably removed
            return o1.getChainSequenceIdef().compareTo(o2.getChainSequenceIdef());
        }
    }
    
}
