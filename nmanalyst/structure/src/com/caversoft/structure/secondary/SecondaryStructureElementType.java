package com.caversoft.structure.secondary;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * Enumeration of various types of secondary structure elements. <<enumeration>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id: SecondaryStructureElementType.java 1749 2014-08-12 13:39:10Z xjurc $
 */
@WorkspaceType(uuid = "08e17ca9-0b11-451c-a832-0a651821cd87")
public enum SecondaryStructureElementType {

    @XStreamAlias("ALPHA_HELIX")
    ALPHA_HELIX,
    
    @XStreamAlias("BETA_STRAND")
    BETA_STRAND,
    
    @XStreamAlias("EXTENDED_STRAND")
    EXTENDED_STRAND,
    
    @XStreamAlias("HELIX_3")
    HELIX_3,
    
    @XStreamAlias("HELIX_PI")
    HELIX_PI,
    
    @XStreamAlias("TURN")
    TURN,
    
    @XStreamAlias("BEND")
    BEND,
    
    @XStreamAlias("COIL")
    COIL
}
