package cz.caver.visualization.newAPI.dataview;

import cz.caver.visualization.newAPI.data.source.IDataSource;
import cz.caver.visualization.newAPI.dataitem.ComposedDataItem;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import cz.caver.visualization.newAPI.editable.variables.EditableProperty;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariableEventListener;
import cz.caver.visualization.newAPI.filter.system.ContainsPropertyFilter;
import cz.caver.visualization.newAPI.properties.IPropertyID;
import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
import lombok.NonNull;

/**
 * The data view that ensures that all data items in it contains a required (i.e., domain) property. The view also
 * enables to unfold or aggregate the values for {@link ComposedDataItem}s.
 *
 * @param <T> the type of data items stored in this data view
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class XDataView<T extends IDataItem> extends DefaultDataView<T> implements IEditableVariableEventListener {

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
     * @param clazz  the required class of data items
     */
    public XDataView(@NonNull IDataSource<IDataItem> source, @NonNull IPropertyID domain, Class<T> clazz) {
        super(source, new ContainsPropertyFilter(domain), clazz);

        this.domain.set(domain);
        // Registers listenres to update this view when the property is modified.
        this.domain.registerListener(this);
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
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The method unfolds the data items if necessary.
//     */
//    @Override
//    protected Set<T> preprocess() {
////        // Defines a set of properties for unfolding.
////        List<IPropertyID> properties = new ArrayList<>();
////        properties.add(domain.get());
////
////        // Unfolds the data.
////        Set<IDataItem> result = unfold(super.preprocess(), properties);
//
//        return super.preprocess();
//    }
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
