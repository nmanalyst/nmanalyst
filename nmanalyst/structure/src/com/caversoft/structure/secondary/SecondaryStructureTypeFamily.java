package com.caversoft.structure.secondary;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Enumeration of the basic secondary structure types. <<enumeration>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id: SecondaryStructureTypeFamily.java 1749 2014-08-12 13:39:10Z xjurc $
 */

@WorkspaceType(uuid = "84e8d8e4-6db6-4ce3-b71e-a7d3665dd67c")
public enum SecondaryStructureTypeFamily {

    @XStreamAlias("HELIX")
    HELIX,
    
    @XStreamAlias("STRAND")
    STRAND,
    
    @XStreamAlias("COIL")
    COIL,
    
    @XStreamAlias("UNDEFINED")
    UNDEFINED
}
