package cz.caver.visualization.gui.structure;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import org.openide.util.Lookup;

/**
 * The GUI element for selecting a molecule structure using a combo box. The UI is automatically updated when a new list
 * of loaded structures is changed.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class StructureSlector extends JComboBox<Structure> implements StructureListener {

    /**
     * The {@link StructureController} reference that is used to retrieve information about loaded structures.
     */
    protected final StructureController structureController = Lookup.getDefault().lookup(StructureController.class);

    /**
     * Constructs a new {@link StructureSlector}.
     */
    public StructureSlector() {
        // Registers this UI element as a listener to structure controller.
        if (structureController != null) {
            structureController.addStructureListener(this);
            refreshComboBoxes();
        }

        // Creates a new combo box model.
        //this.setModel(new DefaultComboBoxModel<>());
    }

    ///////////////////////////////////////////////////////////////
    // Methods                                                   //
    ///////////////////////////////////////////////////////////////
    /**
     * Brings GUI up to date with the recent changes in structure controller.
     */
    protected void refreshComboBoxes() {
        DefaultComboBoxModel<Structure> model = (DefaultComboBoxModel) this.getModel();

        // Stores the currently selected structure.
        Structure selected = (Structure) model.getSelectedItem();

        // Resets the UI.
        model.removeAllElements();
        structureController.getStructures().stream().forEach((structure) -> {
            model.addElement(structure);
        });

        // Restores the currently selected structure.
        if (structureController.getStructures().contains(selected)) {
            model.setSelectedItem(selected);
        }
    }

    /**
     * Returns the current selected structure.
     *
     * @return the current selected structure
     */
    public Structure getStructure() {
        return (Structure) this.getSelectedItem();
    }

    ///////////////////////////////////////////////////////////////
    // StructureListener                                         //
    ///////////////////////////////////////////////////////////////
    @Override
    public void structureAdded(StructureEvent e) {
        refreshComboBoxes();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refreshComboBoxes();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        refreshComboBoxes();
    }
}
