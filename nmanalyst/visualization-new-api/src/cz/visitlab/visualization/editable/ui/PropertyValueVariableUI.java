package cz.visitlab.visualization.editable.ui;

import cz.visitlab.visualization.editable.variables.CategoricalEditableVariable;
import cz.visitlab.visualization.editable.variables.EditablePropertyValue;
import cz.visitlab.visualization.properties.values.PropertyValue;
import java.awt.event.ActionEvent;
import static javafx.scene.input.KeyCode.T;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import lombok.NonNull;

/**
 * The UI components that can be used to modify instances of any {@link CategoricalEditableVariable}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class PropertyValueVariableUI extends LabeledVariableUI<EditablePropertyValue> {

    /**
     * The combobox for editing the variable value.
     */
    JComboBox<PropertyValue> combobox = new JComboBox<>();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ComboBoxVariableUI} for a specific exposable variable.
     *
     * @param variable the exposable variable that will be modified via this UI component
     */
    public PropertyValueVariableUI(@NonNull EditablePropertyValue variable) {
        super(variable);

        DefaultComboBoxModel<PropertyValue> model = new DefaultComboBoxModel<>();
        for (PropertyValue element : variable.getAcceptableValues()) {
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
        variable.set((PropertyValue) combobox.getSelectedItem());
    }
}
