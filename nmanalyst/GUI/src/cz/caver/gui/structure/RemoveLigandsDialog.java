package cz.caver.gui.structure;

import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.controller.StructureController;
import cz.caver.gui.tunnel.ResidueTypePanel;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;

/**
 * Dialog configuring residues/ligands to be removed.
 *
 * @author xsustr
 */
public class RemoveLigandsDialog extends javax.swing.JDialog {

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    /**
     * A return status code - returned if Cancel button has been pressed.
     */
    public static final int RET_CANCEL = 0;
    /**
     * A return status code - returned if OK button has been pressed.
     */
    public static final int RET_OK = 1;
    private int returnStatus;
    private Collection<Structure> structures;

    public RemoveLigandsDialog(java.awt.Frame parent, boolean modal, Collection<Structure> structures) {
        super(parent, modal);
        initComponents();
        setTitle("Remove ligands from structure");
        setIconImage(ImageUtilities.loadImage("resources/selection.png", true));
        this.structures = structures;

        // position is set
        Rectangle r = parent.getBounds();
        int x = r.x + (r.width - getSize().width) / 2;
        int y = r.y + (r.height - getSize().height) / 2;
        setLocation(x, y);

        returnStatus = RET_CANCEL;

        // close the dialog when Esc is pressed
        InputMap inputMap = getRootPane().getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "ok");
        ActionMap actionMap = getRootPane().getActionMap();

