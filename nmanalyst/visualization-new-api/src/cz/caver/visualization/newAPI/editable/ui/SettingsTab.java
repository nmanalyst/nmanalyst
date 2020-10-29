package cz.caver.visualization.newAPI.editable.ui;

import javax.swing.BoxLayout;
import javax.swing.JPanel;
import cz.caver.visualization.newAPI.editable.variables.IEditableVariable;
import lombok.NonNull;
import cz.caver.visualization.newAPI.editable.IEditableClass;

/**
 * The panel allowing modification of variables exposed from a particular canvas painter. The panel is auto generated
 * from UI elements obtained from the exposed variables.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class SettingsTab extends JPanel {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link SettingsTab} for a specific editable.
     *
     * @param editable the editable controlled by this panel
     */
    public SettingsTab(@NonNull IEditableClass editable) {
        JPanel inner = new JPanel();
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        add(inner);

        for (IEditableVariable<?> variable : editable.getExposedVariables()) {
            inner.add(variable.generateVariableUI());
        }
    }
}
