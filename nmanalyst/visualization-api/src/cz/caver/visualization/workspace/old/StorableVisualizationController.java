package cz.caver.visualization.workspace.old;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.controllers.AbstractVisController;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.HashMap;
import java.util.Map;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The base storable class saving various settings from
 * {@link AbstractVisController}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "fd61648a-09d1-44bb-8acd-ee127109948c", fieldOrder = {"datasets"})
public class StorableVisualizationController {

    /**
     * The datasets stored in the controller with their corresponding data type.
     */
    @XStreamAlias("datasets")
    public Map<IDataType, StorableDataset> datasets = new HashMap<>();

    /**
     * An empty constructor used for deserialization.
     */
    public StorableVisualizationController() {
    }

    /**
     * TODO JavaDoc
     *
     * @param datasets datasets to be stored
     * @param context
     */
    public StorableVisualizationController(Map<IDataType, IDataset<? extends IDataItem_OLD>> datasets, SaveContext context) {
        for (IDataType type : datasets.keySet()) {
            this.datasets.put(type, new StorableDataset(datasets.get(type), context));
        }
    }

    /**
     * Restores the stored values back into a given controller.
     *
     * @param controller the controller to be restored from this storable object
     * @param context the workspace context
     */
    public void restore(AbstractVisController controller, LoadContext context) {
        for (IDataType type : datasets.keySet()) {

            IDataset<? extends IDataItem_OLD> dataset = datasets.get(type).getDatasetInstance(context);
            datasets.get(type).restore(dataset, context);
            controller.setDataset(type, dataset);
        }
    }

    public void getStorableDatasetInstance(IDataType type) {

    }

}
