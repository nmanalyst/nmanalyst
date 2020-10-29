package cz.caver.visualization.newAPI.editable.ui;

import cz.caver.visualization.newAPI.editable.variables.EditableInteger;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import lombok.NonNull;

/**
 * The UI components that can be used to modify instances of {@link EditableInteger}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SpinnerVariableUI extends LabeledVariableUI<EditableInteger> {

    /**
     * The spinner for editing the variable value.
     */
    JSpinner spinner = new JSpinner();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SpinnerVariableUI} for a specific integer variable.
     *
     * @param variable the editable variable that will be modified via this UI component
     */
    public SpinnerVariableUI(@NonNull EditableInteger variable) {
        super(variable);

        spinner.setModel(new SpinnerNumberModel(variable.get(), variable.min(), variable.max(), variable.step()));
        spinner.addChangeListener(this::spinnerStateChanged);
        add(spinner);
    }

//==============================================================================
// AbstractVariableUI
//==============================================================================
    /**
     * {@inheritDoc}
     */
    @Override
    protected void updateUIFromVariable() {
        spinner.setValue(variable.get());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * The method invoked when user changes the value of the {@link #spinner}. Upon the invocation the value is passed
     * to the variable controlled by this UI.
     *
     * @param evt the mouse event responsible for invocation
     */
    private void spinnerStateChanged(@NonNull ChangeEvent evt) {
        variable.set((Integer) spinner.getModel().getValue());
    }
}
