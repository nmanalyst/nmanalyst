package cz.caver.visualization.newAPI.dataview;

import com.caversoft.core.utilities.CodeUtils;
import cz.caver.visualization.newAPI.data.source.IDataSource;
import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.editable.variables.EditableProperty;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariableEventListener;
import cz.caver.visualization.newAPI.filter.system.ContainsPropertyFilter;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import cz.caver.visualization.newAPI.properties.values.ComposedValue;
import cz.caver.visualization.newAPI.properties.values.PropertyValue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.NonNull;

/**
 * The data view that ensures that all data items in it contains a required (i.e., domain) property. The view also
 * enables to unfold or aggregate the values for {@link ComposedDataItem}s.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class XDataView extends DefaultDataView<IDataItem> implements IEditableVariableEventListener {

    /**
     * The property defining the domain axis.
     */
    protected EditableProperty domain = new EditableProperty(SpecialPropertyID.ID, "Domain Property", this::getDataSource);
//
//==============================================================================
// Constructors
//==============================================================================

    /**
     * Constructs a new {@link XDataView} for the a specified property defining the domain axes.
     *
     * @param domain the property defining the domain axis
     */
    public XDataView(@NonNull IDataSource<IDataItem> source, @NonNull IPropertyID domain) {
        super(source, new ContainsPropertyFilter(domain));

        this.domain.set(domain);
        // Registers listenres to update this view when the property is modified.
        this.domain.registerListener(this);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Unfolds a specified data items along the specified properties.
     *
     * @param properties the list of properties
     */
    protected Set<IDataItem> unfold(Set<IDataItem> data, List<IPropertyID> properties) {
        Set<IDataItem> unfolded = new HashSet<>();

        Map<IPropertyID, ArrayList<PropertyValue>> values = new HashMap<>();
        Map<IPropertyID, Integer> pointers = new HashMap<>();

        Map<ValueCombination, ComposedDataItem> items = new HashMap<>();

        for (IDataItem item : data) {
            //if (testFilters(item)) { // we process only the data items that pass the filters in the first place
            if (item.hasProperties(properties)) {
                // extracts the property values from the data item
                values.clear();
                pointers.clear();
                for (IPropertyID property : properties) {
                    PropertyValue value = item.getPropertyValue(property);
                    if (value instanceof ComposedValue) {
                        CodeUtils.addToMapOfArrayLists(values, property, ((ComposedValue) value).values());
                    } else {
                        CodeUtils.addToMapOfArrayLists(values, property, value);
                    }
                    pointers.put(property, 0);
                }

                // TODO remove after debuging
                for (IPropertyID property : properties) {
                    HashSet<PropertyValue> test = new HashSet<>();
                    test.addAll(values.get(property));
                    if (test.size() != values.get(property).size()) {
                        throw new IllegalStateException("TEST: Some of the values are repeated in the composed value.");
                    }
                }

                boolean done = false;
                while (!done) {
                    // build a key
                    ValueCombination combination = new ValueCombination();
                    for (IPropertyID property : properties) {
                        combination.add(values.get(property).get(pointers.get(property)));
                    }

                    // build the actual composed item if needed
                    if (!items.containsKey(combination)) {
                        ComposedDataItem composed = new ComposedDataItem();
                        for (IPropertyID property : properties) {
                            composed.setPropertyValue(property, values.get(property).get(pointers.get(property)));
                        }
                        unfolded.add(composed);
                        items.put(combination, composed);
                    }
                    items.get(combination).compose(item);

                    int prop = 0;
                    boolean increased = false;
                    while (!increased) {
                        IPropertyID property = properties.get(prop);
                        if (pointers.get(property) + 1 == values.get(property).size()) {
                            pointers.put(property, 0);
                            prop++;
                        } else {
                            pointers.put(property, pointers.get(property) + 1);
                            break;
                        }
                        if (prop == properties.size()) {
                            done = true;
                            break;
                        }
                    }

                }
            }
        }
        return unfolded;
    }

//==============================================================================
// IEditableVariableEventListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the data view will be updated including setting a new property filter.
     */
    @Override
    public void onVariableValueChanged(IEditableVariable<?> variable) {
        if (variable == domain) {
            removeSystemFilters(false);
            addFilter(new ContainsPropertyFilter(domain.get()));
            //updateFromSource(); // updateFromSource is alrady called from addFilter method
        }
    }

//==============================================================================
// DefaultDataView
//==============================================================================
    private class ValueCombination extends ArrayList<PropertyValue> {

    }

    /**
     * {@inheritDoc}
     * <p>
     * The method unfolds the data items if necessary.
     */
    @Override
    protected Set<IDataItem> preprocess() {
        // Defines a set of properties for unfolding.
        List<IPropertyID> properties = new ArrayList<>();
        properties.add(domain.get());

        // Unfolds the data.
        Set<IDataItem> result = unfold(super.preprocess(), properties);

        return result;
    }

//==============================================================================
// Getters & Setters
//==============================================================================    
    /**
     * Returns a property defining the domain axis.
     *
     * @return the domain property
     */
    public IPropertyID getDomainProperty() {
        return domain.get();
    }

    /**
     * Returns an instance of the editable property defining the domain axis.
     *
     * @return the editable domain property
     */
    public EditableProperty getEditableDomainProperty() {
        return domain;
    }

    /**
     * Sets a new property defining the domain axis.
     *
     * @param property the property to be set
     */
    public void setDomainProperty(@NonNull IPropertyID property) {
        domain.set(property); // the view will be updated automatically
    }
}
