package cz.caver.gui.measurement;

import com.caversoft.color.Color;
import com.caversoft.color.gui.ColorChooser;
import com.caversoft.color.gui.ColorableComponent;
import com.caversoft.core.gui.util.Selectable;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.algorithm.measurement.MeasurementComputations;
import cz.caver.measurement.Measurement;
import cz.caver.measurement.MeasurementManager;
import cz.caver.measurement.MeasurementType;
import cz.caver.renderer.util.MeasurementUtils;
import java.awt.event.MouseEvent;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The panel represents a measurement - distance, angle or dihedral angle.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public class MeasurementPanel extends javax.swing.JPanel implements Selectable {
    
    /**
     * Graph icon tool tips.
     */
    private static final String GRAPH_SHOW = "Show graph";
    private static final String GRAPH_INVALID = "Not enough atoms";
    private static final String GRAPH_MULTIPLE_STRUCTURES = "Two or more different structures";
    /**
     * Visibility icons.
     */
    private static final Icon visibleIcon = new ImageIcon(MeasurementPanel.class.getResource("/resources/visible.png"));
    private static final Icon invisibleIcon = new ImageIcon(MeasurementPanel.class.getResource("/resources/invisible.png"));
    /**
     * Graph icons.
     */
    private static final Icon graphVisibleIcon = new ImageIcon(MeasurementPanel.class.getResource("/resources/graph_on.png"));
    private static final Icon graphInvisibleIcon = new ImageIcon(MeasurementPanel.class.getResource("/resources/graph_off.png"));
    
    private MeasurementManager measurementManager = Lookup.getDefault().lookup(MeasurementManager.class);
    private MeasurementGraphController graphController = Lookup.getDefault().lookup(MeasurementGraphController.class);
    
    private Measurement measurement;
    private boolean selected;
    
    /**
     * Creates new form MeasurementPanel
     */
    public MeasurementPanel(Measurement measurement) {
        this.measurement = measurement;
        selected = false;
        
        initComponents();
        
        update();
    }
    
    @Override
    public boolean isSelected() {
        return selected;
    }

    @Override
    public void setSelected(boolean selected) {
        this.selected = selected;
        if (selected) {
            measurementPanel.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
            closeButton.setBackground(Color.LIGHT_ORANGE_BACKGROUND);
            //wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.CAVER_ORANGE));
        } else {
            measurementPanel.setBackground(Color.MEDIUM_GRAY);
            closeButton.setBackground(Color.MEDIUM_GRAY);
            //wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.CAVER_LIGHT_BLUE));
        }
    }
    
    private String getMeasurementText() {
        int atomCount = measurement.getTypeAtomCount();
        MeasurementType type = measurement.getType();
        
        Atom a0 = measurement.getAtom(0);
        Atom a1 = measurement.getAtom(1);
        Atom a2 = (atomCount > 2) ? measurement.getAtom(2) : null;
        Atom a3 = (atomCount > 3) ? measurement.getAtom(3) : null;
        
        Float value = null;
        StringBuilder text = new StringBuilder();
        if (type == MeasurementType.DISTANCE) {
            text.append("distance(");
            if (measurement.isValid()) {
                value = MeasurementUtils.distance(a0, a1); // take into account structure transformations
            }
        } else if (type == MeasurementType.ANGLE) {
            text.append("angle(");
            if (measurement.isValid()) {
                value = MeasurementUtils.angle(a0, a1, a2);
                value = MeasurementComputations.radToDeg(value);
            }
        } else {
            text.append("dihedral(");
            if (measurement.isValid()) {
                value = MeasurementUtils.dihedralAngle(a0, a1, a2, a3);
                value = MeasurementComputations.radToDeg(value);
            }
        }
        
        String valueText = (value != null) ? String.format("%.1f", value) : "";
        
        for (int i = 0; i < atomCount; i++) {
            Atom a = measurement.getAtom(i);
            if (a != null) {
                text.append(a.getChain().getIdentifier())
                        .append(":")
                        .append(a.getSerialNumber())
                        .append(a.getName());
            } else {
                text.append("?");
            }
            if (i < atomCount - 1) {
                text.append(", ");
            }
        }
        
        text.append(") = ");
        text.append(valueText);
        text.append(type.getUnit());
        
        return text.toString();
    }
    
    public final void update() {
        nameLabel.setText(getMeasurementText());
        visibleSwitch.setIcon(measurement.isVisible() ? visibleIcon : invisibleIcon);
        colorSwitch.setBackground(measurement.getColor().toColor());
        
        // graph
        boolean valid = measurement.isValid();
        boolean graph = measurement.equals(graphController.getMeasurement());
        if (valid) {
            // check same structure
            Structure s = measurement.getAtom(0).getStructure();
            valid = measurement.getAtoms().stream()
                    .allMatch(a -> a.getStructure().equals(s));
            if (valid) {
                graphSwitch.setToolTipText(GRAPH_SHOW);
            } else {
                graphSwitch.setToolTipText(GRAPH_MULTIPLE_STRUCTURES);
            }
        } else {
            graphSwitch.setToolTipText(GRAPH_INVALID);
        }
        graphSwitch.setEnabled(valid);
        graphSwitch.setIcon(graph ? graphVisibleIcon : graphInvisibleIcon);
        
        repaint();
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        wrapperPanel = new javax.swing.JPanel();
        measurementPanel = new javax.swing.JPanel();
        closeButton = new javax.swing.JButton();
        nameLabel = new javax.swing.JLabel();
        visibleSwitch = new javax.swing.JLabel();
        colorSwitch = new javax.swing.JPanel();
        graphSwitch = new javax.swing.JLabel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 0, 0, 0));
        setMaximumSize(new java.awt.Dimension(2147483647, 24));
        setMinimumSize(new java.awt.Dimension(0, 24));
        setLayout(new java.awt.BorderLayout());

        wrapperPanel.setBackground(Color.LIGHT_GRAY);
        wrapperPanel.setBorder(javax.swing.BorderFactory.createLineBorder(Color.LIGHT_GRAY));

        measurementPanel.setBackground(Color.MEDIUM_GRAY);
        measurementPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        measurementPanel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                measurementPanelMousePressed(evt);
            }
        });

        closeButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/close.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(closeButton, org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.closeButton.text")); // NOI18N
        closeButton.setToolTipText(org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.closeButton.toolTipText")); // NOI18N
        closeButton.setMaximumSize(new java.awt.Dimension(17, 17));
        closeButton.setMinimumSize(new java.awt.Dimension(17, 17));
        closeButton.setPreferredSize(new java.awt.Dimension(17, 17));
        closeButton.setVerifyInputWhenFocusTarget(false);
        closeButton.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        closeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        nameLabel.setFont(new java.awt.Font("Tahoma", 0, 10)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(nameLabel, org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.nameLabel.text")); // NOI18N
        nameLabel.setPreferredSize(new java.awt.Dimension(100, 17));
        nameLabel.setVerticalTextPosition(javax.swing.SwingConstants.BOTTOM);

        visibleSwitch.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/visible.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(visibleSwitch, org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.visibleSwitch.text")); // NOI18N
        visibleSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.visibleSwitch.toolTipText")); // NOI18N
        visibleSwitch.setMaximumSize(new java.awt.Dimension(18, 16));
        visibleSwitch.setMinimumSize(new java.awt.Dimension(18, 16));
        visibleSwitch.setPreferredSize(new java.awt.Dimension(18, 16));
        visibleSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                visibleSwitchMousePressed(evt);
            }
        });

        colorSwitch.setBorder(javax.swing.BorderFactory.createLineBorder(Color.DARK_GRAY));
        colorSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.colorSwitch.toolTipText")); // NOI18N
        colorSwitch.setMaximumSize(new java.awt.Dimension(13, 13));
        colorSwitch.setMinimumSize(new java.awt.Dimension(13, 13));
        colorSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                colorSwitchMouseClicked(evt);
            }
        });

        javax.swing.GroupLayout colorSwitchLayout = new javax.swing.GroupLayout(colorSwitch);
        colorSwitch.setLayout(colorSwitchLayout);
        colorSwitchLayout.setHorizontalGroup(
            colorSwitchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 11, Short.MAX_VALUE)
        );
        colorSwitchLayout.setVerticalGroup(
            colorSwitchLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 11, Short.MAX_VALUE)
        );

        graphSwitch.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/graph_off.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(graphSwitch, org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.graphSwitch.text")); // NOI18N
        graphSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(MeasurementPanel.class, "MeasurementPanel.graphSwitch.toolTipText")); // NOI18N
        graphSwitch.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                graphSwitchMouseClicked(evt);
            }
        });

        javax.swing.GroupLayout measurementPanelLayout = new javax.swing.GroupLayout(measurementPanel);
        measurementPanel.setLayout(measurementPanelLayout);
        measurementPanelLayout.setHorizontalGroup(
            measurementPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(measurementPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nameLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 169, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(colorSwitch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(4, 4, 4)
                .addComponent(graphSwitch)
                .addGap(3, 3, 3)
                .addComponent(visibleSwitch, javax.swing.GroupLayout.PREFERRED_SIZE, 16, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(3, 3, 3)
                .addComponent(closeButton, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(1, 1, 1))
        );
        measurementPanelLayout.setVerticalGroup(
            measurementPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(measurementPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                .addComponent(closeButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(colorSwitch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(visibleSwitch, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(nameLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(graphSwitch))
        );

        javax.swing.GroupLayout wrapperPanelLayout = new javax.swing.GroupLayout(wrapperPanel);
        wrapperPanel.setLayout(wrapperPanelLayout);
        wrapperPanelLayout.setHorizontalGroup(
            wrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(measurementPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        wrapperPanelLayout.setVerticalGroup(
            wrapperPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(wrapperPanelLayout.createSequentialGroup()
                .addComponent(measurementPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, 0))
        );

        add(wrapperPanel, java.awt.BorderLayout.CENTER);
    }// </editor-fold>//GEN-END:initComponents

    private void closeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButtonActionPerformed
        measurementManager.removeMeasurement(measurement);
    }//GEN-LAST:event_closeButtonActionPerformed

    private void visibleSwitchMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_visibleSwitchMousePressed
        if (evt.getButton() == MouseEvent.BUTTON1) {
            measurement.setVisible(!measurement.isVisible());
            measurementManager.updateMeasurement(measurement);
        }
    }//GEN-LAST:event_visibleSwitchMousePressed

    private void colorSwitchMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_colorSwitchMouseClicked
        if (evt.getButton() != MouseEvent.BUTTON1) {
            return;
        }
        
        ColorChooser dialog = new ColorChooser("Clip plane color", new ColorableComponent() {
            @Override
            public void applyColor(Color color) {
                measurement.setColor(color);
                measurementManager.updateMeasurement(measurement);
            }
        }, measurement.getColor().toColor());
        dialog.setVisible(true);

        if (dialog.getReturnStatus() == ColorChooser.RET_OK) {
            measurement.setColor(dialog.getColor());
            measurementManager.updateMeasurement(measurement);
        }
    }//GEN-LAST:event_colorSwitchMouseClicked

    private void measurementPanelMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_measurementPanelMousePressed
        if (evt.getButton() != MouseEvent.BUTTON1) {
            return;
        }
        
        boolean wasSelected = selected;
        if (!wasSelected) {
            measurementManager.selectMeasurement(measurement);
        } else {
            measurementManager.clearMeasurementSelection();
        }
    }//GEN-LAST:event_measurementPanelMousePressed

    private void graphSwitchMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_graphSwitchMouseClicked
        if (!graphSwitch.isEnabled()) {
            return;
        }
        
        // open and activate graph window
        TopComponent tc = WindowManager.getDefault().findTopComponent(MeasurementGraphTopComponent.ID);
        if (!tc.isOpened()) {
            tc.open();
        }
        tc.requestActive();
        
        // set current measurement
        graphController.setMeasurement(measurement);
    }//GEN-LAST:event_graphSwitchMouseClicked

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton closeButton;
    private javax.swing.JPanel colorSwitch;
    private javax.swing.JLabel graphSwitch;
    private javax.swing.JPanel measurementPanel;
    private javax.swing.JLabel nameLabel;
    private javax.swing.JLabel visibleSwitch;
    private javax.swing.JPanel wrapperPanel;
    // End of variables declaration//GEN-END:variables
    
}
