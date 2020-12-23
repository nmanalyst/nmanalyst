package cz.caver.gui.measurement;

import com.caversoft.color.Color;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.core.gui.util.Selectable;
import com.caversoft.core.gui.util.SelectableGroup;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.controller.StructureController;
import cz.caver.controller.selection.SelectionHelper;
import cz.caver.gui.pick.AtomPicker;
import cz.caver.gui.pick.StructureElementPickManager;
import cz.caver.gui.pick.StructureElementPicker;
import cz.caver.measurement.Measurement;
import cz.caver.measurement.MeasurementListener;
import cz.caver.measurement.MeasurementManager;
import cz.caver.measurement.MeasurementType;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.pick.PickManager;
import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * 
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
@ConvertAsProperties(
        dtd = "-//cz.caver.gui.meassurement//Meassurement//EN",
        autostore = false)
@TopComponent.Description(preferredID = "MeasurementTopComponent", iconBase = "resources/measurement.png",
        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "tools", openAtStartup = false)
@ActionID(category = "Structure", id = "cz.caver.gui.measurement.MeasurementTopComponent")
@ActionReference(path = "Menu/Structure", position = 3332)
@TopComponent.OpenActionRegistration(
        displayName = "#CTL_MeasurementAction",
        preferredID = "MeasurementTopComponent")
@Messages({
    "CTL_MeasurementAction=Measurement",
    "CTL_MeasurementTopComponent=Measurement",
    "HINT_MeasurementTopComponent=Measurement"
})
public final class MeasurementTopComponent extends TopComponent implements MeasurementListener, MeasurementGraphListener {

    private static final java.awt.Color INACTIVE_COLOR = Color.LIGHT_GRAY;
    
    private StructureController structureController;
    private MeasurementManager measurementManager;
    private PickManager pickManager;
    private StructureElementPickManager structureElementPickManager;
    
    private SelectableGroup group = new SelectableGroup();
    private Map<Measurement, MeasurementPanel> measurementPanels = new HashMap<>();

    public MeasurementTopComponent() {
        initComponents();
        setName(Bundle.CTL_MeasurementTopComponent());
        setToolTipText(Bundle.HINT_MeasurementTopComponent());
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        
        structureController = Lookup.getDefault().lookup(StructureController.class);
        measurementManager = Lookup.getDefault().lookup(MeasurementManager.class);
        pickManager = Lookup.getDefault().lookup(PickManager.class);
        structureElementPickManager = Lookup.getDefault().lookup(StructureElementPickManager.class);
        
        measurementManager.addMeasurementListener(this);
        
        MeasurementGraphController mgc = Lookup.getDefault().lookup(MeasurementGraphController.class);
        mgc.addMeasurementGraphListener(this);
        
        StructureElementPickManager sepm = Lookup.getDefault().lookup(StructureElementPickManager.class);
        sepm.addStructureElementPicker(aPicker);
        sepm.addStructureElementPicker(bPicker);
        sepm.addStructureElementPicker(cPicker);
        sepm.addStructureElementPicker(dPicker);
        
        aPicker.setEnabled(false);
        bPicker.setEnabled(false);
        cPicker.setEnabled(false);
        dPicker.setEnabled(false);
    }
    
    public Atom validateAtom(String atomText) {
        Structure structure = structureController.getFirstActiveDataItem();
        if (structure == null) {
            return null;
        }

        Set<StructureElement> structureElements = SelectionHelper.selectStructureElements(structure, CommandHelper.ATOM, atomText);
        Atom atom = null;
        if (structureElements.size() == 1) {
            atom = (Atom) structureElements.iterator().next();
        }
        
        return atom;
    }
    
