package com.caversoft.structure.color;

/**
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public enum StructureColoringType {

    ATOM("Atoms"),
    CARBON("Carbons"),
    RESIDUE("Residues"),
    CHAIN("Chains"),
    UNIFORM("Uniform"),
    SECONDARY_STRUCTURE("Secondary structures"),
    PHYSICAL("Physical"),
    CUSTOM("Custom");
    
    private final String name;

    private StructureColoringType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
    
    @Override
    public String toString() {
        return name;
    }
    
}
