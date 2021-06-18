package cz.visitlab.visualization.editable.variables;

//package cz.caver.visualization.newAPI.editable.variables;
//
//import cz.caver.visualization.newAPI.data.IDataContainer;
//import cz.caver.visualization.newAPI.dataitem.IDataItem;
//import cz.caver.visualization.newAPI.properties.IPropertyID;
//import java.util.ArrayList;
//import java.util.List;
//import java.util.function.Supplier;
//import lombok.NonNull;
//
///**
// * The editable variable that encapsulates multiple values relevant for the axes.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class EditableAxisSettings extends AbstractEditableCollection<Object> {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The data view supplier.
//     */
//    protected Supplier<IDataContainer<IDataItem>> view;
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link ExposableIntegerVariable} with a custom name that represents axis settings.
//     *
//     * @param property the property represented by the axis
//     * @param name     the variable name
//     * @param supplier the data view supplier
//     * @param discrete if {@code true} the axis will be considered as discrete; if {@code false}he axis will be
//     *                 considered as continuous
//     */
//    public EditableAxisSettings(
//            @NonNull IPropertyID property,
//            @NonNull String name,
//            @NonNull Supplier<IDataContainer<IDataItem>> supplier,
//            boolean discrete) {
//        this(property, name, supplier, property, discrete);
//    }
//
//    /**
//     * Constructs a new {@link ExposableIntegerVariable} with a custom name that represents axis settings.
//     *
//     * @param property the property represented by the axis
//     * @param name     the variable name
//     * @param supplier the data view supplier
//     * @param sortBy   the property that will be used to sort the axis
//     * @param discrete if {@code true} the axis will be considered as discrete; if {@code false}he axis will be
//     *                 considered as continuous
//     */
//    public EditableAxisSettings(
//            @NonNull IPropertyID property,
//            @NonNull String name,
//            @NonNull Supplier<IDataContainer<IDataItem>> supplier,
//            @NonNull IPropertyID sortBy,
//            boolean discrete) {
//        super(new ArrayList<>(), name);
//        this.view = supplier;
//
//        List<Object> list = new ArrayList<>();
//        list.add(property); // main axis property
//        list.add(discrete); // discrete flag
//        list.add(sortBy);   // sort by property
//        list.add(false);   // aggregate flag 
//        set(list);
//    }
//
////==============================================================================
//// AbstractEditableCollection
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The method manually generates the variables.
//     */
//    @Override
//    protected IEditableVariable<Object> generateEditableVariable(@NonNull Object value, @NonNull String name, int index) {
//        switch (index) {
//            case 1: // the indices start from 1
//                return new EditableProperty((IPropertyID) value, "Property", view);
//            case 2:
//                return new EditableBoolean((boolean) value, "Discrete");
//            case 3:
//                return new EditableProperty((IPropertyID) value, "Sort By", view, true);
//            case 4:
//                return new EditableBoolean((boolean) value, "Aggregate");
//        }
//        throw new IllegalStateException("The additional property values are not supported.");
//    }
////==============================================================================
//// Getters & Setters
////==============================================================================
//    /**
//     * Returns the property represented by the axis.
//     *
//     * @return the property represented by the axis
//     */
//    public IPropertyID getProperty() {
//        List<Object> list = (List<Object>) this.get();
//        return (IPropertyID) list.get(0);
//    }
//
//    /**
//     * Sets a new property represented by the axis.
//     *
//     * @param property the property to be set
//     */
//    public void setProperty(IPropertyID property) {
//        List<Object> list = new ArrayList<>(this.get());
//        list.set(0, property);
//        set(list);
//    }
//
//    /**
//     * Returns flag determining if the axis should be considered as discrete or continuous.
//     *
//     * @return {@code true} if the axis is supposed to be discrete; {@code false} if the axis is supposed to be
//     *         continuous
//     */
//    public boolean isDiscrete() {
//        List<Object> list = (List<Object>) this.get();
//        return (boolean) list.get(1);
//    }
//
//    /**
//     * Sets a new value for the discrete flag.
//     *
//     * @param discrete the new value for discrete flag
//     */
//    public void setDiscrete(boolean discrete) {
//        List<Object> list = new ArrayList<>(this.get());
//        list.set(1, discrete);
//        set(list);
//    }
//
//    /**
//     * Returns the property used to sort the axis.
//     *
//     * @return the property used to sort the axis
//     */
//    public IPropertyID getSortByProperty() {
//        List<Object> list = (List<Object>) this.get();
//        return (IPropertyID) list.get(2);
//    }
//
//    /**
//     * Sets a new property that will be used to sort the axis.
//     *
//     * @param property the property to be set
//     */
//    public void setSortByProperty(IPropertyID property) {
//        List<Object> list = new ArrayList<>(this.get());
//        list.set(2, property);
//        set(list);
//    }
//
//    /**
//     * Returns flag determining if the axis should be aggregated.
//     *
//     * @return {@code true} if the axis is supposed to be aggregated; {@code false} otherwise
//     */
//    public boolean isAggregated() {
//        List<Object> list = (List<Object>) this.get();
//        return (boolean) list.get(3);
//    }
//
//    /**
//     * Sets a new value for the aggregate flag.
//     *
//     * @param aggregate the new value for discrete flag
//     */
//    public void setAggregated(boolean aggregate) {
//        List<Object> list = new ArrayList<>(this.get());
//        list.set(3, aggregate);
//        set(list);
//    }
//
//}
