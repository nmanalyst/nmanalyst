package com.caversoft.structure.comparators;

import com.caversoft.structure.primary.Residue;
import java.util.Comparator;

/**
 * Compares residues using chain:sequence identifiers. The identifiers are
 * compared to each other as strings.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ChainSequenceIdentifierResidueComparator implements Comparator<Residue> {

    @Override
    public int compare(Residue r1, Residue r2) {
        return r1.getChainSequenceIdef().compareTo(r2.getChainSequenceIdef());
    }
    
}
