package com.caversoft.structure.utilities;

import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.primary.Bond;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 */
public class ValencesHelper {

    private final static Map<String, Set<Set<String>>> connectedPairs = new HashMap<>();

    static {
        // Tryptophan
        Set<Set<String>> pairs = new HashSet<>();
        connectedPairs.put("W", pairs);
        Set<String> pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CE3");
        pair.add("CZ3");
        
        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CD2");
        pair.add("CE2");

        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CG");
        pair.add("CD1");
        
        // Histidine
        pairs = new HashSet<>();
        connectedPairs.put("C", pairs);
        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CG");
        pair.add("CD2");
        
        // Phenylalanin
        pairs = new HashSet<>();
        connectedPairs.put("F", pairs);
        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CD2");
        pair.add("CE2");
        
        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CG");
        pair.add("CD1");
        
        // Tyrosine
        pairs = new HashSet<>();
        connectedPairs.put("F", pairs);
        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CD2");
        pair.add("CE2");
        
        pair = new HashSet<>();
        pairs.add(pair);
        pair.add("CG");
        pair.add("CD1");
    }

    /**
     *
     * @param bond
     * @return
     */
    public static boolean isAdditionalValencePresent(Bond bond) {
        ResidueType type = bond.getFirstAtom().getResidue().getType();

        if(type == null) {
            return false;
        }
        
        String fan = bond.getFirstAtom().getName();
        String san = bond.getSecondAtom().getName();

        if(connectedPairs.containsKey(type.getShortcut())) {
            for(Set<String> pair : connectedPairs.get(type.getShortcut())) {
                if(pair.contains(fan) && pair.contains(san)) {
                    return true;
                }
            }
        }
       
        return false;
    }
}
