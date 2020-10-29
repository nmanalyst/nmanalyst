package cz.caver.gui.selection;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import com.caversoft.structure.controller.StructureController;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.DefaultComboBoxModel;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * Dialog configuring conversion from selection to new binding site.
 *
 * @author xsustr
 */
public class SelectionToActiveSiteDialog extends javax.swing.JDialog {

    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    /**
     * A return status code - returned if Cancel button has been pressed.
     */
    public static final int RET_CANCEL = 0;
    /**
     * A return status code - returned if OK button has been pressed.
     */
    public static final int RET_OK = 1;
    private int returnStatus;
    private DefaultComboBoxModel<GlobalSelection> selectionComboBoxModel;
    private DefaultComboBoxModel<Structure> structureComboBoxModel;
    private GlobalSelection selection;

    /**
     * Creates new form SelectionToActiveSiteDialog
     */
    public SelectionToActiveSiteDialog(GlobalSelection selection) {
        super(WindowManager.getDefault().getMainWindow(), true);
        initComponents();
        setIconImage(ImageUtilities.loadImage("resources/selection.png", true));

        selectionComboBoxModel = (DefaultComboBoxModel<GlobalSelection>) selectionComboBox.getModel();
        for (GlobalSelection sel : selectionController.getSelections()) {
            selectionComboBoxModel.addElement(sel);
        }
        if (selection != null) {
            selectionComboBoxModel.setSelectedItem(selection);
        } else {
            if (!selectionController.getActiveSelections().isEmpty()) {
                selectionComboBoxModel.setSelectedItem(selectionController.getActiveSelections().get(0));
            } else {
                if (!selectionController.getSelections().isEmpty()) {
                    selectionComboBoxModel.setSelectedItem(selectionController.getSelections().get(0));
                }
            }
        }
        // structures used in the selection are determined
        List<Structure> usedStructures = new ArrayList<>();
        for (Atom atom : selection.getAtoms()) {
            if (!usedStructures.contains(atom.getStructure())) {
                usedStructures.add(atom.getStructure());
            }
        }
        structureComboBoxModel = (DefaultComboBoxModel<Structure>) structureComboBox.getModel();
        for (Structure struct : structureController.getStructures()) {
            if (usedStructures.contains(struct)) {
                structureComboBoxModel.addElement(struct);
            }
        }

        // position is set
        Rectangle r = WindowManager.getDefault().getMainWindow().getBounds();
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
    }

    public GlobalSelection getSelection() {
        return selection;
    }

    /**
     * @return the return status of this dialog - RET_OK or RET_CANCEL
     */
    public int getReturnStatus() {
        return returnStatus;
    }

    public Structure getStructure() {
        return (Structure) structureComboBox.getSelectedItem();
        //return (Structure) structureComboBoxModel.getSelectedItem();
    }

    private void doClose(int retStatus) {
        selection = (GlobalSelection) selectionComboBoxModel.getSelectedItem();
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
        structureLabel = new javax.swing.JLabel();
        structureComboBox = new javax.swing.JComboBox<>();
        jSeparator1 = new javax.swing.JSeparator();
        cancelButton = new javax.swing.JButton();
        okButton = new javax.swing.JButton();
        selectionLabel = new javax.swing.JLabel();
        selectionComboBox = new javax.swing.JComboBox<GlobalSelection>();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle(org.openide.util.NbBundle.getMessage(SelectionToActiveSiteDialog.class, "SelectionToActiveSiteDialog.title")); // NOI18N
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                closeDialog(evt);
            }
        });

        structureLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(structureLabel, org.openide.util.NbBundle.getMessage(SelectionToActiveSiteDialog.class, "SelectionToActiveSiteDialog.structureLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(cancelButton, org.openide.util.NbBundle.getMessage(SelectionToActiveSiteDialog.class, "SelectionToActiveSiteDialog.cancelButton.text")); // NOI18N
        cancelButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cancelButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(okButton, org.openide.util.NbBundle.getMessage(SelectionToActiveSiteDialog.class, "SelectionToActiveSiteDialog.okButton.text")); // NOI18N
        okButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                okButtonActionPerformed(evt);
            }
        });

        selectionLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(selectionLabel, org.openide.util.NbBundle.getMessage(SelectionToActiveSiteDialog.class, "SelectionToActiveSiteDialog.selectionLabel.text")); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jSeparator1, javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(okButton, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cancelButton, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(selectionLabel)
                        .addGap(99, 99, 99)
                        .addComponent(selectionComboBox, 0, 185, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(structureLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(structureComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(selectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(selectionLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(structureLabel)
                    .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 2, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(cancelButton)
                    .addComponent(okButton))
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
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.ButtonGroup buttonGroup1;
    private javax.swing.JButton cancelButton;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JButton okButton;
    private javax.swing.JComboBox<GlobalSelection> selectionComboBox;
    private javax.swing.JLabel selectionLabel;
    private javax.swing.JComboBox<Structure> structureComboBox;
    private javax.swing.JLabel structureLabel;
    // End of variables declaration//GEN-END:variables
}
