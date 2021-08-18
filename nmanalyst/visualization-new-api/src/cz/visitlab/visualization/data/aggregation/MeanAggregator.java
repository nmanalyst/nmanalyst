package cz.visitlab.visualization.data.aggregation;

import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ScalarValue;
import java.util.Collection;

/**
 * The aggregator that computes the standard mean for the provided property values.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class MeanAggregator implements IAggregator {

//==============================================================================
// IAggregator
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method computes a mean for the provided property values. The values must have double representation.
     */
    @Override
    public PropertyValue aggregate(Collection<PropertyValue> values) {
        double sum = 0;
        for (PropertyValue value : values) {
            sum += value.doubleValue();
        }
        return new ScalarValue(sum / values.size());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "Mean";
    }

}
