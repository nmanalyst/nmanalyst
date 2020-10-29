package cz.caver.visualization.newAPI.editable.ui;

import java.awt.Color;
import javax.swing.JLabel;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariableEventListener;
import lombok.NonNull;

/**
 * The extension of {@link AbstractVariableUI} that adds {@link JLabel} component depicting the variable name.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @param <T> the type of editable variable that can be modified via this UI component
 */
public abstract class LabeledVariableUI<T extends IEditableVariable<?>> extends AbstractVariableUI<T> implements IEditableVariableEventListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The label depicting the variable name.
     */
    JLabel variableNameLabel;

//==============================================================================
// Constructors
//==============================================================================    
    /**
     * Constructs a new {@link AbstractVariableUI} for a specific variable.
     *
     * @param variable the editable variable that will be modified via this UI component
     */
    public LabeledVariableUI(@NonNull T variable) {
        super(variable);
        this.variable.registerListener(this);

        variableNameLabel = new JLabel(variable.getName());
        add(variableNameLabel);

        setBackground(Color.white);
    }
}
