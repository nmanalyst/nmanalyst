package cz.visitlab.gui.molecule.structure;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import cz.visitlab.gui.AbstractTopComponent;
import java.util.List;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * A window that displays molecule structure's properties.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:caver@caver.cz">Caver Team</a>
 */
//@ConvertAsProperties(dtd = "-//cz.caver.gui.structure//Properties//EN", autostore = false)
@TopComponent.Description(preferredID = StructurePropertiesTopComponent.UNIQUE_ID, iconBase = "resources/properties.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 30)
@ActionID(category = "Window", id = StructurePropertiesTopComponent.UNIQUE_ID)
@ActionReference(path = "Menu/Structure", position = 80)
@TopComponent.OpenActionRegistration(displayName = StructurePropertiesTopComponent.DISPLAY_NAME, preferredID = StructurePropertiesTopComponent.UNIQUE_ID)
public final class StructurePropertiesTopComponent extends StructureSensitiveTopComponent<StructureController> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique ID under which this top component is registered in the window manager.
     */
    public final static String UNIQUE_ID = "cz_visitlab_gui_molecule_structure_StructurePropertiesTopComponent";
    /**
     * The human friendly name of this top component.
     */
    public final static String DISPLAY_NAME = "Structure Properties";

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link StructurePropertiesTopComponent}.
     */
    public StructurePropertiesTopComponent() {
        // TODO remove the necessity to use controller
        super(StructureController.class, DISPLAY_NAME, "Displays basic properties of selected structure", false);

        initComponents();

        // Sets the client properties.
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        refresh();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Sets a new structure whose properties will be displayed.
     *
     * @param structure the new structure to be set (can be {@code null})
     */
    @Override
    protected void onStructureChanged() {
        setGUIEnabled(structure == null ? false : true);
        propertiesTable.setValueAt(structure == null ? "" : structure.getPDBId(), 0, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getClassification(), 1, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getSourceFileName(0), 2, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getChainCount(), 3, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getResidueCount(), 4, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getAminoAcidResidueCount(), 5, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getWaterResidueCount(), 6, 1);
        propertiesTable.setValueAt(structure == null ? "" : (structure.getResidueCount() - (structure.getWaterResidueCount() + structure.getAminoAcidResidueCount())), 7, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getAtomCount(), 8, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getHeteroAtomCount(), 9, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getAlternateLocationAtomCount(), 10, 1);
        propertiesTable.setValueAt(structure == null ? "" : structure.getSnapshotCount(), 11, 1);
        propertiesTable.setEnabled(false);
    }

    /**
     * Enable or disable the UI based on a specified value.
     *
     * @param enabled the flag determining if the UI will be enabled or disabled.
     */
    protected void setGUIEnabled(boolean enabled) {
        propertiesScrollPane.setEnabled(enabled);
        propertiesTable.setEnabled(enabled);
        if (enabled) {
            propertiesTable.setForeground(Color.black);
        } else {
            propertiesTable.setForeground(Color.DARK_GRAY);
        }
    }

//==============================================================================
// Generated Code
//==============================================================================
    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The
     * content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        propertiesScrollPane = new javax.swing.JScrollPane();
        propertiesTable = new javax.swing.JTable();

        propertiesTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {"Code", null},
                {"Classification", null},
                {"Source file name", null},
                {"Chains", null},
                {"Residues", null},
                {"Amino acid residues", null},
                {"Water residues", null},
                {"Other residues (ligands)", null},
                {"Atoms", null},
                {"Hetero atoms", null},
                {"Atoms with alternate location", null},
                {"Frames (snapshots)", null}
            },
            new String [] {
                "Property", "Value"
            }
        ));
        propertiesTable.setGridColor(Color.MEDIUM_GRAY);
        propertiesTable.setIntercellSpacing(new java.awt.Dimension(4, 1));
        propertiesTable.setRowHeight(21);
        propertiesScrollPane.setViewportView(propertiesTable);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(propertiesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 292, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(propertiesScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 300, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JScrollPane propertiesScrollPane;
    private javax.swing.JTable propertiesTable;
    // End of variables declaration//GEN-END:variables

//==============================================================================
// Deprecated Code
//==============================================================================
//    void writeProperties(java.util.Properties p) {
//        // better to version settings since initial version as advocated at
//        // http://wiki.apidesign.org/wiki/PropertyFiles
//        p.setProperty("version", "1.0");
//        // TODO store your settings
//    }
//
//    void readProperties(java.util.Properties p) {
//        String version = p.getProperty("version");
//    }
}
