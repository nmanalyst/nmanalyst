package cz.visitlab.visualization.deprecated;

//package cz.visitlab.visualization.chart;
//
//import cz.visitlab.visualization.dataitem.ComposedDataItem;
//import cz.visitlab.visualization.dataitem.IDataItem;
//import cz.visitlab.visualization.editable.variables.EditableProperty;
//import cz.visitlab.visualization.editable.variables.IEditableVariable;
//import cz.visitlab.visualization.editable.variables.IEditableVariableEventListener;
//import cz.visitlab.visualization.properties.IPropertyID;
//import cz.visitlab.visualization.properties.SpecialPropertyID;
//import lombok.NonNull;
//import cz.visitlab.visualization.data.source.IDataSource;
//import java.util.Arrays;
//import java.util.HashSet;
//import java.util.Set;
//
///**
// * The data view that can be used for any {@link XYRenderer}. This view ensures that all data items in it contains both
// * domain and range properties. The view also enables to unfold or aggregated the values for {@link ComposedDataItem}s.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class XYDataView extends XDataView<IDataItem> implements IEditableVariableEventListener {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The property defining the range axis.
//     */
//    protected EditableProperty range = new EditableProperty(SpecialPropertyID.ID, "Range Property", this.getDataSource()::getDataItemsProperties);
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link XYDataView} with default domain and range properties using {@link SpecialPropertyID.ID}.
//     *
//     * @param source the data source from which this data view will be generated
//     */
//    public XYDataView(@NonNull IDataSource<IDataItem> source) {
//        this(source, SpecialPropertyID.ID, SpecialPropertyID.ID);
//    }
//
//    /**
//     * Constructs a new {@link XYDataView} for the two specified properties defining the domain and range axes.
//     *
//     * @param source the data source from which this data view will be generated
//     * @param domain the property defining the domain axis
//     * @param range  the property defining the range axis
//     */
//    public XYDataView(@NonNull IDataSource<IDataItem> source, @NonNull IPropertyID domain, @NonNull IPropertyID range) {
//        super(source, domain, IDataItem.class);
//
//        this.range.set(range);
//        this.requiredPropertyFilter.addProperty(range);
//
//        // Registers listeners to update this view when the variable is modified.
//        // TODO consider using expose API
//        this.range.registerListener(this);
//
//        updateFromSource();
//    }
//
////==============================================================================
//// IEditableVariableEventListener
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked the data view will be updated including setting a new property filter.
//     */
//    @Override
//    public void onVariableValueChanged(IEditableVariable<?> variable) {
//        if (variable == range || variable == domain) {
//            requiredPropertyFilter.setProperties(Arrays.asList(range.get(), domain.get()));
//            updateFromSource();
//        }
//    }
//
////==============================================================================
//// DefaultDataView
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The method unfolds the data items if necessary.
//     */
//    @Override
//    protected Set<IDataItem> preprocess(Set<IDataItem> data) {
//        if (domain == null || range == null) {
//            return data;
//        }
//        Set<IPropertyID> properties = new HashSet<>();
//        properties.add(domain.get());
//        properties.add(range.get());
//
//        return unfold(data, properties);
//    }
//
////==============================================================================
//// Getters & Setters
////==============================================================================
//    /**
//     * Returns an instance of the editable property defining the range axis.
//     *
//     * @return the domain property
//     */
//    public EditableProperty getEditableRangeProperty() {
//        return range;
//    }
//
//    /**
//     * Sets a new property defining the range axis.
//     *
//     * @param property the property to be set
//     */
//    public void setRangeProperty(@NonNull IPropertyID property) {
//        range.set(property); // the view will be updated automatically
//    }
//}
