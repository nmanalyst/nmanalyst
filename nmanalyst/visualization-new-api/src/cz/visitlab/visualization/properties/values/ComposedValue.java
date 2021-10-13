package cz.visitlab.visualization.properties.values;

import cz.visitlab.visualization.data.aggregation.IAggregator;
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
     * The aggregator that will be used to aggregate the values.
     */
    protected final IAggregator aggregator;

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
     * @param values     the collection of values
     * @param aggregator the aggregator that will be used to aggregate the values
     */
    public ComposedValue(@NonNull Collection<? extends PropertyValue> values, IAggregator aggregator) {
        super(values);
        this.aggregator = aggregator;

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
        if (aggregator != null) {
            PropertyValue aggregated = aggregator.aggregate(values());
            return aggregated.doubleValue();
        } else {
            throw new IllegalStateException("The aggregation of the property values failed.");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        if (isNumber()) {
            double mean = doubleValue();
            return aggregator.getName() + " [" + mean + "]";
        }
        return super.toString();
    }

}
