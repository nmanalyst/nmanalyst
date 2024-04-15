package cz.caver.nma.gui.correlation;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionActivityListener;
import cz.caver.controller.selection.SelectionController;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.vecmath.Vector3f;
import net.tascalate.concurrent.Promise;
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
        StructureListener, IStructureActivityListener, SelectionActivityListener {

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
            setName(cz.caver.nma.gui.correlation.Bundle.CTL_CorrelationTopComponent());
        } else {
            setName(cz.caver.nma.gui.correlation.Bundle.CTL_CorrelationTopComponent() + " (" + title + ")");
        }
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        correlationPanel1 = new cz.caver.nma.gui.correlation.CorrelationPanel();
        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        computedForChainsjLabel = new javax.swing.JLabel();
        jButton2 = new javax.swing.JButton();
        distanceThreshold = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        distanceSelectionSlider = new javax.swing.JSlider();
        jButton1 = new javax.swing.JButton();
        jButton3 = new javax.swing.JButton();

        setPreferredSize(new java.awt.Dimension(470, 400));

        javax.swing.GroupLayout correlationPanel1Layout = new javax.swing.GroupLayout(correlationPanel1);
        correlationPanel1.setLayout(correlationPanel1Layout);
        correlationPanel1Layout.setHorizontalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        correlationPanel1Layout.setVerticalGroup(
            correlationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 344, Short.MAX_VALUE)
        );

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jLabel1.text")); // NOI18N

        computedForChainsjLabel.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.computedForChainsjLabel.text")); // NOI18N
        computedForChainsjLabel.setToolTipText(org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.computedForChainsjLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jButton2, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jButton2.text")); // NOI18N
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(distanceThreshold, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.distanceThreshold.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jLabel3.text")); // NOI18N

        distanceSelectionSlider.setMaximum(10);
        distanceSelectionSlider.setMinimum(1);
        distanceSelectionSlider.setToolTipText(org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.distanceSelectionSlider.toolTipText")); // NOI18N
        distanceSelectionSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                distanceSelectionSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jButton1.text")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton3, org.openide.util.NbBundle.getMessage(CorrelationTopComponent.class, "CorrelationTopComponent.jButton3.text")); // NOI18N
        jButton3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton3ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(84, 84, 84)
                .addComponent(jButton2)
                .addGap(10, 10, 10)
                .addComponent(distanceThreshold)
                .addGap(10, 10, 10)
                .addComponent(jLabel3)
                .addGap(28, 28, 28)
                .addComponent(distanceSelectionSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(57, 57, 57)
                .addComponent(jButton1)
                .addGap(18, 18, 18)
                .addComponent(jButton3))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(26, 26, 26)
                .addComponent(jButton2))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(30, 30, 30)
                .addComponent(distanceThreshold))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(30, 30, 30)
                .addComponent(jLabel3))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(26, 26, 26)
                .addComponent(distanceSelectionSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(26, 26, 26)
                .addComponent(jButton1))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(26, 26, 26)
                .addComponent(jButton3))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGap(17, 17, 17)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel1)))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 902, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(correlationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 342, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        Structure structure = nmaController.getSelectedStructure();

        Promise<Void> filterPromise = nmaController.filterCorrelationChart(structure);
        if (filterPromise != null) {
            filterPromise
                    .whenComplete((r, t) -> {
                        //correlationPanel1.getPlotFromPanel().getPrecomputedBuffersByStruct().keySet().removeIf(k -> k.equals(structure));
                        //correlationPanel1.getPlotFromPanel().datasetChanged(new DatasetChangeEvent(this, null));

                        // either fnished or failed, re-enable all GUI components
                        //WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        }
    }//GEN-LAST:event_jButton1ActionPerformed

    private Vector3f calculateCentroid(GlobalSelection selection, List<Vector3f> atomPositions) {
        Vector3f centroid = new Vector3f();
        int atomCount = 0;
        for (Residue r : selection.getResidues()) {
            for (Atom a : r.getAtoms()) {
                centroid.add(atomPositions.get(a.getId()));
                atomCount++;
            }
        }
        centroid.scale(1.0f / atomCount);
        return centroid;
    }

    private void findAndAddAtomsWithinDistance(Atom refAtom, Structure struct, Set<Residue> resSet, double distanceThreshold) {
        Vector3f refPosition = refAtom.getPosition();
        for (Atom atom : struct.getAllAtoms()) {
            if (!atom.getResidue().isBase20AminoAcid()) {
                continue;
            }

            double dist = Math.abs(VecmathUtils.distance(refPosition, struct.getCurrentAtomPositions().get(atom.getId())));
            if (Math.abs(dist - distanceThreshold) <= getEpsilon(dist, distanceThreshold)) {
                resSet.add(atom.getResidue());
            }
        }
    }

    private double getEpsilon(double distance, double distanceThreshold) {
        return distance <= distanceThreshold ? 2.8 : 1e-30 * distance;
    }

    private GlobalSelection createNewSelection(SelectionController ssc, Set<Residue> resSet, Structure struct) {
        GlobalSelection gs = new GlobalSelection(ssc.generateSelectionId(), "Residues of " + struct.getName());
        for (Residue res : resSet) {
            gs.select(res);
        }
        return gs;
    }

    private void jButton3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton3ActionPerformed
        Structure structure = nmaController.getSelectedStructure();

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (nmaResult.isPresent()) {
            CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaResult.get().getNMAs(), structure);

            SelectionController ssc = SelectionController.getDefault();
            if (ssc.getSelections().size() > 0) {
                nmaController.resetFilteredCorrelationChart(structure, dataset);
            }
        }
    }//GEN-LAST:event_jButton3ActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        NMAController controller = NMAController.getDefault();
        SelectionController ssc = SelectionController.getDefault();

        if (ssc.getActiveSelectionCount() != 1) {
            return;
        }

        GlobalSelection activeSelection = ssc.getActiveSelections().get(0);
        Structure struct = activeSelection.getResidues().iterator().next().getStructure();
        ssc.deactivateSelection(activeSelection);

        //Vector3f centroid = calculateCentroid(activeSelection, struct.getCurrentAtomPositions());
        Set<Residue> resSet = new HashSet<>();
        for (Atom selectedAtom : activeSelection.getAtoms()) {
            findAndAddAtomsWithinDistance(selectedAtom, struct, resSet, getDistanceSliderValue());
        }

        ssc.removeEmptySelections();
        GlobalSelection gs = createNewSelection(ssc, resSet, struct);
        ssc.addSelection("residues of " + struct.getName(), gs);
    }//GEN-LAST:event_jButton2ActionPerformed

    private void distanceSelectionSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_distanceSelectionSliderStateChanged
        this.distanceThreshold.setText(String.format("%d", this.getDistanceSliderValue()));
    }//GEN-LAST:event_distanceSelectionSliderStateChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel computedForChainsjLabel;
    private cz.caver.nma.gui.correlation.CorrelationPanel correlationPanel1;
    private javax.swing.JSlider distanceSelectionSlider;
    private javax.swing.JLabel distanceThreshold;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JButton jButton3;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    // End of variables declaration//GEN-END:variables

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        if (nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure()) != null) {
            StringBuilder sb = new StringBuilder();

            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
            if (nmaResult.isPresent()) {
                List<String> computedForChainList = nmaResult.get().getNMAs().getComputedForChainList();

                if (!computedForChainList.isEmpty()) {
                    computedForChainList.forEach(s -> sb.append(s).append(", "));
                    sb.setLength(sb.length() - 2);
                    computedForChainsjLabel.setText(sb.toString());
                }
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
            jButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestCompletedNMAResultByStructure(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(SelectionController.class).getActiveSelectionCount() > 0);
            jButton2.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestCompletedNMAResultByStructure(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(SelectionController.class).getActiveSelectionCount() > 0);
            jButton3.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestCompletedNMAResultByStructure(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            distanceThreshold.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestCompletedNMAResultByStructure(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            distanceSelectionSlider.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestCompletedNMAResultByStructure(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(SelectionController.class).getActiveSelectionCount() > 0);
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

    public CorrelationPanel getCorrelationPanel1() {
        return correlationPanel1;
    }

    public void refreshCorrelationPanel() {
        correlationPanel1.repaint();
    }

    private int getDistanceSliderValue() {
        return ((int) this.distanceSelectionSlider.getValue());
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

    @Override
    public void activeSelectionsAdded(Collection<GlobalSelection> selections) {
        Structure structure = nmaController.getSelectedStructure();
        //CorrelationDataset dataset = nmaController.getPrecomputedCorrelationDatasetByStruct(nmaController.getLatestCompletedNMAResultByStructure(structure).getNMAs(), structure);

        SelectionController ssc = SelectionController.getDefault();
        if (ssc.getSelections().size() > 0
                && nmaController.getIsCorrelationMatrixFilteredMapByStruct().get(structure)) {
            nmaController.filterCorrelationChart(structure);
        }
    }

    @Override
    public void activeSelectionsRemoved(Collection<GlobalSelection> selections) {
        // DO NOTHING for ht moment
    }
}
