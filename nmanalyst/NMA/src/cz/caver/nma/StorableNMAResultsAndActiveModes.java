/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.List;
import java.util.Map;

/**
 *
 * @author Pierre
 */
@WorkspaceType(uuid = StorableNMAResultsAndActiveModes.UUID,
        fieldOrder = {"isWorkspaceExperimental", "nmaResults", "correlations", "activeStorableModes", "activeStorableNmaListSelContents",
            "activeStorableCombinations", "fluctuations", "structureAlignmentComputationDirectory", "nmaCharts", "combineNmaCharts",
        "structureListIndices"})
public class StorableNMAResultsAndActiveModes {

    public static final String UUID = "e4537d81-b699-4bb8-8216-8ef5ddf25937";

    @XStreamAlias("isWorkspaceExperimental")
    public Boolean isWorkspaceExperimental = true;
    
    /**
     * All computed NMAs.
     */
    @XStreamAlias("nmaResults")
    public Map<StorableStructure, /*List<*/ StorableNMAResult> nmaResults;

    @XStreamAlias("correlations")
    public Map<StorableStructure, /*List<*/ StorableCorrelations> correlations;

    @XStreamAlias("fluctuations")
    public Map<StorableStructure, /*List<*/ StorableFluctuations> fluctuations;

    @XStreamAlias("structureAlignmentComputationDirectory")
    public File structureAlignmentComputationDirectory;

    @XStreamAlias("nmaCharts")
    public Map<StorableStructure, /*List<*/ StorableNMAChart> nmaCharts;

    @XStreamAlias("combineNmaCharts")
    public Map<StorableStructure, /*List<*/ StorableCombineNMAChart> combineNmaCharts;

    @XStreamAlias("structureListIndices")
    public Map<Integer, StorableStructure> structureListIndices;
    
    /**
     * Active single mode.
     */
    @XStreamAlias("activeStorableModes")
    public Map<StorableStructure, StorableNMA> activeStorableModes;

    @XStreamAlias("activeStorableNmaListSelContents")
    public Map<StorableStructure, List<StorableNMA>> activeStorableNmaListSelContents;
    
    /**
     * Active single mode.
     */
    @XStreamAlias("activeStorableCombinations")
    public Map<StorableStructure, StorableNMACombination> activeStorableCombinations;

}
