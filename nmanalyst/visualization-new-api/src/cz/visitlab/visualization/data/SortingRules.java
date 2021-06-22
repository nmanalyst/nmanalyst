package cz.visitlab.visualization.data;

import cz.visitlab.core.util.CodeUtils;
import cz.visitlab.visualization.axis.SortingOrder;
import cz.visitlab.visualization.dataitem.ComposedDataItem;
import cz.visitlab.visualization.properties.IPropertyID;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.NonNull;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

/**
 * A convenience class that defines sorting rules for data items. The class is simply an alias for {@link LinkedHashMap}
 * consisting of pairs of {@link IPropertyID} and {@link SortingOrder}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SortingRules extends LinkedHashMap<IPropertyID, SortingOrder> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SortingRules} using a specified property and sorting order.
     *
     * @param property the property that will be used to sort the data items
     * @param order    the sorting order
     */
    public SortingRules(@NonNull IPropertyID property, @NonNull SortingOrder order) {
        super();
        put(property, order);
    }

    /**
     * Constructs a new {@link SortingRules} from a map of properties and their sorting orders.
     *
     * @param properties the map of properties that will be used to sort the data together with the required order
     */
    public SortingRules(@NonNull Map<IPropertyID, SortingOrder> properties) {
        super();
        for (IPropertyID key : properties.keySet()) {
            put(key, properties.get(key));
        }
    }
}
