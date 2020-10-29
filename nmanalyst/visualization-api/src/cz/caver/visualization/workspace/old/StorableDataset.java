package cz.caver.visualization.workspace.old;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.visualization.dataitem.DefaultDataItem_OLD;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import org.jfree.data.Range;
import org.openide.util.Exceptions;
import cz.caver.visualization.properties.CategoricalProperty_OLD;
import cz.caver.visualization.properties.GenericProperty;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.PropertyID;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;

/**
 * The storable counterpart of an {@link IDataset}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * * <p>
 * Versions:
 * <ul>
 * <li>
 * In 2.1. The class was renamed from StorableVisDataset to StorableDataset.
 * </li>
 * <li>
 * In 2.1. The field dataItems was renamed to items.
 * </li>
 * <li>
 In 2.1. The constructor changed from accepting DefaultDataset to IDataset
 interface.
 </li>
 * <li>
 * In 2.1. The 'clazz' item was added.
 * </li>
 * </ul>
 * <p>
 * TODO: write migration scheme.
 */
@WorkspaceType(uuid = "df0c55f4-9757-4748-80d0-7f29184f859b",
        fieldOrder = {"clazz", "items", "sortingProperties", "datasetProperties"})
public class StorableDataset {

    /**
     * The class of the corresponding dataset stored in this storable object.
     * TODO fix the template type.
     */
    @XStreamAlias("clazz")
    protected Class<IDataset<IDataItem_OLD>> clazz;
    /**
     * The list of data items that were inside a dataset stored in this storable
     * object.
     */
    @XStreamAlias("items")
    protected ArrayList<StorableDataItem> items = new ArrayList<>();
    /**
     * The set of properties that were used for sorting a stored dataset.
     * <p>
     * TODO: I am using ArrayList instead of SortedSet as IPropertyID is not
     * Comparable.
     */
    @XStreamAlias("sortingProperties")
    protected ArrayList<IPropertyID> sortingProperties = new ArrayList<>();
    /**
     * The map of all properties that were used to represent data items stored
     * in this dataset.
     * <p>
     * Used mainly to store and restore filtering.
     */
    @XStreamAlias("datasetProperties")
    private final HashMap<IPropertyID, StorableDatasetPropertyValues> datasetProperties = new HashMap<>();

    /**
     * An empty constructor used for deserialization.
     */
    public StorableDataset() {
    }

    /**
     * Constructs a new storable object by extracting values from a given
     * dataset.
     *
     * @param dataset the dataset to be stored
     * @param context the workspace context used to obtain other storable
     * objects
     */
    public StorableDataset(IDataset<? extends IDataItem_OLD> dataset, SaveContext context) {
        if (dataset != null) {

            clazz = (Class<IDataset<IDataItem_OLD>>) dataset.getClass();

            // Stores the sorting properties.
            dataset.getSortProperties().forEach(property -> {
                sortingProperties.add(PropertyController_OLD.getDefault().getIdentifier(property));
            });

            // Stores the data items.
            dataset.getDataItems().forEach(item -> {
                StorableDataItem sorableItem = getStorableDataItem(item, context);
                items.add(sorableItem);
            });

            // Stores the dataset properties including filters.
            dataset.getDataItemsProperties().forEach(property -> {
                datasetProperties.put(PropertyController_OLD.getDefault().getIdentifier(property),
                        new StorableDatasetPropertyValues(dataset.getDatasetPropertyValues(property)));
            });
        }
    }

    /**
     * TODO JavaDoc
     *
     * @param context the workspace context used to obtain other storable
     * objects
     * @return
     */
    public IDataset<? extends IDataItem_OLD> getDatasetInstance(LoadContext context) {
        try {
            return clazz.newInstance();
        } catch (InstantiationException | IllegalAccessException ex) {
            Exceptions.printStackTrace(ex);
        }
        return null;
    }

    /**
     * TODO JavaDoc
     *
     * @param item
     * @param context the workspace context used to obtain other storable
     * objects
     * @return
     */
    public StorableDataItem getStorableDataItem(IDataItem_OLD item, SaveContext context) {
        return new StorableDataItem((DefaultDataItem_OLD) item);
    }

    /**
     * Restores the stored values back into a given dataset.
     *
     * @param dataset the dataset to be restored
     * @param context the workspace context used to obtain other stored objects
     */
    public void restore(IDataset<? extends IDataItem_OLD> dataset, LoadContext context) {
        // Restores the sorting properties.
        SortedSet<GenericProperty> properties = new TreeSet<>();
        sortingProperties.forEach((propertyID) -> {
            properties.add(PropertyController_OLD.getDefault().getProperty(propertyID));
        });
        dataset.sort(properties);

        List<IDataItem_OLD> restoredItems = new ArrayList<>();
        items.forEach((storedItem) -> {
            IDataItem_OLD restoredItem = storedItem.getDataItemInstance(context);
            storedItem.restore(restoredItem, context);
            restoredItems.add(restoredItem);
        });

        ((IDataset<IDataItem_OLD>) dataset).addDataItems(restoredItems);

        dataset.getDataItemsProperties().forEach(property -> {
            StorableDatasetPropertyValues values = datasetProperties.get(PropertyController_OLD.getDefault().getIdentifier(property));
            if (PropertyController_OLD.getDefault().getIdentifier(property) != SpecialPropertyID.ID) { // TODO solve the loading using hashset
                // Restores the range fiter.
                if (values.rangeFilterMin.isPresent() && values.rangeFilterMax.isPresent()) {
                    dataset.setRangeFilter(property, new Range(values.rangeFilterMin.get(), values.rangeFilterMax.get()));
                    if (values.isRangeFilterInverted) {
                        dataset.invertFilterRange(property);
                    }
                }

                // Restores the categorical filter - invalidate all not loaded values.
                if (values.categoricalFilter.isPresent()) {
                    dataset.getPropertyCategoricalValues(PropertyController_OLD.getDefault().getIdentifier(property), false).forEach(value -> {
                        if (!values.categoricalFilter.get().contains(value)) {
                            dataset.setCategoricalFilter((CategoricalProperty_OLD<IDataItem_OLD>) property, value, false);
                        }
                    });
                }
            }
        });
    }
}
