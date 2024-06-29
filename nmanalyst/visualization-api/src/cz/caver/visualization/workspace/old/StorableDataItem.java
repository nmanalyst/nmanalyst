package cz.caver.visualization.workspace.old;

import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.annotation.WorkspaceType;
import java.util.HashMap;
import java.util.Map;
import org.openide.util.Exceptions;
import cz.caver.visualization.properties.PropertyController_OLD;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.visualization.properties.IPropertyID;

/**
 * The storable counterpart of a {@link IDataItem_OLD}.
 *
 * <p>
 * Versions:
 * <ul>
 * <li>
 * In 2.1. The class was made templateable - I am not yet decided this is the
 * best. Currently removed again.
 * </li>
 * </ul>
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@WorkspaceType(uuid = "a1914ddd-f232-4fbd-8469-e094a8151a05",
        fieldOrder = {"clazz", "quantitativePropertyIDs", "categoricalPropertyIDs", "visible", "selected"})
public class StorableDataItem {

    /**
     * The class of the corresponding dataset stored in this storable object.
     * TODO fix the template type.
     */
    @XStreamAlias("clazz")
    protected Class<IDataItem_OLD> clazz;
    /**
     * The set of quantitative properties describing the stored data item.
     */
    @XStreamAlias("quantitativePropertyIDs")
    private final Map<IPropertyID, Double> quantitativePropertyIDs = new HashMap<>();
    /**
     * The set of categorical properties describing the stored data item.
     */
    @XStreamAlias("categoricalPropertyIDs")
    private final Map<IPropertyID, String> categoricalPropertyIDs = new HashMap<>();
    /**
     * The flag that controls whether or not the stored data item was visible.
     */
    @XStreamAlias("visible")
    private boolean visible;
    /**
     * The flag that controls whether or not the stored data item was selected.
     */
    @XStreamAlias("selected")
    private boolean selected;

    /**
     * An empty constructor used for deserialization.
     */
    public StorableDataItem() {
    }

    /**
     * TODO JavaDoc
     *
     * @param context the workspace context
     * @return
     */
    public IDataItem_OLD getDataItemInstance(LoadContext context) {
        try {
            return clazz.newInstance();
        } catch (InstantiationException | IllegalAccessException ex) {
            Exceptions.printStackTrace(ex);
        } catch (Exception ext) {
            Exceptions.printStackTrace(ext);
        }
        return null;
    }

    /**
     * Constructs a new storable object by extracting values from a given data
     * item.
     *
     * @param item the data item to be converted into this storable object
     */
    public StorableDataItem(IDataItem_OLD item) {
        visible = item.isVisible();
        selected = item.isSelected();

        clazz = (Class<IDataItem_OLD>) item.getClass();

        // stores the cached properties
        item.getQuantitativeProperties().forEach((property) -> {
            quantitativePropertyIDs.put(PropertyController_OLD.getDefault().getIdentifier(property), item.getCachedProperty(property));
        });
        item.getCategoricalProperties().forEach((property) -> {
            categoricalPropertyIDs.put(PropertyController_OLD.getDefault().getIdentifier(property), item.getCachedProperty(property));
        });
    }

    /**
     * Restores the stored values back into a given data item.
     *
     * @param <T> the type of data item that will be restored
     * @param item the item to be restored from this storable object
     * @param context the workspace context used to obtain other stored objects
     */
    public <T extends IDataItem_OLD> void restore(T item, LoadContext context) {
        item.setVisibility(visible);
        item.setSelection(selected);

        // respores the cached properties
        quantitativePropertyIDs.keySet().stream().forEach(propertyID -> {
            item.setCachedProperty(PropertyController_OLD.getDefault().getQuantitativeProperty(propertyID), quantitativePropertyIDs.get(propertyID));
        });
        categoricalPropertyIDs.keySet().stream().forEach(propertyID -> {
            item.setCachedProperty(PropertyController_OLD.getDefault().getCategoricalProperty(propertyID), categoricalPropertyIDs.get(propertyID));
        });
    }

    /**
     * Returns an array containing properties that define the stored data item.
     *
     * @return the array with property IDs that define the stored data item
     */
    public IPropertyID[] getPropertyIDs() {
        IPropertyID[] propertyIDs = new IPropertyID[quantitativePropertyIDs.size() + categoricalPropertyIDs.size()];

        int index = 0;
        for (IPropertyID propertyID : quantitativePropertyIDs.keySet()) {
            propertyIDs[index] = propertyID;
            index++;
        }
        for (IPropertyID propertyID : categoricalPropertyIDs.keySet()) {
            propertyIDs[index] = propertyID;
            index++;
        }
        return propertyIDs;
    }
}
