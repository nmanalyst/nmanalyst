package cz.visitlab.visualization.properties;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.caver.workspace.annotation.WorkspaceType;

/**
 * The enum that identifies the basic properties provided by this module.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "3b9cfa8f-6520-4b86-b9f4-3ae2bab6c7dd")
public enum PropertyID implements IPropertyID {
    
    //@XStreamAlias("DEFAULT")                 DEFAULT,
    @XStreamAlias("HYDROPHOBICITY")          HYDROPHOBICITY,
    @XStreamAlias("ALPHABETICAL")            ALPHABETICAL, // TODO remove
    @XStreamAlias("TIME")                    TIME,
    @XStreamAlias("AREA")                    AREA,
    @XStreamAlias("CHARGE")                  CHARGE, /*USED TO BE PARTIAL_CHARGE*/
    @XStreamAlias("DONORS_ACCEPTORS")        DONORS_ACCEPTORS,
    @XStreamAlias("POSITION_X")              POSITION_X,
    @XStreamAlias("POSITION_Y")              POSITION_Y,
    @XStreamAlias("POSITION_Z")              POSITION_Z,
    @XStreamAlias("RESIDUE_SEQUENCE_NUMBER") RESIDUE_SEQUENCE_NUMBER,
    @XStreamAlias("RESIDUE_SEQUENCE_CHAIN_NUMBER") RESIDUE_SEQUENCE_CHAIN_NUMBER,
    @XStreamAlias("RESIDUE_NAME")            RESIDUE_NAME,
    @XStreamAlias("ATOM_PARTIAL_CHARGE")     ATOM_PARTIAL_CHARGE,
    @XStreamAlias("ATOM_ELEMENT")            ATOM_ELEMENT,
    @XStreamAlias("ATOM_RESIDUE_ID")         ATOM_RESIDUE_ID,
    @XStreamAlias("NUMBER_OF_MERGED_ITEMS")  NUMBER_OF_MERGED_ITEMS,
    @XStreamAlias("RESIDUE_SET")             RESIDUE_SET,
    //@XStreamAlias("SERIES_ID")               SERIES_ID,
}
