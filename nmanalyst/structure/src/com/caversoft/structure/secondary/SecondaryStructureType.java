package com.caversoft.structure.secondary;

import com.caversoft.structure.chemistry.ChemistryDataType;

/**
 * Representation of a single known type of secondary structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id: SecondaryStructureType.java 927 2013-09-22 17:55:50Z xsustr $
 */
public class SecondaryStructureType extends ChemistryDataType implements Comparable<SecondaryStructureType> {

    /**
     * Creates a new secondary structure type.
     *
     * @param id identifier of the secondary structure (1 - helix, 2 - sheet, 3
     * - coil)
     * @param identifier name of the secondary structure part(helix, sheet,
     * coil)
     */
    public SecondaryStructureType(int id, String identifier) {
        super(id, identifier);
    }

    @Override
    public String toString() {
        return identifier;
    }

    @Override
    public int compareTo(SecondaryStructureType o) {
        if (id < o.getId()) {
            return -1;
        } else if (id == o.getId()) {
            return 0;
        } else {
            return 1;
        }
    }
}
