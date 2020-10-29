package cz.caver.visualization.workspace.old;

//package cz.caver.visualization.workspace;
//
//import com.thoughtworks.xstream.annotations.XStreamAlias;
//import cz.caver.visualization.data.datasets.nested.AggregatedDataset;
//import cz.caver.visualization.data.interfaces.IDataItem;
//import cz.caver.workspace.annotation.WorkspaceType;
//
///**
// * The storable counterpart of an {@link NestedDataset}.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// * <p>
// * Versions:
// * <ul>
// * <li>
// * In 2.1. this class was removed.
// * </li>
// * </ul>
// */
//@WorkspaceType(uuid = "c3b8cae6-a1c1-420a-87cd-0bbb25324e0e",
//        fieldOrder = {"nestedDataset", "dataItems", "sortingProperties", "datasetProperties"})
//public class StorableNestedDataset extends StorableDataset {
//
//    /**
//     * The nested dataset that was inside a dataset that is stored in this
//     * storable object.
//     */
//    @XStreamAlias("nestedDataset")
//    protected StorableDataset nestedDataset;
//
//
//    /**
//     * An empty constructor used for deserialization.
//     */
//    public StorableNestedDataset() {
//    }
//
//    /**
//     * Constructs a new storable object by extracting values from a given
//     * dataset.
//     *
//     * @param dataset the dataset to be stored
//     */
//    public StorableNestedDataset(AggregatedDataset<? extends IDataItem> dataset) {
//        super(dataset);
//        // Stores the nested dataset
//        //nestedDataset = new StorableDataset(dataset.getNestedDataset());
//    }
//
//    /**
//     * Restores the stored values back into a given dataset.
//     *
//     * @param dataset the dataset to be restored from this storable object
//     */
//    public void restore(AggregatedDataset<? extends IDataItem> dataset) {
//        super.restore(dataset);
//        // Restores the nested dataset
//        //nestedDataset.restore(dataset.getNestedDataset());
//    }
//
//}
