package cz.visitlab.visualization.editable.ui;

import cz.visitlab.visualization.editable.variables.EditableInteger;
import cz.visitlab.visualization.editable.variables.EditableNumber;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import lombok.NonNull;

/**
 * The UI components that can be used to modify instances of {@link EditableNumber}.
 *
 * @param <T> the type of the number that can edited by this spinner
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SpinnerVariableUI<T extends Number> extends LabeledVariableUI<EditableNumber<T>> {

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
    public SpinnerVariableUI(@NonNull EditableNumber<T> variable) {
        super(variable);

        spinner.setModel(new SpinnerNumberModel(variable.get().doubleValue(), variable.min().doubleValue(), variable.max().doubleValue(), variable.step().doubleValue()));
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
        variable.set((T) spinner.getModel().getValue());
    }
}
