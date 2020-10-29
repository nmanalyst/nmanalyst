package cz.caver.visualization.newAPI.editable.ui;

import cz.caver.visualization.newAPI.editable.variables.EditableBoolean;
import javax.swing.JCheckBox;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import lombok.NonNull;

/**
 * The UI components that can be used to modify instances of {@link EditableBoolean}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CheckBoxVariableUI extends LabeledVariableUI<EditableBoolean> {

    /**
     * The checkbox for editing the variable value.
     */
    JCheckBox checkbox = new JCheckBox();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SpinnerVariableUI} for a specific integer variable.
     *
     * @param variable the editable variable that will be modified via this UI component
     */
    public CheckBoxVariableUI(@NonNull EditableBoolean variable) {
        super(variable);

        add(checkbox);
        checkbox.addChangeListener(this::checkboxStateChanged);
        updateUIFromVariable();
    }

//==============================================================================
// AbstractVariableUI
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected void updateUIFromVariable() {
        if (checkbox != null) {
            checkbox.setSelected(variable.get());
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * The method invoked when user changes the value of the {@link #checkbox}. Upon the invocation the value is passed
     * to the variable controlled by this UI.
     *
     * @param evt the mouse event responsible for invocation
     */
    private void checkboxStateChanged(@NonNull ChangeEvent evt) {
        variable.set(checkbox.isSelected());
    }
}
