package cz.caver.visualization.newAPI.renderer.axis;

import cz.caver.visualization.newAPI.data.source.IDataSource;
import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.dataview.DefaultDataView;
import cz.caver.visualization.newAPI.editable.variables.EditableProperty;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariableEventListener;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import cz.caver.visualization.newAPI.properties.values.ComposedValue;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import java.util.HashSet;
import java.util.Set;
import lombok.NonNull;

/**
 * The data view that can be used for any {@link AxisRenderer}. This view ensures that all data items in it contains the
 * linked property. The view also enables to unfold or aggregated the values for {@link ComposedDataItem}s.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AxisView extends DefaultDataView<IDataItem> implements IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property associated with this axis view.
     */
    protected EditableProperty property = new EditableProperty(SpecialPropertyID.ID, "Axis Property", this::getDataSource);

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AxisView} for a specified data source.
     *
     * @param source   the data source from which this data view will be generated
     * @param property the property associated with the data view
     */
    public AxisView(@NonNull IDataSource<IDataItem> source, @NonNull IPropertyID property) {
        super(source, IDataItem.class);
        this.property.set(property);
        this.property.registerListener(this);
    }

//==============================================================================
// DefaultDataView
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * This implementation aggregates all data items from the source container based on the property lined with this
     * view. The data items that do not posses the property are ignored.
     */
    /*@Override
    protected void updateFromSource() {
        super.updateFromSource();
        this.setNotify(false);
        this.clear();

        if (property != null && source.contains(property.get())) {
            for (PropertyValue value : source.getUniqueValues(property.get())) {
                AggregatedDataItem composed = new AggregatedDataItem();
                boolean used = false;
                for (IDataItem item : source.get(property.get(), value)) {
                    if (testFilters(item)) {
                        composed.exposeProperties(item);
                        used = true;
                    }
                }
                if (used) {
                    add(composed);
                }
            }
        }
        this.setNotify(true);
        fireDataContainerModified(this, data, data); // TODO the items
    }*/
    /**
     * {@inheritDoc}
     * <p>
     * The method unfolds the data items based on the property lined with this view. The data items that do not posses
     * the property are ignored.
     */
    /*@Override
    protected Set<IDataItem> preprocess() {
        Set<IDataItem> data = super.getDataSource().getUnsorted();
        Set<IDataItem> unfolded = new HashSet<>();

        for (IDataItem item : data) {
            if (item.hasProperty(property.get())) { // take out the items that do not posses the required property
                PropertyValue value = item.getPropertyValue(property.get());
                if (value instanceof ComposedValue) {
                    for (PropertyValue single : ((ComposedValue) value).values()) {
                        ComposedDataItem combination = new ComposedDataItem();
                        combination.compose(item);
                        combination.setPropertyValue(property.get(), single);
                        unfolded.add(combination);
                    }
                } else {
                    unfolded.add(item);
                }
            }
        }
        return unfolded;
    }*/

//==============================================================================
// IEditableVariableEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the data view will be updated including setting a new system filters.
     */
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
//        // Removes existing property fitler and replaces it with a new one.
//        if (variable == property) {
//            removeSystemFilters(false);
//            addFilter(new ContainsPropertyFilter(property.get()));
//        // This is already called from addFilter() method.
//        //updateFromSource();
//        }
        updateFromSource();
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns a property defining the axis.
     *
     * @return the property
     */
    public IPropertyID getProperty() {
        return property.get();
    }

    /**
     * Returns an instance of the editable property defining the axis.
     *
     * @return the editable property
     */
    public EditableProperty getEditableProperty() {
        return property;
    }

    /**
     * Sets a new property defining the axis.
     *
     * @param property the property to be set
     */
    public void setProperty(@NonNull IPropertyID property) {
        this.property.set(property); // the view will be updated automatically
    }
}
