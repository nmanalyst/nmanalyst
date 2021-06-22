package cz.visitlab.visualization.properties.values;

/**
 * The specialization of categorical representing boolean values.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class BooleanValue extends CategoricalValue {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The value representing the upper bound trajectory.
     */
    public static BooleanValue TRUE = new BooleanValue(true);
    /**
     * The value representing the lower bound trajectory.
     */
    public static BooleanValue FALSE = new BooleanValue(false);

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link BooleanValue}.
     *
     * @param value the value represented by this property value
     */
    public BooleanValue(boolean value) {
        super(Boolean.toString(value));
    }
}
