package cz.visitlab.visualization.editable.variables;

/**
 * The editable variable that represents an integer value.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableInteger extends EditableNumber<Integer> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableInteger} with a custom name that represents a specific integer value.
     *
     * @param value the integer value represented by this variable
     * @param name  the variable name
     */
    public EditableInteger(Integer value, String name) {
        super(value, name);
    }

//==============================================================================
// EditableNumber
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    public Integer min() {
        return Integer.MIN_VALUE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Integer max() {
        return Integer.MAX_VALUE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Integer step() {
        return 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Integer getLinkedSum() {
        int sum = 0;
        for (IEditableVariable<Integer> variable : this.linkedAsSum) {
            sum += variable.get();
        }
        return sum;
    }

}
