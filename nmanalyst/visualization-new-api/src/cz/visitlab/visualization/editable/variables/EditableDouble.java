package cz.visitlab.visualization.editable.variables;

/**
 * The editable variable that represents a double value.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableDouble extends EditableNumber<Double> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableDouble} with a custom name that represents a specific double value.
     *
     * @param value the double value represented by this variable
     * @param name  the variable name
     */
    public EditableDouble(Double value, String name) {
        super(value, name);
    }

//==============================================================================
// EditableNumber
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public Double min() {
        return Double.NEGATIVE_INFINITY;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Double max() {
        return Double.POSITIVE_INFINITY;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Double step() {
        return 0.1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Double getLinkedSum() {
        double sum = 0;
        for (IEditableVariable<Double> variable : this.linkedAsSum) {
            sum += variable.get();
        }
        return sum;
    }
}
