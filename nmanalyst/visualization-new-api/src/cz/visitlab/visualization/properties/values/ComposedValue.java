package cz.visitlab.visualization.properties.values;

import cz.visitlab.visualization.data.EAggregationType;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import lombok.NonNull;

/**
 * A special property value that is used to aggregate values from several data items.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class ComposedValue extends PropertyValue {

//==============================================================================
// Variables
//==============================================================================
    /**
     * A flag determining if this composed value contains another composed values.
     */
    protected boolean containsComposedValues = false;
    /**
     * The aggregation method.
     */
    protected final EAggregationType aggregation;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ComposedValue} representing a collection of values.
     *
     * @param values the collection of values
     */
    //public ComposedValue(@NonNull Collection<? extends PropertyValue> values) {
    ////    this(values, EAggregationType.MEAN);
    //}
    /**
     * Constructs a new {@link ComposedValue} representing a collection of values.
     *
     * @param values      the collection of values
     * @param aggregation the aggregation type
     */
    public ComposedValue(@NonNull Collection<? extends PropertyValue> values, EAggregationType aggregation) {
        super(values);
        this.aggregation = aggregation;

        // checks if some of the values are composed
        number = true; // we assume the property will be numerical
        for (PropertyValue val : values) {
            if (val instanceof ComposedValue) {
                containsComposedValues = true;
            }
            // all child values have to be numerical in order for the composed value to be also numerical
            number &= val.isNumber();
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Returns the individual values stored in this object. The values are unfolded recursively across the whole
     * hierarchy if some of the stored values are again composed values.
     *
     * @return the values stored in this object
     */
    public Collection<PropertyValue> values() {
        Collection<PropertyValue> collection = (Collection<PropertyValue>) value;

        if (containsComposedValues) {
            // TODO: the following can be quite slow, consider caching the results in constructor
            Set<PropertyValue> unfolded = new HashSet<>();
            for (PropertyValue val : collection) {
                if (val instanceof ComposedValue) {
                    unfolded.addAll(((ComposedValue) val).values());
                } else {
                    unfolded.add(val);
                }
            }
            return unfolded;
        } else {
            return Collections.unmodifiableCollection(collection);
        }
    }

//==============================================================================
// PropertyValue
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * This method aggregates the individual values (if possible) using the specified aggregation method (for now
     * average).
     */
    @Override
    public double doubleValue() {
        switch (aggregation) {
            case MEAN:
                double sum = 0;
                for (PropertyValue val : values()) {
                    sum += val.doubleValue();
                }
                return sum / values().size();
            case ANGULAR_MEAN:
                double sin = 0;
                double cos = 0;
                int count = values().size();
                for (PropertyValue val : values()) {
                    sin += Math.sin(val.doubleValue());
                    cos += Math.cos(val.doubleValue());
                }
                double mean = Math.atan2(sin / count, cos / count);
                if (mean < 0) {
                    mean += 2 * Math.PI;
                }
                return mean;
            default:
                throw new UnsupportedOperationException("The aggregation method is not yet supported.");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        if (isNumber()) {
            double mean = doubleValue();
            if (aggregation == EAggregationType.ANGULAR_MEAN) // TODO: make this a bit more generic
            {
                mean = Math.toDegrees(mean);
            }
            return aggregation + " [" + mean + "]";
        }
        return super.toString();
    }

}
