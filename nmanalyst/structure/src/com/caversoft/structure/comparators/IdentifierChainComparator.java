package com.caversoft.structure.comparators;

import com.caversoft.structure.primary.Chain;
import java.util.Comparator;

/**
 *
 * @author Adam
 */
public class IdentifierChainComparator implements Comparator<Chain> {

    @Override
    public int compare(Chain c1, Chain c2) {
        return c1.getIdentifier().compareTo(c2.getIdentifier());
    }
    
}
