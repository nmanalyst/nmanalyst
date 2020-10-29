package cz.caver.visualization.newAPI.properties;

import cz.caver.visualization.newAPI.data.SortingRules;
import java.util.Comparator;
import cz.caver.visualization.newAPI.dataitem.IDataItem;
import java.util.Objects;
import lombok.NonNull;

/**
 * The comparison function, which imposes a total ordering on a collection of data items based on a set of properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyValueComparator implements Comparator<IDataItem> {

    /**
     * The sorting rules that will be used for sorting the data items.
     */
    private final SortingRules rules;

    /**
     * Constructs a new {@link PropertyValueComparator} that can compare data items based on a given list of properties.
     * The order in this list determines the order in witch the properties will be used for comparison.
     *
     * @param rules the sorting rules that will be used by this comparator
     */
    public PropertyValueComparator(@NonNull SortingRules rules) throws IllegalArgumentException {
        this.rules = rules;
    }

    /**
     * Compares two data items for order. Returns a negative integer, zero, or a positive integer as the first argument
     * is less than, equal to, or greater than the second based on the a set of properties defined via constructor.
     * <p>
     * Note that if one of the data items does not posses any of the properties specified in the sorting rules the
     * method throws an exception.
     *
     * @param first  the first data item to be compared
     * @param second the second data item to be compared
     *
     * @return the result of the comparison as values {-1,0,1}
     */
    @Override
    public int compare(IDataItem first, IDataItem second) {
        if (first == null && second == null) {
            return 0; // null values are the same
        }
        if (first == null && second != null) {
            return -1; // null is considered to be smaller
        }
        if (first != null && second == null) {
            return 1; // null is considered to be smaller
        }

        // Checks if the items are comparable according to the sortings rules.
        boolean comparable = false;
        for (IPropertyID property : rules.keySet()) {
            if (first.hasProperty(property) && second.hasProperty(property)) {
                comparable = true;
                break;
            }
        }

        if (comparable) {
            for (IPropertyID property : rules.keySet()) {
                if (!first.hasProperty(property) || !second.hasProperty(property)) {
                    // skip thouse propertis that are not present in both items
                    continue;
                }
                int comparision = first.getPropertyValue(property).compareTo(second.getPropertyValue(property));
                if (comparision != 0) {
                    // return the result if the values are different; otherwise try the next property
                    return comparision;
                }
            }
            return 0;
        } else {
            throw new IllegalArgumentException("The data items are not comparable given the specified sorting rules.");
        }
    }
}
