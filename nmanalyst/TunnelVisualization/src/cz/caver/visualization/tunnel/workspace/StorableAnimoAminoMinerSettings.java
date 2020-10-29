package cz.caver.visualization.tunnel.workspace;

import com.caversoft.tunnel.model.StorableTunnel;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.tunnel.aam.AnimoAminoMinerController;
import cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerPlot;
import cz.caver.visualization.tunnel.aam.gui.AnimoAminoMinerTopComponent;
import cz.caver.visualization.workspace.old.StorableDataset;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The storable class saving various settings from
 * {@link AnimoAminoMinerController}, {@link AnimoAminoMinerTopComponent}, and
 * {@link AnimoAminoMinerPlot}.
 * <p>
 * Versions:
 * <ul>
 * <li>
 * In 2.1. the type of 'datasets' variable was changed from
 * Map<StorableTunnel, StorableNestedDataset> to
 * Map<StorableTunnel, StorableDataset>
 * </li>
 * </ul>
 * <p>
 * TODO: write migration scheme.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "7e9f8a8a-fcfb-4d31-a741-dec5e34c15eb",
        fieldOrder = {"datasets", "activeTunnel", "graphColoringPropertyID", "residuesColoringPropertyID", "useCoarseShape", "cursorPosition", "volumes"})
public class StorableAnimoAminoMinerSettings {

    /**
     * The datasets stored in the controller with their corresponding tunnel.
     */
    @XStreamAlias("datasets")
    public Map<StorableTunnel, StorableDataset> datasets = new HashMap<>();

    /**
     * The currently active tunnel stored in controller.
     */
    @XStreamAlias("activeTunnel")
    public Optional<StorableTunnel> activeTunnel = Optional.empty();

    /**
     * The graph coloring property ID stored in the plot.
     */
    @XStreamAlias("graphColoringPropertyID")
    public IPropertyID graphColoringPropertyID;

    /**
     * The residue coloring property ID stored in the plot.
     */
    @XStreamAlias("residuesColoringPropertyID")
    public IPropertyID residuesColoringPropertyID;

    /**
     * The flag determining whether or not the coarse residue shape should be
     * used.
     */
    @XStreamAlias("useCoarseShape")
    public boolean useCoarseShape;

    /**
     * The positions of MoleCollar cursor. TODO change to allow multiple values
     * later.
     */
    @XStreamAlias("cursorPosition")
    public double cursorPosition;

    /**
     * The MoleCollar folders with volumes - TODO move this to
     * MolleCollarStorableSettings.
     */
    @XStreamAlias("volumes")
    public Map<StorableTunnel, String> volumes = new HashMap<>();

    /**
     * An empty constructor used for deserialization.
     */
    public StorableAnimoAminoMinerSettings() {
    }
}
