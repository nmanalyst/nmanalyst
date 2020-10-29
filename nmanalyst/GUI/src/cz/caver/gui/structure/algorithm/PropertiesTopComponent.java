package cz.caver.gui.structure.algorithm;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import java.util.List;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Window which displays structure's properties.
 */
@ConvertAsProperties(dtd = "-//cz.caver.gui.structure//Properties//EN", autostore = false)
@TopComponent.Description(preferredID = "PropertiesTopComponent", iconBase = "resources/properties.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 30)
@ActionID(category = "Window", id = "cz.caver.gui.structure.PropertiesTopComponent")
@ActionReference(path = "Menu/Structure", position = 80)
@TopComponent.OpenActionRegistration(displayName = "#CTL_PropertiesAction", preferredID = "PropertiesTopComponent")
@Messages({
    "CTL_PropertiesAction=Properties",
    "CTL_PropertiesTopComponent=Structure Properties",
    "HINT_PropertiesTopComponent=Displays basic properties of selected structure"
})
public final class PropertiesTopComponent extends TopComponent implements
        StructureListener, StructureActivityListener, StructureModificationListener {

    private StructureController structureController;
    private Structure structure;

    public PropertiesTopComponent() {
        initComponents();
        setName(Bundle.CTL_PropertiesTopComponent());
        setToolTipText(Bundle.HINT_PropertiesTopComponent());
        //putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        init();
        refresh();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
    }

    public void setStructure(Structure structure) {
        setGUIEnabled(true);
        this.structure = structure;
        propertiesTable.setValueAt(this.structure.getPDBId(), 0, 1);
        propertiesTable.setValueAt(this.structure.getClassification(), 1, 1);
        propertiesTable.setValueAt(this.structure.getSourceFileName(0), 2, 1);
        propertiesTable.setValueAt(this.structure.getChainCount(), 3, 1);
        propertiesTable.setValueAt(this.structure.getResidueCount(), 4, 1);
        propertiesTable.setValueAt(this.structure.getAminoAcidResidueCount(), 5, 1);
        propertiesTable.setValueAt(this.structure.getWaterResidueCount(), 6, 1);
        propertiesTable.setValueAt(this.structure.getResidueCount() - (this.structure.getWaterResidueCount() + this.structure.getAminoAcidResidueCount()), 7, 1);
        propertiesTable.setValueAt(this.structure.getAtomCount(), 8, 1);
        propertiesTable.setValueAt(this.structure.getHeteroAtomCount(), 9, 1);
        propertiesTable.setValueAt(this.structure.getAlternateLocationAtomCount(), 10, 1);
        propertiesTable.setValueAt(this.structure.getSnapshotCount(), 11, 1);
        propertiesTable.setEnabled(false);
    }

    private void refresh() {
        // if single structure is selected
        if (structureController.getActiveStructures().size() == 1) {
            // currently active structure is set
            setStructure(structureController.getFirstActiveStructure());
            setWindowTitle(structureController.getFirstActiveStructure().toString());
        } else {
            resetGUI();
        }
    }

    private void resetGUI() {
        setWindowTitle("");

        setGUIEnabled(false);
        propertiesTable.setValueAt("", 0, 1);
        propertiesTable.setValueAt("", 1, 1);
        propertiesTable.setValueAt("", 2, 1);
        propertiesTable.setValueAt("", 3, 1);
        propertiesTable.setValueAt("", 4, 1);
        propertiesTable.setValueAt("", 5, 1);
        propertiesTable.setValueAt("", 6, 1);
        propertiesTable.setValueAt("", 7, 1);
        propertiesTable.setValueAt("", 8, 1);
        propertiesTable.setValueAt("", 9, 1);
        propertiesTable.setValueAt("", 10, 1);
        propertiesTable.setValueAt("", 11, 1);
    }

    private void setWindowTitle(final String title) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (title == null || title.isEmpty()) {
                    setName(cz.caver.gui.structure.algorithm.Bundle.CTL_PropertiesTopComponent());
                } else {
                    setName(cz.caver.gui.structure.algorithm.Bundle.CTL_PropertiesTopComponent() + " (" + title + ")");
                }
            }
        });
    }

    private void setGUIEnabled(boolean enabled) {
        propertiesScrollPane.setEnabled(enabled);
        propertiesTable.setEnabled(enabled);
        if (enabled) {
            propertiesTable.setForeground(Color.black);
        } else {
            propertiesTable.setForeground(Color.DARK_GRAY);
        }
    }

    @Override
    public void structureAdded(StructureEvent e) {
        // no reaction
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // no reaction
    }

    @Override
    public void structureChanged(StructureEvent e) {
        refresh();
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refresh();
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        refresh();
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        refresh();
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        refresh();
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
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

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
        // TODO store your settings
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }
    
}
