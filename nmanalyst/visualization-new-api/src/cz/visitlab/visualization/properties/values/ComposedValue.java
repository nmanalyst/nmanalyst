package cz.visitlab.visualization.properties.values;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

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
    boolean containsComposedValues = false;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ComposedValue} representing a collection of values.
     *
     * @param values the collection of values
     */
    public ComposedValue(Collection<? extends PropertyValue> values) {
        super(values);

        // checks if some of the values are composed
        for (PropertyValue value : values) {
            if (value instanceof ComposedValue) {
                containsComposedValues = true;
            }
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
            for (PropertyValue value : collection) {
                if (value instanceof ComposedValue) {
                    unfolded.addAll(((ComposedValue) value).values());
                } else {
                    unfolded.add(value);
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
        double sum = 0;
        for (PropertyValue value : values()) {
            sum += value.doubleValue();
        }
        return sum / values().size();
    }
}
