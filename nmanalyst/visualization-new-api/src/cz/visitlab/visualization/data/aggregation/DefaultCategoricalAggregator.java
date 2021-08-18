package cz.visitlab.visualization.data.aggregation;

import cz.visitlab.visualization.properties.values.CategoricalValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.util.Collection;

/**
 * The default aggregator for categorical values that does nothing for now.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class DefaultCategoricalAggregator implements IAggregator {
//==============================================================================
// IAggregator
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method assumes that the input values are angles in radians and compute mean angle. The values must have
     * double representation.
     */
    @Override
    public PropertyValue aggregate(Collection<PropertyValue> values) {
        return new CategoricalValue(values.toString());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "";
    }
}
