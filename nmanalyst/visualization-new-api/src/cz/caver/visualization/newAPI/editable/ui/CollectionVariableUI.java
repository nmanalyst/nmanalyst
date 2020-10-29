package cz.caver.visualization.newAPI.editable.ui;

import cz.caver.visualization.newAPI.editable.variables.AbstractEditableCollection;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;

/**
 * The UI components that can be used to modify instances of {@link AbstractEditableCollection}.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class CollectionVariableUI extends AbstractVariableUI<AbstractEditableCollection<?>> {

//==============================================================================
// Variables
//==============================================================================    
    /**
     * The list of individual components forming this UI.
     */
    List<AbstractVariableUI<?>> variableUIs = new ArrayList<>();

//==============================================================================
// Constructors
//==============================================================================
    public CollectionVariableUI(AbstractEditableCollection<?> variable) {
        super(variable);

        setBorder(BorderFactory.createTitledBorder(variable.getName()));
        setBackground(Color.green);
        updateUIFromVariable();
    }

//==============================================================================
// AbstractVariableUI
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * The method forwards the update to all UI elements.
     */
    @Override
    protected void updateUIFromVariable() {
        removeAll();
        variableUIs.clear();

        // Adds the individual UI elements for each variable within the collection.
        for (IEditableVariable<?> var : variable.getVariables()) {
            AbstractVariableUI<?> ui = var.generateVariableUI();
            variableUIs.add(ui);
            add(ui);
        }
//        for (AbstractVariableUI<?> ui : variableUIs) {
//            ui.updateUIFromVariable();
//        }
    }

}
