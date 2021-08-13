package cz.visitlab.visualization.deprecated;

//package cz.visitlab.visualization.chart;
//
//import cz.visitlab.visualization.dataitem.ComposedDataItem;
//import cz.visitlab.visualization.dataitem.IDataItem;
//import cz.visitlab.visualization.editable.variables.EditableProperty;
//import cz.visitlab.visualization.editable.variables.IEditableVariable;
//import cz.visitlab.visualization.editable.variables.IEditableVariableEventListener;
//import cz.visitlab.visualization.filter.system.ContainsPropertyFilter;
//import cz.visitlab.visualization.properties.IPropertyID;
//import cz.visitlab.visualization.properties.SpecialPropertyID;
//import lombok.NonNull;
//import cz.visitlab.visualization.data.source.IDataSource;
//import cz.visitlab.visualization.dataview.DefaultDataView;
//
///**
// * The data view that ensures that all data items in it contains a required (i.e., domain) property. The view also
// * enables to unfold or aggregate the values for {@link ComposedDataItem}s.
// *
// * @param <T> the type of data items stored in this data view
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class XDataView<T extends IDataItem> extends DefaultDataView<T> implements IEditableVariableEventListener {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The property defining the domain axis.
//     */
//    protected EditableProperty domain = new EditableProperty(SpecialPropertyID.ID, "Domain Property", this.getDataSource()::getDataItemsProperties);
//    /**
//     * The filter ensuring that ensures that all data items in the view contains a required properties.
//     */
//    protected ContainsPropertyFilter requiredPropertyFilter;
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link XDataView} for the a specified property defining the domain axes.
//     *
//     * @param source the data source from which this data view will be generated
//     * @param domain the property defining the domain axis
//     * @param clazz  the required class of data items
//     */
//    public XDataView(@NonNull IDataSource<IDataItem> source, @NonNull IPropertyID domain, @NonNull Class<T> clazz) {
//        super(source, clazz);
//
//        // Sets the domain property and registers listeners to update this view when the property is modified.
//        this.domain.set(domain);
//        this.domain.registerListener(this);
//
//        // Creates and registers the required property filter.
//        requiredPropertyFilter = new ContainsPropertyFilter(domain);
//        addFilter(requiredPropertyFilter);
//    }
//
////==============================================================================
//// IEditableVariableEventListener
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * When invoked the {@link #requiredPropertyFilter} will be updated.
//     */
//    @Override
//    public void onVariableValueChanged(IEditableVariable<?> variable) {
//        if (variable == domain) {
//            requiredPropertyFilter.setProperty(domain.get());
//            updateFromSource();
//        }
//    }
//
////==============================================================================
//// Getters & Setters
////==============================================================================    
//    /**
//     * Returns a property defining the domain axis.
//     *
//     * @return the domain property
//     */
//    public IPropertyID getDomainProperty() {
//        return domain.get();
//    }
//
//    /**
//     * Returns an instance of the editable property defining the domain axis.
//     *
//     * @return the editable domain property
//     */
//    public EditableProperty getEditableDomainProperty() {
//        return domain;
//    }
//
//    /**
//     * Sets a new property defining the domain axis.
//     *
//     * @param property the property to set
//     */
//    public void setDomainProperty(@NonNull IPropertyID property) {
//        domain.set(property); // the view will be updated automatically
//    }
//}
