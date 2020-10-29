package cz.caver.visualization.properties;

import com.caversoft.core.utilities.CodeUtils;
import java.util.Comparator;
import java.util.SortedSet;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;

/**
 * The comparison function, which imposes a total ordering on some collection of
 * data items based on given sorted set of properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of data items on which this comparator can be used
 */
public class PropertyValueComparator<T extends IDataItem_OLD> implements Comparator<T> {

    /**
     * The sorted set of properties that will be used for sorting. The order in
     * this set determines the order in witch the properties will be used for comparison.
     */
    private final SortedSet<GenericProperty> properties;

    /**
     * Constructs a new comparator linked to a given
     * {@link QuantitativeProperty_OLD}.
     *
     * @param properties the set of properties that will be used by this
     * comparator
     * @exception IllegalArgumentException if {@code property} is {@code null}
     */
    public PropertyValueComparator(SortedSet<GenericProperty> properties) throws IllegalArgumentException {
        this.properties = CodeUtils.requireNonNull(properties, "properties");
    }

    /**
     * Compares two data items for order. Returns a negative integer, zero, or a
     * positive integer as the first argument is less than, equal to, or greater
     * than the second based on the a property obtained from the controller.
     *
     * @param firstDataItem the first data item to be compared
     * @param secondDataItem the second data item to be compared
     * @return the result of the comparison as values {-1,0,1}
     *
     * @exception IllegalArgumentException if one of the parameters is
     * {@code null}
     */
    @Override
    public int compare(IDataItem_OLD firstDataItem, IDataItem_OLD secondDataItem) throws IllegalArgumentException {
        CodeUtils.requireNonNull(firstDataItem, "firstDataItem");
        CodeUtils.requireNonNull(secondDataItem, "secondDataItem");

        for (GenericProperty property : properties) {
            if (property instanceof QuantitativeProperty_OLD) {
                QuantitativeProperty_OLD quantitativeProperty = (QuantitativeProperty_OLD) property;

                // TODO fix the order
                if (firstDataItem.getPropertyValue(quantitativeProperty) < secondDataItem.getPropertyValue(quantitativeProperty)) {
                    return /*property.isAscending() ?*/ -1 /*: 1*/;
                } else if (firstDataItem.getPropertyValue(quantitativeProperty) > secondDataItem.getPropertyValue(quantitativeProperty)) {
                    return /*property.isAscending() ?*/ 1 /*: -1*/;
                }
                // if they are the same try the next property
            }
            if (property instanceof CategoricalProperty_OLD) {
                CategoricalProperty_OLD categoricalProperty = (CategoricalProperty_OLD) property;
                int comparision = firstDataItem.getPropertyValue(categoricalProperty).compareTo(secondDataItem.getPropertyValue(categoricalProperty));
                if (comparision != 0) {
                    // if they are the same try the next property
                    return comparision;
                }
            }
        }

        return 0;
    }
}
