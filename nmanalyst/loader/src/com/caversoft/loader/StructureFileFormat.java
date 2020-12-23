package com.caversoft.loader;

/**
 * Known structure file formats.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public enum StructureFileFormat {

    /**
     * Protein database structure file.
     *//**
     * Protein database structure file.
     */
    PDB("PDB"),
    PDBX("PDBX"),
    /**
     * 3DM modificaton of PDB.
     */
    PDB3DM("3DM"),
    PQR("PQR"),
    MOL("MOL"),
    MOL2("MOL2"),
    SDF("SDF"),
    MMCIF("MMCIF"),
    /**
     * Dynamics formats.
     */
    AMBER("Amber", true),
    GROMACS("Gromacs", true),
    CHARMM("CHARMM", true);
    
    private final String name;
    private final boolean dynamics;

    private StructureFileFormat(String name) {
        this(name, false);
    }
    
    private StructureFileFormat(String name, boolean dynamics) {
        this.name = name;
        this.dynamics = dynamics;
    }
    
    public String getName() {
        return name;
    }

    public boolean isDynamics() {
        return dynamics;
    }
    
}
