package cz.visitlab.visualization.data.aggregation;

import cz.visitlab.visualization.properties.values.PropertyValue;
import cz.visitlab.visualization.properties.values.ScalarValue;
import java.util.Collection;

/**
 * The mean aggregator that assumes that the input values are angles in radians and compute mean angle.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class AngularMeanAggregator implements IAggregator {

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
        double sin = 0;
        double cos = 0;
        int count = values.size();
        for (PropertyValue val : values) {
            sin += Math.sin(val.doubleValue());
            cos += Math.cos(val.doubleValue());
        }
        double mean = Math.atan2(sin / count, cos / count);
        if (mean < 0) {
            mean += 2 * Math.PI;
        }
        return new ScalarValue(mean);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return "Mean Angle";
    }

}
