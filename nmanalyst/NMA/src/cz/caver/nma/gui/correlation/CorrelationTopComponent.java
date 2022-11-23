package cz.caver.nma.gui.correlation;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.vecmath.Vector3f;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = CorrelationTopComponent.UNIQUE_NAME, iconBase = "resources/correlation.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_CorrelationTopComponent" + "." + CorrelationTopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_CorrelationTopComponent", preferredID = CorrelationTopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_CorrelationTopComponent=Correlation Chart",
    "HINT_CorrelationTopComponent=Correlation Chart",
    "PACKAGE_CorrelationTopComponent=cz.caver.nma.gui.correlation"
})
public class CorrelationTopComponent extends TopComponent implements NMACorrelationListener,
        StructureListener, IStructureActivityListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "CorrelationTopComponent";

    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;

    private final StructureController structureController;
    private final NMAController nmaController;

    //==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link CorrelationTopComponent} with default values.
     */
    public CorrelationTopComponent() {
        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_CorrelationTopComponent());
        setToolTipText(Bundle.HINT_CorrelationTopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);

        init();
        refreshGUI();
        refresh();
    }

    private void init() {
        nmaController.registerListener(this);
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
    }


    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        correlationPanel1 = new cz.caver.nma.gui.correlation.CorrelationPanel();
        jButton1 = new javax.swing.JButton();
        jButton2 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();
        jLabel1 = new javax.swing.JLabel();
        computedForChainsjLabel = new javax.swing.JLabel();

        setPreferredSize(new java.awt.Dimension(470, 400));

        javax.swing.GroupLayout correlationPanel1Layout = new javax.swing.GroupLayout(correlationPanel1);
        correlationPanel1.setLayout(correlationPanel1Layout);
        correlationPanel1Layout.setHorizontalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        correlationPanel1Layout.setVerticalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 358, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jButton1.text")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton2, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jButton2.text")); // NOI18N
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton3, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jButton3.text")); // NOI18N
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jLabel1.text")); // NOI18N

        computedForChainsjLabel.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.computedForChainsjLabel.text")); // NOI18N
        computedForChainsjLabel.setToolTipText(org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.computedForChainsjLabel.toolTipText")); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 557, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(23, 23, 23)
                .addComponent(jButton2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel1)
                .addGap(18, 18, 18)
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(jButton1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton3)
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(13, 13, 13)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(jButton1)
                        .addComponent(jButton2)
                        .addComponent(jButton3))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(jLabel1))
                    .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 358, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        Structure structure = nmaController.getSelectedStructure();
        nmaController.getIsCorrelationMatrixFilteredMapByStruct().put(structure, true);
        correlationPanel1.getPlotFromPanel().getPrecomputedBuffersByStruct().keySet().removeIf(k -> k.equals(structure));

        CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaController.getLatestActiveNMAResultByStruct(structure).getNMAs(), structure);

        SelectionController ssc = SelectionController.getDefault();
        if (ssc.getActiveSelectionCount() > 0) {
            dataset.disableBroadcast();
            HashSet<IDataItem_OLD> items = new HashSet<>();

            Set<Residue> residues = new HashSet<>();
            for (GlobalSelection selection : ssc.getActiveSelections()) {
                residues.addAll(selection.getResidues());
            }

            for (CorrelationDataItem item : dataset.getDataItems()) {
                items.add(item);
                if (residues.contains(item.getRowResidue().getResidue()) && residues.contains(item.getColumnResidue().getResidue())) {
                    item.setVisibility(true);
                } else {
                    item.setVisibility(false);
                }
            }

            dataset.restoreBroadcast();
            dataset.updateRanges();
            dataset.fireDatasetItemsVisibilityModifiedEvent(items);
        }
    }//GEN-LAST:event_jButton1ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        NMAController controller = NMAController.getDefault();

        SelectionController ssc = SelectionController.getDefault();
        if (ssc.getActiveSelectionCount() == 1) {
            Set<Residue> residues = new HashSet<>();
            Set<Atom> atoms = new HashSet<>();

            GlobalSelection activeSelection = ssc.getActiveSelections().get(0);
            residues.addAll(activeSelection.getResidues());
            atoms.addAll(activeSelection.getAtoms());
            ssc.deactivateSelection(activeSelection);

            Structure struct = residues.iterator().next().getStructure();
            List<Vector3f> atomPositions = struct.getCurrentAtomPositions();
            Vector3f centroid = null;
            for (Residue r : residues) {
                centroid = new Vector3f();
                for (Atom a : r.getAtoms()) {
                    centroid.add(atomPositions.get(a.getId()));
                }
                centroid.scale(1.0f / (r.getAtoms().size()));
            }

            //centroid = struct.getAtomPosition(struct.getAtom(3170));
            // Old Sphere atom detection
            ArrayList<Atom> atomList = new ArrayList<>();
            HashSet<Residue> resSet = new HashSet<>();
            for (Atom at : atoms) {
                for (Atom atom : struct.getAllAtoms()) {
                    if (atom.getResidue().isBase20AminoAcid()) {
                        double dist = Math.abs(VecmathUtils.distance(at.getPosition(), atomPositions.get(atom.getId())));
                        double epsilon = 0.;
                        if (dist <= 5d) {
                            epsilon = 2.8;
                        } else {
                            epsilon = 1e-30 * dist;
                        }
                        if (Math.abs(dist - 5d) <= epsilon) {
                            atomList.add(atom);
                            resSet.add(atom.getResidue());
                        }
                    }
                }
            }
            ssc.removeEmptySelections();
            GlobalSelection gs = new GlobalSelection(ssc.generateSelectionId(), "Residues of " + struct.getName());
            for (Residue res : resSet) {
                gs.select(res);
            }
            ssc.addSelection("residues of " + struct.getName(), gs);
        }
    }//GEN-LAST:event_jButton2ActionPerformed

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        Structure structure = nmaController.getSelectedStructure();
        CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaController.getLatestActiveNMAResultByStruct(structure).getNMAs(), structure);

        SelectionController ssc = SelectionController.getDefault();
        if (ssc.getActiveSelectionCount() > 0) {
            dataset.disableBroadcast();
            HashSet<IDataItem_OLD> items = new HashSet<>();

            for (CorrelationDataItem item : dataset.getDataItems()) {
                items.add(item);
                item.setVisibility(true);
            }

            nmaController.getIsCorrelationMatrixFilteredMapByStruct().put(structure, false);
            nmaController.getIsCorrelationResetMapByStruct().put(structure, true);

            dataset.restoreBroadcast();
            dataset.updateRanges();
            dataset.fireDatasetItemsVisibilityModifiedEvent(items);
    }//GEN-LAST:event_jButton3ActionPerformed
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel computedForChainsjLabel;
    private cz.caver.nma.gui.correlation.CorrelationPanel correlationPanel1;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JLabel jLabel1;
    // End of variables declaration//GEN-END:variables

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        
        if (nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null) {
                    StringBuilder sb = new StringBuilder();
                    List<String> computedForChainList = nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()).getNMAs().getComputedForChainList();

                    if (!computedForChainList.isEmpty()) {
                        computedForChainList.forEach(s -> sb.append(s).append(", "));
                        sb.setLength(sb.length() - 2);
                        computedForChainsjLabel.setText(sb.toString());
                    }
        }
        
        revalidate();
        setGUIEnabled(false);
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    public void setGUIEnabled(boolean enabled) {
        setSelectionGUIEnabled(enabled);

        if (correlationPanel1 != null) {
            correlationPanel1.repaint();
        }
    }

    private void setSelectionGUIEnabled(boolean enabled) {
        if (jButton1 != null && jButton2 != null && jButton3 != null) {
            jButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            jButton2.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            jButton3.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
        }
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController != null) {
            if (structureController.getActiveStructureCount() != 1) {
                return null;
            }
            return structureController.getFirstActiveStructure();
        } else {
            return Lookup.getDefault().lookup(StructureController.class).getFirstActiveStructure();
        }
    }

    public void refresh() {
        if (loading) {
            return;
        }
        refreshGUI();

        Structure structure = getSelectedStructure();
        if (structure == null) {
            //setGUIEnabled(false, true);
            return;
        }

        // currently active structure is set
        setWindowTitle(structure.getName());
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(Bundle.CTL_CorrelationTopComponent());
        } else {
            setName(Bundle.CTL_CorrelationTopComponent() + " (" + title + ")");
        }
    }

    public CorrelationPanel getCorrelationPanel1() {
        return correlationPanel1;
    }

    public void refreshCorrelationPanel() {
        correlationPanel1.repaint();
    }

    @Override
    public void onCorrelationThresholdChanged() {

    }

    @Override
    public void onCorrelationsComputed() {
        refreshGUI();
    }

    @Override
    public void structureAdded(StructureEvent e) {
        refresh();
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        refresh();
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        refresh();
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        // isOpened() boolean if TopComponent is opened
        if (!isOpened()) {
            return;
        }

        // JB: moved from controller
        //setGUIEnabled(true, false);
        refresh();
        //refreshComboBoxes(true);
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {

        // JB: moved from controller
        //setGUIEnabled(false, true);
        refresh();
    }

    @Override
    public void onCorrelationSticksChanged() {
    }
}
