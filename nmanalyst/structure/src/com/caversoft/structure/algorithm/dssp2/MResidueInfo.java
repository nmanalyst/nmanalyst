package com.caversoft.structure.algorithm.dssp2;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
class MResidueInfo {

    MResidueType type;
    char code;
    String name;

    public MResidueInfo(MResidueType type, char code, String name) {
        this.type = type;
        this.code = code;
        this.name = name;
    }
    
}
