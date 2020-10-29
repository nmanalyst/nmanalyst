package cz.caver.visualization.tunnel.workspace;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.tunnel.molecollar.MoleCollarController;
import cz.caver.visualization.tunnel.molecollar.MoleCollarDataset;
import cz.caver.visualization.tunnel.molecollar.gui.MoleCollarTopComponent;
import cz.caver.visualization.workspace.old.StorableDataset;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.Optional;

/**
 * The storable class saving various settings from
 * {@link MoleCollarController}, {@link MoleCollarTopComponent}, and
 * {@link MoleCollarDataset}.
 * <p>
 * <p>
 * Versions:
 * <ul>
 * <li>
 * In 2.1. the type of 'dataset' variable was changed from
 * 'StorableNestedDataset' to 'StorableDataset'.
 * </li>
 * </ul>
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "46bf5968-30e9-4096-8442-a723c10fa986",
        fieldOrder = {"dataset", "coloringPropertyID", "show3D", "circles"})
public class StorableMoleCollarSettings {

    /**
     * The datasets stored in the controller with their corresponding tunnel.
     */
    @XStreamAlias("dataset")
    public Optional<StorableDataset> dataset = Optional.empty();

    /**
     * The coloring property ID stored in the plot.
     */
    @XStreamAlias("coloringPropertyID")
    public IPropertyID coloringPropertyID;

    /**
     * The flag determining whether the clip plane should be displayed in 3D.
     */
    @XStreamAlias("show3D")
    public boolean show3D;

    /**
     * The flag determining whether or not the circles should be displayed.
     */
    @XStreamAlias("circles")
    public boolean circles;

    /**
     * An empty constructor used for deserialization.
     */
    public StorableMoleCollarSettings() {
    }
}
