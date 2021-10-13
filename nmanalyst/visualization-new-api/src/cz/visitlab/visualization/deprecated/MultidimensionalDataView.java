package cz.visitlab.visualization.deprecated;

//package cz.visitlab.visualization.chart;
//
//import cz.visitlab.visualization.dataitem.IDataItem;
//import cz.visitlab.visualization.editable.variables.EditableProperty;
//import cz.visitlab.visualization.editable.variables.IEditableVariable;
//import cz.visitlab.visualization.editable.variables.IEditableVariableEventListener;
//import cz.visitlab.visualization.properties.IPropertyID;
//import lombok.NonNull;
//import cz.visitlab.visualization.data.source.IDataSource;
//import cz.visitlab.visualization.dataview.DefaultDataView;
//import cz.visitlab.visualization.filter.system.ContainsPropertyFilter;
//import java.util.Collection;
//import java.util.HashSet;
//
///**
// * The data view that ensures that all data items in it contains all defined properties.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class MultidimensionalDataView extends DefaultDataView<IDataItem> implements IEditableVariableEventListener {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The list of editable properties describing all dimensions required by this view.
//     */
//    protected final HashSet<EditableProperty> properties = new HashSet<>();
//    /**
//     * The filter ensuring that all data items in the view contains all required properties.
//     */
//    protected final ContainsPropertyFilter requiredPropertyFilter;
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link MultidimensionalDataView} for specified properties defining a multidimensional view on
//     * the data.
//     *
//     * @param source     the data source from which this data view will be generated
//     * @param properties the properties defining the individual dimensions
//     */
//    public MultidimensionalDataView(@NonNull IDataSource<IDataItem> source, @NonNull Collection<IPropertyID> properties) {
//        super(source, IDataItem.class);
//
//        int index = 0;
//        for (IPropertyID property : properties) {
//            EditableProperty editable = new EditableProperty(property, "Property #" + (++index), this.getDataSource()::getDataItemsProperties);
//            editable.registerListener(this);
//            this.properties.add(editable);
//        }
//
//        requiredPropertyFilter = new ContainsPropertyFilter(properties);
//    }
//
////==============================================================================
//// IEditableVariableEventListener
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked the data view will be updated including setting a new property filters.
//     */
//    @Override
//    public void onVariableValueChanged(IEditableVariable<?> variable) {
//        if (properties.contains(variable)) {
//            HashSet<IPropertyID> filter = new HashSet<>();
//            for (EditableProperty property : properties) {
//                filter.add(property.get());
//            }
//            requiredPropertyFilter.setProperties(filter);
//            updateFromSource();
//        }
//    }
//}
