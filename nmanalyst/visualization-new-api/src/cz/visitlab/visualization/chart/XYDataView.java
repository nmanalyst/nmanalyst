package cz.visitlab.visualization.chart;

import cz.visitlab.visualization.dataitem.ComposedDataItem;
import cz.visitlab.visualization.dataitem.IDataItem;
import cz.visitlab.visualization.dataview.XDataView;
import cz.visitlab.visualization.editable.variables.EditableProperty;
import cz.visitlab.visualization.editable.variables.IEditableVariable;
import cz.visitlab.visualization.editable.variables.IEditableVariableEventListener;
import cz.visitlab.visualization.properties.IPropertyID;
import cz.visitlab.visualization.properties.SpecialPropertyID;
import lombok.NonNull;
import cz.visitlab.visualization.data.source.IDataSource;
import java.util.Arrays;

/**
 * The data view that can be used for any {@link XYRenderer}. This view ensures that all data items in it contains both
 * domain and range properties. The view also enables to unfold or aggregated the values for {@link ComposedDataItem}s.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class XYDataView extends XDataView<IDataItem> implements IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The property defining the range axis.
     */
    protected EditableProperty range = new EditableProperty(SpecialPropertyID.ID, "Range Property", this.getDataSource()::getDataItemsProperties);

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link XYDataView} using SpecialPropertyID.ID as property defining both domain and range axes.
     *
     * @param source the data source from which this data view will be generated
     */
    public XYDataView(@NonNull IDataSource<IDataItem> source) {
        this(source, SpecialPropertyID.ID, SpecialPropertyID.ID);
    }

    /**
     * Constructs a new {@link XYDataView} for the two specified properties defining the domain and range axes.
     *
     * @param source the data source from which this data view will be generated
     * @param domain the property defining the domain axis
     * @param range  the property defining the range axis
     */
    public XYDataView(@NonNull IDataSource<IDataItem> source, @NonNull IPropertyID domain, @NonNull IPropertyID range) {
        super(source, domain, IDataItem.class);

        this.range.set(range);
        this.requiredPropertyFilter.addProperty(range);

        // Registers listenres to update this view when the variable is modified.
        // TODO consider using expose API
        this.range.registerListener(this);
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
        if (variable == range || variable == domain) {
            requiredPropertyFilter.setProperties(Arrays.asList(range.get(), domain.get()));
            updateFromSource();
        }
    }

//==============================================================================
// DefaultDataView
//==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The method unfolds the data items if necessary.
//     */
//    @Override
//    protected Set<IDataItem> preprocess() {
//        Set<IDataItem> data = super.preprocess();
//        Set<IDataItem> unfolded = new HashSet<>();
//
//        Set<PropertyValue> unfoldedDomainValues = new HashSet<>();
//        Set<PropertyValue> unfoldedRangeValues = new HashSet<>();
//        Map<PropertyValue, Map<PropertyValue, ComposedDataItem>> items = new HashMap<>();
//
//        for (IDataItem item : data) {
//            if (item.hasProperty(domain.get()) && item.hasProperty(range.get())) { // take out the items that do not posses the required properties
//
//                PropertyValue domainValue = item.getPropertyValue(domain.get());
//                PropertyValue rangeValue = item.getPropertyValue(range.get());
//
//                unfoldedDomainValues.clear();
//                unfoldedRangeValues.clear();
//
//                if (domainValue instanceof ComposedValue) {
//                    unfoldedDomainValues.addAll(((ComposedValue) domainValue).values());
//                } else {
//                    unfoldedDomainValues.add(domainValue);
//                }
//                if (rangeValue instanceof ComposedValue) {
//                    unfoldedRangeValues.addAll(((ComposedValue) rangeValue).values());
//                } else {
//                    unfoldedRangeValues.add(rangeValue);
//                }
//
//                for (PropertyValue unfoldedDomainValue : unfoldedDomainValues) {
//                    for (PropertyValue unfoldedRangeValue : unfoldedRangeValues) {
//                        if (!items.containsKey(unfoldedDomainValue) || !items.get(unfoldedDomainValue).containsKey(unfoldedRangeValue)) {
//                            ComposedDataItem combination = new ComposedDataItem();
//                            combination.setPropertyValue(domain.get(), unfoldedDomainValue);
//                            combination.setPropertyValue(range.get(), unfoldedRangeValue);
//
//                            unfolded.add(combination);
//                            CodeUtils.putToMapOfHashMaps(items, unfoldedDomainValue, unfoldedRangeValue, combination);
//                        }
//                        items.get(unfoldedDomainValue).get(unfoldedRangeValue).compose(item);
//                    }
//                }
//            }
//        }
//
//        /*for (IDataItem item : data) {
//            if (item.hasProperty(domain.get()) && item.hasProperty(range.get())) { // take out the items that do not posses the required properties
//
//                List<IPropertyID> properties = new ArrayList<>();
//                if (item instanceof ComposedDataItem) {
//                    // Checks if the data has to be unfold along the domain property.
//                    if (item.getPropertyValue(domain.get()) instanceof ComposedValue) {
//                        properties.add(domain.get());
//                    }
//                    if (domain.get() != range.get()) {
//                        // Checks if the data has to be unfold along the range property.
//                        if (item.getPropertyValue(range.get()) instanceof ComposedValue) {
//                            properties.add(range.get());
//                        }
//                    }
//
//                    if (!properties.isEmpty()) {
//                        // Initiliazes all required values before computing all possible combinations.
//                        Map<IPropertyID, Integer> pointers = new HashMap<>(); // current combination pointers
//                        Map<IPropertyID, List<PropertyValue>> values = new HashMap<>();
//                        for (IPropertyID property : properties) {
//                            pointers.put(property, 0);
//                            values.put(property, new ArrayList<>());
//                            values.get(property).addAll(((ComposedValue) item.getPropertyValue(property)).values());
//                        }
//
//                        boolean done = false;
//                        while (!done) {
//                            ComposedDataItem combination = new ComposedDataItem();
//                            combination.compose(item);
//                            for (IPropertyID property : properties) {
//                                combination.setPropertyValue(property, values.get(property).get(pointers.get(property)));
//                            }
//
//                            int prop = 0;
//                            boolean increased = false;
//                            while (!increased) {
//                                IPropertyID property = properties.get(prop);
//                                if (pointers.get(property) + 1 == values.get(property).size()) {
//                                    pointers.put(property, 0);
//                                    prop++;
//                                } else {
//                                    pointers.put(property, pointers.get(property) + 1);
//                                    break;
//                                }
//                                if (prop == properties.size()) {
//                                    done = true;
//                                    break;
//                                }
//                            }
//                            unfolded.add(combination);
//                        }
//                    } else {
//                        unfolded.add(item);
//                    }
//                } else {
//                    unfolded.add(item);
//                }
//
//            }
//        }*/
//        return unfolded;
//    }
//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns an instance of the editable property defining the range axis.
     *
     * @return the domain property
     */
    public EditableProperty getEditableRangeProperty() {
        return range;
    }

    /**
     * Sets a new property defining the range axis.
     *
     * @param property the property to be set
     */
    public void setRangeProperty(@NonNull IPropertyID property) {
        range.set(property); // the view will be updated automatically
    }

//    /**
//     * Returns an editable property defining the domain axis.
//     *
//     * @return the domain axis variable
//     */
//    public EditableProperty getEditableDomainProperty() {
//        return domain;
//    }
//
//    /**
//     * Returns an editable property defining the range axis.
//     *
//     * @return the range axis variable
//     */
//    public EditableProperty getEditableRangeProperty() {
//        return range;
//    }
}