        actionMap.put("ok", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                doClose(RET_OK);
            }
        });

        actionMap.put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                doClose(RET_CANCEL);
            }
        });

        refreshResidueTypeItems();
    }

    /**
     * Creates new form SelectionToActiveSiteDialog
     */
    public RemoveLigandsDialog(java.awt.Frame parent, boolean modal, Structure structure) {
        this(parent, modal, new HashSet<>(Arrays.asList(structure)));
    }

    /**
     * Checks, if residue type with given label is already present.
     *
     * @param label
     * @return
     */
    private boolean includeResidueTypePresent(String label) {
        boolean check = false;
        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
            if (rti.getLabel().equals(label)) {
                check = true;
            }
        }
        return check;
    }

    /**
     * Determines residue items included into channel computation.
     */
    private void refreshResidueTypeItems() {
        // all previous residue type items are removed
        includedResidueTypesPanel.removeAll();
        // if water residues are present in the structure
//        if (structure.getWaterResidueCount() > 0) {
//            includedResidueTypesPanel.add(new ResidueTypeItem("HOH", false));
//        }
        // if amino acids are presetn in the structure
//        if (structure.getAminoAcidResidueCount() > 0) {
//            includedResidueTypesPanel.add(new ResidueTypeItem("AA", true));
//        }
        for (Structure structure : this.structures) {
            
            String structIdef = (this.structures.size() > 1 ? structure.toString() + ":" : "");
            
            // if other residue types are present in the strucure
            if (structure.getResidueCount() > (structure.getAminoAcidResidueCount() + structure.getWaterResidueCount())) {
                for (Residue residue : structure.getResidues()) {
                    // if residue is not found in data manager and is not already present in the panel, it is added
                    if (((residue.isLigand()) || (!Chemistry.verifyResidue(residue.getIdentifier()))) && (!includeResidueTypePresent(structIdef + residue.getIdentifier()))) {
                        if (this.isDetailedList()) {
                            includedResidueTypesPanel.add(new ResidueTypePanel(structIdef + residue.toString(), true, residue.getChainSequenceIdef(), residue.getIdentifier()));
                        } else {
                            includedResidueTypesPanel.add(new ResidueTypePanel(structIdef + residue.getIdentifier(), true, residue.getChainSequenceIdef(), null));
                        }
                    }
                }
            }
        }
        includedResidueTypesPanel.revalidate();
        includedResidueTypesPanel.repaint();
    }

    public boolean isDetailedList() {
        return this.detailCheckBox.isSelected();
    }

    /**
     * Determines, which residue types are included into channel computation and
     * refreshes them int the channel controller.
     */
    public Set<String> getIncludedResidueTypeItems() {
        Set<String> includedResidueTypes = new HashSet<>();
        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
            if (rti.isSelected()) {
                includedResidueTypes.add(rti.getLabel());
            }
        }
        return includedResidueTypes;
    }
    
    /**
     * Determines, which residue types are included into channel computation and
     * refreshes them in the channel controller.
     */
    public Set<String> getIncludedResidueTypeItems(Structure structure) {
        Set<String> includedResidueTypes = new HashSet<>();
        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
            if (rti.isSelected()) {
                includedResidueTypes.add(rti.getLabel().replace(structure.toString() + ":", ""));
            }
        }
        return includedResidueTypes;
    }

    /**
     * @return the return status of this dialog - RET_OK or RET_CANCEL
     */
    public int getReturnStatus() {
        return returnStatus;
    }

    private void doClose(int retStatus) {
        returnStatus = retStatus;
        setVisible(false);
        dispose();
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        buttonGroup1 = new javax.swing.ButtonGroup();
        cancelButton = new javax.swing.JButton();
        okButton = new javax.swing.JButton();
        includedResidueTypesScrollPane = new javax.swing.JScrollPane();
        includedResidueTypesPanel = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        detailCheckBox = new javax.swing.JCheckBox();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                closeDialog(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(cancelButton, org.openide.util.NbBundle.getMessage(RemoveLigandsDialog.class, "RemoveLigandsDialog.cancelButton.text")); // NOI18N
        cancelButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cancelButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(okButton, org.openide.util.NbBundle.getMessage(RemoveLigandsDialog.class, "RemoveLigandsDialog.okButton.text")); // NOI18N
        okButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                okButtonActionPerformed(evt);
            }
        });

        includedResidueTypesScrollPane.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        includedResidueTypesPanel.setBackground(new java.awt.Color(255, 255, 255));
        includedResidueTypesPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        includedResidueTypesPanel.setLayout(new javax.swing.BoxLayout(includedResidueTypesPanel, javax.swing.BoxLayout.Y_AXIS));
        includedResidueTypesScrollPane.setViewportView(includedResidueTypesPanel);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(RemoveLigandsDialog.class, "RemoveLigandsDialog.jLabel1.text")); // NOI18N

        detailCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(detailCheckBox, org.openide.util.NbBundle.getMessage(RemoveLigandsDialog.class, "RemoveLigandsDialog.detailCheckBox.text_1")); // NOI18N
        detailCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                detailCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addComponent(detailCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 71, Short.MAX_VALUE)
                        .addComponent(okButton, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cancelButton, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jLabel1)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addComponent(includedResidueTypesScrollPane))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(includedResidueTypesScrollPane, javax.swing.GroupLayout.PREFERRED_SIZE, 161, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(cancelButton)
                    .addComponent(okButton)
                    .addComponent(detailCheckBox))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void okButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_okButtonActionPerformed
        doClose(RET_OK);
    }//GEN-LAST:event_okButtonActionPerformed

    private void cancelButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cancelButtonActionPerformed
        doClose(RET_CANCEL);
    }//GEN-LAST:event_cancelButtonActionPerformed

    private void closeDialog(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_closeDialog
        doClose(RET_CANCEL);
    }//GEN-LAST:event_closeDialog

    private void detailCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_detailCheckBoxActionPerformed
        this.refreshResidueTypeItems();
    }//GEN-LAST:event_detailCheckBoxActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.ButtonGroup buttonGroup1;
    private javax.swing.JButton cancelButton;
    private javax.swing.JCheckBox detailCheckBox;
    private javax.swing.JPanel includedResidueTypesPanel;
    private javax.swing.JScrollPane includedResidueTypesScrollPane;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JButton okButton;
    // End of variables declaration//GEN-END:variables
}
