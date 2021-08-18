package cz.visitlab.visualization.data.aggregation;

import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collection;

/**
 * The base interface for all property value aggregators.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface IAggregator {

    public PropertyValue aggregate(Collection<PropertyValue> values);

    public String getName();
}
