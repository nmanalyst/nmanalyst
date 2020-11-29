package cz.visitlab.visualization.dataitem;

//package cz.caver.visualization.newAPI.dataitem;
//
//import com.caversoft.core.utilities.CodeUtils;
//import cz.caver.visualization.newAPI.properties.IPropertyID;
//import cz.caver.visualization.newAPI.properties.PropertyController;
//import cz.caver.visualization.newAPI.properties.ScalarProperty;
//import cz.caver.visualization.newAPI.properties.SpecialPropertyID;
//import cz.caver.visualization.newAPI.properties.values.PropertyValue;
//import cz.caver.visualization.newAPI.properties.values.ScalarValue;
//import java.util.Collection;
//import java.util.Collections;
//import java.util.HashMap;
//import java.util.HashSet;
//import java.util.Set;
//import lombok.NonNull;
//
///**
// * The data item that can be composed of other data items.
// *
// * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
// */
//public class AggregatedDataItem extends DefaultDataItem {
//
////==============================================================================
//// Variables
////==============================================================================
//    /**
//     * The set of properties exposed to this item from other data items. The attribute is initialized in
//     * {@link #setPropertyValue}.
//     */
//    protected HashMap<IPropertyID, HashSet<IDataItem>> sources;
//    /**
//     * The cached set of property values that were aggregated from other data items. Note that this map may not contains
//     * values for all properties as it is filled on-the-fly when the value is requested for the first time.
//     */
//    protected final HashMap<IPropertyID, PropertyValue> aggregated = new HashMap<>();
//    /**
//     * The cached set of all properties (both standard and exposed) forming this item. The attribute is initialized in
//     * {@link #setPropertyValue}.
//     */
//    Set<IPropertyID> properties;
//
////==============================================================================
//// Constructors
////==============================================================================
//    /**
//     * Constructs a new {@link AggregatedDataItem}.
//     *
//     */
//    public AggregatedDataItem() {
//        super();
//    }
//
////==============================================================================
//// Methods
////==============================================================================    
//    /**
//     * Updates the cached set of properties forming this data item.
//     */
//    private void updateCachedProperties() {
//        properties.clear();
//        properties.addAll(propertyValues.keySet()); // standard properties
//        properties.addAll(sources.keySet());        // exposed properties      
//    }
//
//    /**
//     * Exposes properties and their values to this item from another one while ignoring specified properties.
//     *
//     * @param item   the data item which properties should be exposed
//     * @param ignore the array of properties to ignore
//     */
//    public void exposeProperties(@NonNull IDataItem item, IPropertyID... ignore) {
//        Set<IPropertyID> set = new HashSet<>();
//        Collections.addAll(set, ignore);
//        exposeProperties(item, set);
//    }
//
//    /**
//     * Exposes properties and their values to this item from another one while ignoring specified properties.
//     *
//     * @param item   the data item which properties should be exposed
//     * @param ignore the collection of properties to ignore
//     */
//    public void exposeProperties(@NonNull IDataItem item, Collection<IPropertyID> ignore) {
//        for (IPropertyID property : item.getProperties()) {
//            if (!(property instanceof SpecialPropertyID) && !ignore.contains(property)) { // do not expose special or the ignored properties
//                CodeUtils.addToMapOfCollections(sources, property, item, HashSet.class);
//            }
//        }
//        // As the list of sources changed we need to clear the cached data.
//        aggregated.clear();
//        updateCachedProperties();
//        updateHashCode();
//    }
//
//    /**
//     * Tests if a property is exposed from another data item. A property is considered to be exposed if there is some
//     * defined source for this property but at the same time the property was not explicitly set in this item.
//     *
//     * @param property the property to test
//     *
//     * @return {@code true} if the property was exposed to this data item from a different item
//     */
//    public boolean isPropertyExposed(@NonNull IPropertyID property) {
//        return sources.containsKey(property) && !propertyValues.containsKey(property);
//    }
//
//    /**
//     * Tests if a property is exposed and has one and only one source. The method returns {@code false} if the property
//     * is not exposed.
//     *
//     * @param property the property to test
//     *
//     * @return {@code true} if the property has one and only one source; {@code false} otherwise
//     */
//    public boolean isPropetyExposedWithSingleSource(@NonNull IPropertyID property) {
//        if (isPropertyExposed(property) && sources.get(property).size() == 1) {
//            IDataItem source = sources.get(property).iterator().next();
//
//            // we need to check if the property was not exposed with multiple sources lower in the hierarchy
//            if (source instanceof AggregatedDataItem) {
//                AggregatedDataItem composed = ((AggregatedDataItem) source);
//                if (composed.isPropertyExposed(property) && !composed.isPropetyExposedWithSingleSource(property)) {
//                    return false;
//                }
//            }
//        }
//        return false;
//    }
//
//    /**
//     * Tests if all source data items has the same value for the specified property. The method returns {@code false} if
//     * the property is not exposed.
//     *
//     * @param property the property to test
//     *
//     * @return {@code true} if all source data items has the same property value; {@code false} otherwise
//     */
//    public boolean isPropertyExposedWithSameValue(@NonNull IPropertyID property) {
//        if (!isPropertyExposed(property)) {
//            return false;
//        }
//        if (isPropetyExposedWithSingleSource(property)) {
//            return true;
//        }
//
//        PropertyValue value = sources.get(property).iterator().next().getPropertyValue(property);
//        for (IDataItem source : sources.get(property)) {
//            // we need to check if the property was not exposed with multiple sources lower in the hierarchy
//            if (source instanceof AggregatedDataItem) {
//                AggregatedDataItem composed = ((AggregatedDataItem) source);
//                if (composed.isPropertyExposed(property) && !composed.isPropertyExposedWithSameValue(property)) {
//                    return false;
//                }
//            }
//            if (!value.equals(source.getPropertyValue(property))) {
//                return false;
//            }
//        }
//
//        return true;
//    }
//
//    /**
//     * Returns source data items for the specified property. The source data items are collected across the whole
//     * hierarchy.
//     *
//     * @return the set of source data items
//     */
//    public Set<IDataItem> getSourceDataItems(@NonNull IPropertyID property) {
//        if (!sources.containsKey(property)) {
//            return Collections.emptySet();
//        }
//        HashSet<IDataItem> set = new HashSet<>();
//        for (IDataItem source : sources.get(property)) {
//            if (source instanceof AggregatedDataItem && ((AggregatedDataItem) source).isPropertyExposed(property)) {
//                set.addAll(((AggregatedDataItem) source).getSourceDataItems(property));
//            } else {
//                set.add(source);
//            }
//        }
//
//        return set;
//    }
//
////==============================================================================
//// DefaultDataItem
////==============================================================================   
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The returned set includes the set of exposed properties.
//     */
//    @Override
//    public Set<IPropertyID> getProperties() {
//        return Collections.unmodifiableSet(properties);
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * Note that if the property was exposed to this data item, the value will be changed in the source item.
//     */
//    @Override
//    public void setPropertyValue(@NonNull IPropertyID property, @NonNull PropertyValue value) {
//        // The basic initialization as this method can be executed from the parent class constructor.
//        if (sources == null) {
//            sources = new HashMap<>();
//        }
//        if (properties == null) {
//            properties = new HashSet<>();
//        }
//
//        // Sets the property value.
//        if (isPropetyExposedWithSingleSource(property)) {
//            sources.get(property).iterator().next().setPropertyValue(property, value);
//        } else if (isPropertyExposed(property)) {
//            throw new UnsupportedOperationException("It is not possible to set value to an exposed property that was exposed through multiple items.");
//        }
//        super.setPropertyValue(property, value);
//
//        // Makes sure that the property is cached.
//        properties.add(property);
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * Note that if the property was exposed to this data item, the value will be extracted from the source data item.
//     */
//    @Override
//    public PropertyValue getPropertyValue(@NonNull IPropertyID property) {
//        if (isPropertyExposedWithSameValue(property)) {
//            return sources.get(property).iterator().next().getPropertyValue(property);
//        } else if (isPropertyExposed(property)) {
//            boolean scalar = PropertyController.getDefault().getProperty(property) instanceof ScalarProperty;
//
//            if (!aggregated.containsKey(property)) {
//                double finalValue = 0;
//                for (IDataItem item : getSourceDataItems(property)) {
//                    if (scalar) {
//                        finalValue += item.getPropertyValue(property).doubleValue();
//                    } else {
//                        finalValue++; // count for categorical values
//                    }
//                }
//                aggregated.put(property, new ScalarValue(scalar ? (finalValue / sources.get(property).size()) : finalValue));
//            }
//            return aggregated.get(property);
//        }
//        return super.getPropertyValue(property);
//    }
//
//    /**
//     * {@inheritDoc}
//     */
//    @Override
//    public String getToolTipText() {
//        StringBuilder string = new StringBuilder("<HTML>");
//
//        getProperties().forEach((property) -> {
//
//            int VALUE_LIMIT = 50;
//            String propertyValue = getPropertyValue(property).stringValue();
//
//            string.append("<i>");
//            if (isPropertyExposed(property) && !isPropertyExposedWithSameValue(property)) {
//                if (PropertyController.getDefault().getProperty(property) instanceof ScalarProperty) {
//                    string.append("<b>AVG</b> ");
//                } else {
//                    string.append("<b>COUNT</b> ");
//                }
//            }
//            string.append(PropertyController.getDefault().getProperty(property).getName()).append(": ");
//
//            if (propertyValue.length() > VALUE_LIMIT) {
//                string.append(propertyValue.substring(0, VALUE_LIMIT)).append("...[update settings to see more]"); // TODO actually put VALUE_LIMIT to settings
//            } else {
//                string.append(getPropertyValue(property).stringValue());
//            }
//
//            string.append("</i><BR>");
//        });
//        string.append("</HTML>");
//        return string.toString();
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The hash code is computed using the property values (computed in parent class) and map of sources.
//     */
//    @Override
//    protected int updateHashCode() {
//        hashCode = super.hashCode() + sources.hashCode();
//        return hashCode;
//    }
//
////==============================================================================
//// Object
////==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The string is generated using the property values (including the exposed values).
//     */
//    @Override
//    public String toString() {
//        return super.toString() + aggregated.toString();
//    }
//
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The two data items are considered to be the same if they have the same property values (including the exposed
//     * values).
//     */
//    @Override
//    public boolean equals(Object object) {
//        return super.equals(object) && sources.equals(((AggregatedDataItem) object).sources);
//    }
//
//}
