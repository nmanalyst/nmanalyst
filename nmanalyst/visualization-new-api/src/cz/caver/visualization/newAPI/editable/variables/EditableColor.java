package cz.caver.visualization.newAPI.editable.variables;

import com.caversoft.color.Color;
import cz.caver.visualization.newAPI.editable.ui.ColorVariableUI;

/**
 * The editable variable that can represent a color.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class EditableColor extends AbstractEditableVariable<Color> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link EditableColor} representing a specific color.
     *
     * @param color the color represented by this variable
     */
    public EditableColor(Color color) {
        super(color, "Color");
    }

    /**
     * Constructs a new {@link EditableColor} with a custom name that represents a specific color.
     *
     * @param value the color represented by this variable
     * @param name  the variable name
     */
    public EditableColor(Color value, String name) {
        super(value, name);
    }

//==============================================================================
// IEditableVariable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The default implementation returns a new instance of {@link generateVariableUI}.
     */
    @Override
    public ColorVariableUI generateVariableUI() {
        return new ColorVariableUI(this);
    }

}
