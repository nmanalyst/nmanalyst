package cz.caver.visualization.newAPI.editable.ui;

import cz.caver.visualization.newAPI.editable.variables.CategoricalEditableVariable;
import java.awt.event.ActionEvent;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import lombok.NonNull;

/**
 * The UI components that can be used to modify instances of any {@link CategoricalEditableVariable}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of internal data representation in the exposable variable
 */
public class ComboBoxVariableUI<T> extends LabeledVariableUI<CategoricalEditableVariable<T>> {

    /**
     * The combobox for editing the variable value.
     */
    JComboBox<T> combobox = new JComboBox<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ComboBoxVariableUI} for a specific exposable variable.
     *
     * @param variable the exposable variable that will be modified via this UI component
     */
    public ComboBoxVariableUI(@NonNull CategoricalEditableVariable<T> variable) {
        super(variable);

        DefaultComboBoxModel<T> model = new DefaultComboBoxModel<>();
        for (T element : variable.getAcceptableValues()) {
            model.addElement(element);
        }
        combobox.setModel(model);
        combobox.addActionListener(this::comboBoxActionPerformed);
        add(combobox);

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
        combobox.getModel().setSelectedItem(variable.get());
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * The method invoked when user changes the value of the {@link #combobox}. Upon the invocation the value is passed
     * to the variable controlled by this UI.
     *
     * @param evt the mouse event responsible for invocation
     */
    @SuppressWarnings("unchecked")
    private void comboBoxActionPerformed(@NonNull ActionEvent evt) {
        variable.set((T) combobox.getSelectedItem());
    }
}
