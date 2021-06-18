package com.caversoft.structure.secondary;

import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.List;

/**
 * Representation of a chain's (molecule's) secondary structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id: SecondaryStructure.java 1686 2014-07-23 15:25:35Z xstrnad2 $
 */
public class SecondaryStructure {

    /**
     * List of all secondary structure elements in proper order.
     */
    private List<SecondaryStructureElement> elements;
    /**
     * Related chain (molecule).
     */
    private Chain chain;

    public SecondaryStructure(Chain chain) {
        elements = new ArrayList<>();
        this.chain = chain;
    }

    /**
     * Adds a new secondary structure element.
     *
     * @param element secondary structure element
     */
    public void addElement(SecondaryStructureElement element) {
        elements.add(element);
    }

    public List<SecondaryStructureElement> getSecondaryStructureElements() {
        return elements;
    }

    public SecondaryStructureElement getSecondaryStructureElement(Residue r) {
        int index = r.getChain().getResidues().indexOf(r);
        
        for (SecondaryStructureElement elem : elements) {
            if (elem.getStartIndex() <= index && index <= elem.getEndIndex()) {
                return elem;
            }
        }
        
        return null;
    }
    
    /**
     * Returns the chain on which the secondary structure is computed.
     *
     * @return chain, on which the secondary structure is computed
     */
    public Chain getChain() {
        return chain;
    }
//    /**
//     * Returns the number of secondary structures of given structure.
//     *
//     * @return
//     */
//    public int getSStructureCount() {
//        return secondaryStructures.size();
//    }
//
//    /**
//     * Returns the secondary structure of given code.
//     *
//     * @param i code
//     * @return secondary structure
//     */
//    public SecondaryStructureElement getSStructure(int i) {
//        return secondaryStructures.get(i);
//    }
//
//    /**
//     * From given residue ID it generates its family type
//     *
//     * @param aacIdx residue ID
//     * @return family type
//     */
//    public SecondaryStructureFamilyType getSSFromAminoacid(int aacIdx) {
//        if (aacIdx < rawSStructureCodes.length) {
//            return getSStructureFamilyCode(rawSStructureCodes[aacIdx]);
//        } else {
//            return SecondaryStructureFamilyType.COIL;
//        }
//    }
//
//    public void test() {
//        for (int i = 0; i < elements.size(); i++) {
//            System.out.println(elements.get(i));
//        }
//        for (int i = 0; i < rawData.length; i++) {
//            System.out.println(rawData[i]);
//        }
//    }
}
