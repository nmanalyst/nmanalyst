/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;

/**
 *
 * @author Pierre
 */
@WorkspaceType(uuid = StorableFluctuations.UUID,
        fieldOrder = {"toggleFluctuationsButtonState", "structuralAlignmentToggleButtonState",
            "comparativeToggleButtonState", "structureAlignmentComputationDirectory"})
public class StorableFluctuations {

    public static final String UUID = "1837b82c-7e80-48c6-b831-1a7fd212f75c";

    /**
     * NMATopComponent - AlignStructure
     */
    @XStreamAlias("toggleFluctuationsButtonState")
    public Boolean toggleFluctuationsButtonState;

    /**
     * FluctuationTopComponent - StructureAlignment
     */
    @XStreamAlias("structuralAlignmentToggleButtonState")
    public Boolean structuralAlignmentToggleButtonState;

    /**
     * FluctuationTopComponent - ComparativeMode
     */
    @XStreamAlias("comparativeToggleButtonState")
    public Boolean comparativeToggleButtonState;
    
    @XStreamAlias("structureAlignmentComputationDirectory")
    public File structureAlignmentComputationDirectory;
            

}
