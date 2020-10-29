package cz.caver.visualization.newAPI.properties.values;

/**
 * The categorical (string) representation of a property value.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CategoricalValue extends PropertyValue {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link CategoricalValue} that represents a specific string value.
     *
     * @param value the value represented by this property value
     */
    public CategoricalValue(String value) {
        super(value);
    }

//==============================================================================
// Comparable
//==============================================================================
//    /**
//     * {@inheritDoc}
//     * <p>
//     * The values are compared based on their string representation.
//     */
//    @Override
//    public int compareTo(PropertyValue o) {
//        return o == null ? 0 : stringValue().compareTo(o.stringValue());
//    }
}