    private void addMeasurement(MeasurementType type) {
        Measurement measurement = new Measurement(type);
        measurementManager.addMeasurement(measurement);
        // start pick
        schedulePick(aPicker);
    }
    
    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The content of
     * this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        measurementsPanel = new javax.swing.JPanel();
        atomsPanel = new javax.swing.JPanel();
        aLabel = new javax.swing.JLabel();
        bLabel = new javax.swing.JLabel();
        cLabel = new javax.swing.JLabel();
        dLabel = new javax.swing.JLabel();
        aPicker = new cz.caver.gui.pick.AtomPicker();
        bPicker = new cz.caver.gui.pick.AtomPicker();
        cPicker = new cz.caver.gui.pick.AtomPicker();
        dPicker = new cz.caver.gui.pick.AtomPicker();
        jToolBar1 = new javax.swing.JToolBar();
        distanceButton = new javax.swing.JButton();
        angleButton = new javax.swing.JButton();
        dihedralButton = new javax.swing.JButton();

        jScrollPane1.setBorder(null);

        measurementsPanel.setBackground(new java.awt.Color(255, 255, 255));
        measurementsPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                measurementsPanelMouseClicked(evt);
            }
        });
        measurementsPanel.setLayout(new javax.swing.BoxLayout(measurementsPanel, javax.swing.BoxLayout.Y_AXIS));
        jScrollPane1.setViewportView(measurementsPanel);

        atomsPanel.setBorder(javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.atomsPanel.border.outsideBorder.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Dialog", 0, 12), Color.CAVER_DARK_BLUE), javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1))); // NOI18N
        atomsPanel.setLayout(new java.awt.GridLayout(2, 4, 2, 0));

        aLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        org.openide.awt.Mnemonics.setLocalizedText(aLabel, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.aLabel.text")); // NOI18N
        atomsPanel.add(aLabel);

        bLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        org.openide.awt.Mnemonics.setLocalizedText(bLabel, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.bLabel.text")); // NOI18N
        atomsPanel.add(bLabel);

        cLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        org.openide.awt.Mnemonics.setLocalizedText(cLabel, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.cLabel.text")); // NOI18N
        atomsPanel.add(cLabel);

        dLabel.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        org.openide.awt.Mnemonics.setLocalizedText(dLabel, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.dLabel.text")); // NOI18N
        atomsPanel.add(dLabel);

        aPicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                aPickerStructureElementChanged(evt);
            }
        });
        atomsPanel.add(aPicker);

        bPicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                bPickerStructureElementChanged(evt);
            }
        });
        atomsPanel.add(bPicker);

        cPicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                cPickerStructureElementChanged(evt);
            }
        });
        atomsPanel.add(cPicker);

        dPicker.addStructureElementDataListener(new cz.caver.gui.pick.StructureElementDataListener() {
            public void structureElementChanged(java.util.EventObject evt) {
                dPickerStructureElementChanged(evt);
            }
        });
        atomsPanel.add(dPicker);

        jToolBar1.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        jToolBar1.setFloatable(false);
        jToolBar1.setRollover(true);

        org.openide.awt.Mnemonics.setLocalizedText(distanceButton, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.distanceButton.text")); // NOI18N
        distanceButton.setFocusable(false);
        distanceButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        distanceButton.setMargin(new java.awt.Insets(1, 3, 1, 3));
        distanceButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        distanceButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                distanceButtonActionPerformed(evt);
            }
        });
        jToolBar1.add(distanceButton);

        org.openide.awt.Mnemonics.setLocalizedText(angleButton, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.angleButton.text")); // NOI18N
        angleButton.setFocusable(false);
        angleButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        angleButton.setMargin(new java.awt.Insets(1, 3, 1, 3));
        angleButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        angleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                angleButtonActionPerformed(evt);
            }
        });
        jToolBar1.add(angleButton);

        org.openide.awt.Mnemonics.setLocalizedText(dihedralButton, org.openide.util.NbBundle.getMessage(MeasurementTopComponent.class, "MeasurementTopComponent.dihedralButton.text")); // NOI18N
        dihedralButton.setFocusable(false);
        dihedralButton.setHorizontalTextPosition(javax.swing.SwingConstants.CENTER);
        dihedralButton.setMargin(new java.awt.Insets(1, 3, 1, 3));
        dihedralButton.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);
        dihedralButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                dihedralButtonActionPerformed(evt);
            }
        });
        jToolBar1.add(dihedralButton);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1)
            .addComponent(atomsPanel, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 304, Short.MAX_VALUE)
            .addComponent(jToolBar1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jToolBar1, javax.swing.GroupLayout.PREFERRED_SIZE, 25, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 297, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(atomsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void measurementsPanelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_measurementsPanelMouseClicked
        measurementManager.clearMeasurementSelection();
        group.clearSelection();
    }//GEN-LAST:event_measurementsPanelMouseClicked

    private void distanceButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_distanceButtonActionPerformed
        addMeasurement(MeasurementType.DISTANCE);
    }//GEN-LAST:event_distanceButtonActionPerformed

    private void angleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_angleButtonActionPerformed
        addMeasurement(MeasurementType.ANGLE);
    }//GEN-LAST:event_angleButtonActionPerformed

    private void dihedralButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_dihedralButtonActionPerformed
        addMeasurement(MeasurementType.DIHEDRAL_ANGLE);
    }//GEN-LAST:event_dihedralButtonActionPerformed

    private void aPickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_aPickerStructureElementChanged
        Measurement measurement = measurementManager.getSelectedMeasurement();
        if (measurement == null) {
            return;
        }
        measurement.setAtom(0, aPicker.getElement());
        measurementManager.updateMeasurement(measurement);
    }//GEN-LAST:event_aPickerStructureElementChanged

    private void bPickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_bPickerStructureElementChanged
        Measurement measurement = measurementManager.getSelectedMeasurement();
        if (measurement == null) {
            return;
        }
        measurement.setAtom(1, bPicker.getElement());
        measurementManager.updateMeasurement(measurement);
    }//GEN-LAST:event_bPickerStructureElementChanged

    private void cPickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_cPickerStructureElementChanged
        Measurement measurement = measurementManager.getSelectedMeasurement();
        if (measurement == null) {
            return;
        }
        measurement.setAtom(2, cPicker.getElement());
        measurementManager.updateMeasurement(measurement);
    }//GEN-LAST:event_cPickerStructureElementChanged

    private void dPickerStructureElementChanged(java.util.EventObject evt) {//GEN-FIRST:event_dPickerStructureElementChanged
        Measurement measurement = measurementManager.getSelectedMeasurement();
        if (measurement == null) {
            return;
        }
        measurement.setAtom(3, dPicker.getElement());
        measurementManager.updateMeasurement(measurement);
    }//GEN-LAST:event_dPickerStructureElementChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel aLabel;
    private cz.caver.gui.pick.AtomPicker aPicker;
    private javax.swing.JButton angleButton;
    private javax.swing.JPanel atomsPanel;
    private javax.swing.JLabel bLabel;
    private cz.caver.gui.pick.AtomPicker bPicker;
    private javax.swing.JLabel cLabel;
    private cz.caver.gui.pick.AtomPicker cPicker;
    private javax.swing.JLabel dLabel;
    private cz.caver.gui.pick.AtomPicker dPicker;
    private javax.swing.JButton dihedralButton;
    private javax.swing.JButton distanceButton;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JToolBar jToolBar1;
    private javax.swing.JPanel measurementsPanel;
    // End of variables declaration//GEN-END:variables

    @Override
    public void componentOpened() {
        // TODO add custom code on component opening
    }

    @Override
    public void componentClosed() {
        // TODO add custom code on component closing
    }

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
        // TODO store your settings
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
        // TODO read your settings according to their version
    }

    @Override
    public void measurementAdded(Measurement measurement) {
        MeasurementPanel panel = new MeasurementPanel(measurement);
        
        measurementPanels.put(measurement, panel);
        
        measurementsPanel.add(panel);
        measurementsPanel.revalidate();
        measurementsPanel.repaint();
        
        // selected newly added measurement
        measurementManager.selectMeasurement(measurement);
    }

    @Override
    public void measurementRemoved(Measurement measurement) {
        MeasurementPanel removed = measurementPanels.remove(measurement);
        
        measurementsPanel.remove(removed);
        measurementsPanel.revalidate();
        measurementsPanel.repaint();
        
        RenderingRefresher.requestRefresh();
    }

    @Override
    public void measurementChanged(Measurement measurement) {
        MeasurementPanel panel = measurementPanels.get(measurement);
        if (panel != null) {
            panel.update();
        }
        
        // selected measurement
        if (measurementManager.getSelectedMeasurement() == measurement) {
            update(measurement);
            if (cPicker.hasFocus()) {
                if (measurement.getTypeAtomCount() > 3) {
                    schedulePick(dPicker);
                } else {
                    clearAtomTextFieldsFocus();
                }
            }
            if (bPicker.hasFocus()) {
                if (measurement.getTypeAtomCount() > 2) {
                    schedulePick(cPicker);
                } else {
                    clearAtomTextFieldsFocus();
                }
            }
            if (aPicker.hasFocus()) {
                schedulePick(bPicker);
            }
        }
        
        RenderingRefresher.requestRefresh();
    }
    
    private void schedulePick(StructureElementPicker<?> picker) {
        picker.requestFocusInWindow();
        // workaround since cannot start pick from item picked event handler
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            structureElementPickManager.startPick(picker);
        });
    }

    @Override
    public void measurementSelectionChanged(Measurement measurement, boolean selected) {
        // selection
        if (!selected) {
            // clear selection
            group.clearSelection();
        } else {
            // select panel by measurement
            Selectable panel = measurementPanels.get(measurement);
            group.setSelected(panel);
        }
        
        // atom fields
        clearAtomTextFieldsFocus();
        if (selected) {
            update(measurement);
            aPicker.requestFocus();
        } else {
            disablePicker(aPicker);
            disablePicker(bPicker);
            disablePicker(cPicker);
            disablePicker(dPicker);
            if (structureElementPickManager.isPickActive()) {
                structureElementPickManager.finishPick();
            }
        }
    }
    
    private void disablePicker(AtomPicker picker) {
        picker.setElement(null);
        picker.setEnabled(false);
        picker.setIdentifierTextBackground(INACTIVE_COLOR);
    }
    
    private void clearAtomTextFieldsFocus() {
        // clear focus kept by atom text fields
        KeyboardFocusManager kfm = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Component owner = kfm.getFocusOwner();
        // TODO
        if (owner == aPicker || owner == bPicker || owner == cPicker || owner == dPicker) {
            kfm.clearFocusOwner();
        }
    }
    
    private void update(Measurement measurement) {
        int atomCount = measurement.getTypeAtomCount();
        Atom a = measurement.getAtom(0);
        Atom b = measurement.getAtom(1);
        Atom c = (atomCount > 2) ? measurement.getAtom(2) : null;
        Atom d = (atomCount > 3) ? measurement.getAtom(3) : null;

        aPicker.setElement(a);
        bPicker.setElement(b);
        cPicker.setElement(c);
        dPicker.setElement(d);

        updatePickerBackground(aPicker, a);
        updatePickerBackground(bPicker, b);
        aPicker.setEnabled(true);
        bPicker.setEnabled(true);

        // angle
        if (atomCount > 2) {
            cPicker.setEnabled(true);
            updatePickerBackground(cPicker, c);
        }
        
        // dihedral angle
        if (atomCount > 3) {
            dPicker.setEnabled(true);
            updatePickerBackground(dPicker, d);
        }
    }
    
    private void updatePickerBackground(StructureElementPicker<Atom> picker, Atom atom) {
        picker.setIdentifierTextBackground(atom != null
                ? StructureElementPicker.VALID_BACKGROUND : StructureElementPicker.EMPTY_BACKGROUND);
    }

    @Override
    public void measurementGraphChanged(Measurement measurement) {
        // update only panels with present measurements
        // event might be dispatched right before measurement removal
        measurementPanels.entrySet().stream()
                .filter(mp -> measurementManager.hasMeasurement(mp.getKey()))
                .forEach(mp -> {
            mp.getValue().update();
        });
    }
    
}
