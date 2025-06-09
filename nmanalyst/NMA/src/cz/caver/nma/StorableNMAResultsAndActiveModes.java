package cz.caver.nma;

import com.caversoft.structure.controller.StorableStructure;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.annotation.WorkspaceType;
import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * Main storage class for NMA-related data in workspace.
 */
@WorkspaceType(uuid = StorableNMAResultsAndActiveModes.UUID,
        fieldOrder = {"isWorkspaceExperimental", "nmaResults", "correlations", "activeStorableModes",
            "activeStorableNmaListSelContents", "activeStorableCombinations", "fluctuations",
            "structureAlignmentComputationDirectory", "structureAlignmentRelativePath",
            "alignmentDataEmbedded", "nmaCharts", "combineNmaCharts",
            "structureListIndices", "nmaTrajectories"})
public class StorableNMAResultsAndActiveModes {

    public static final String UUID = "e4537d81-b699-4bb8-8216-8ef5ddf25937";

    @XStreamAlias("isWorkspaceExperimental")
    public Boolean isWorkspaceExperimental = true;

    /**
     * All computed NMAs.
     */
    @XStreamAlias("nmaResults")
    public Map<StorableStructure, StorableNMAResult> nmaResults;

    @XStreamAlias("correlations")
    public Map<StorableStructure, StorableCorrelations> correlations;

    @XStreamAlias("fluctuations")
    public Map<StorableStructure, StorableFluctuations> fluctuations;

    @XStreamAlias("structureAlignmentComputationDirectory")
    public File structureAlignmentComputationDirectory;

    /**
     * Relative path to alignment directory (for cross-platform compatibility)
     */
    @XStreamAlias("structureAlignmentRelativePath")
    public String structureAlignmentRelativePath;

    /**
     * Flag indicating if alignment data is embedded in workspace
     */
    @XStreamAlias("alignmentDataEmbedded")
    public Boolean alignmentDataEmbedded = false;

    @XStreamAlias("nmaCharts")
    public Map<StorableStructure, StorableNMAChart> nmaCharts;

    @XStreamAlias("combineNmaCharts")
    public Map<StorableStructure, StorableCombineNMAChart> combineNmaCharts;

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
     * Active mode combinations.
     */
    @XStreamAlias("activeStorableCombinations")
    public Map<StorableStructure, StorableNMACombination> activeStorableCombinations;

    /**
     * Normal mode trajectories.
     */
    @XStreamAlias("nmaTrajectories")
    public Map<StorableStructure, StorableNMATrajectory> nmaTrajectories;
}
