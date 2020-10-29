package cz.caver.gui.tunnel;

import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.*;
import org.openide.util.Lookup;

/**
 * Creates a new valid item (atom or residue) defining binding site.
 */
public class NewBindingSiteItemDialog extends javax.swing.JDialog {

    /**
     * A return status code - returned if Cancel button has been pressed.
     */
    public static final int RET_CANCEL = 0;
    /**
     * A return status code - returned if OK button has been pressed.
     */
    public static final int RET_OK = 1;
    private int returnStatus;
    private StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private DefaultComboBoxModel<Structure> structureComboBoxModel;
    private DefaultComboBoxModel<Chain> chainComboBoxModel;
    private List<StructureElement> items;

    public NewBindingSiteItemDialog(java.awt.Frame parent, boolean modal, Structure structure) {
        super(parent, modal);
        initComponents();

        // position is set
        Rectangle r = parent.getBounds();
        int x = r.x + (r.width - getSize().width) / 2;
        int y = r.y + (r.height - getSize().height) / 2;
        setLocation(x, y);

        returnStatus = RET_CANCEL;
        residueIdTextField.requestFocusInWindow();
        chainComboBoxModel = (DefaultComboBoxModel<Chain>) chainComboBox.getModel();
        structureComboBoxModel = (DefaultComboBoxModel<Structure>) structureComboBox.getModel();

        for (Structure struct : structureController.getStructures()) {
            structureComboBoxModel.addElement(struct);
        }
        structureComboBoxModel.setSelectedItem(structure);

        setAtomGUIEnabled(false);

        // close the dialog when Esc is pressed
        InputMap inputMap = getRootPane().getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "ok");
        ActionMap actionMap = getRootPane().getActionMap();

        actionMap.put("ok", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (okButton.isEnabled()) {
                    doClose(RET_OK);
                }
            }
        });

        actionMap.put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                doClose(RET_CANCEL);
            }
        });

        validateInput();
    }

    /**
     * @return the return status of this dialog - RET_OK or RET_CANCEL
     */
    public int getReturnStatus() {
        return returnStatus;
    }

    public List<StructureElement> getItems() {
        return items;
    }

    private void setResidueGUIEnabled(boolean enabled) {
        residueIdLabel.setEnabled(enabled);
        residueIdTextField.setEnabled(enabled);
    }

    private void setAtomGUIEnabled(boolean enabled) {
        atomIdLabel.setEnabled(enabled);
        atomIdTextField.setEnabled(enabled);
    }

    private void setResultLabel(String result, boolean valid) {
        //if (result.length() > 50) {
        resultLabel.setText("<html>" + result.replace("\n", "<br>") + "</html>");
        //} else {
        //    resultLabel.setText(result);
        //}
        if (valid) {
            resultLabel.setForeground(Color.CAVER_LIGHT_BLUE);
        } else {
            resultLabel.setForeground(Color.CAVER_ORANGE);
        }

        this.pack();
    }

    private Structure getStructure() {
        return (Structure) structureComboBoxModel.getSelectedItem();
    }

    private Chain getMolecule() {
        return (Chain) chainComboBoxModel.getSelectedItem();
    }

    private void validateInput() {
        items = new ArrayList<>();
        okButton.setEnabled(false);
        setResultLabel("", false);

        if (residueRadioButton.isSelected()) {
            List<String> idefs = Arrays.asList(residueIdTextField.getText().replace(" ", "").split("[,;]"));
            List<String> invalidIdefs = new ArrayList<>();
            List<String> validIdefs = new ArrayList<>();

            for (String s : idefs) {
                Residue foundResidue = null;
                int idef;
                try {
                    idef = Integer.parseInt(s);

                    for (Residue residue : getMolecule().getResidues()) {
                        if (residue.getSequenceNumber() == idef) {
                            foundResidue = residue;
                            break;
                        }
                    }
                } catch (NumberFormatException ex) {
                    invalidIdefs.add(s);
                    continue;
                }

                if (foundResidue == null) {
                    invalidIdefs.add(s);
                } else {
                    validIdefs.add(s);
                    items.add(foundResidue);
                }
            }

            if (validIdefs.size() == idefs.size()) {
                StringBuilder sb = new StringBuilder();
                for (Object residue : items) {
                    sb.append(((Residue) residue).toString()).append("\n");
                }
                setResultLabel(getStructure().getName() + ": \n" + sb.toString(), true);
                okButton.setEnabled(true);
            } else {
                StringBuilder sb = new StringBuilder();
                for (String invalid : invalidIdefs) {
                    sb.append(invalid).append("\n");
                }
                setResultLabel(String.format("Residue(s) with given parameters not found! %s", sb.toString()), false);
            }
        }

        if (atomRadioButton.isSelected()) {
            List<String> idefs = Arrays.asList(atomIdTextField.getText().replace(" ", "").split("[,;]"));
            List<String> invalidIdefs = new ArrayList<>();
            List<String> validIdefs = new ArrayList<>();

            for (String s : idefs) {
                int idef = -1;
                try {
                    idef = Integer.parseInt(s);
                } catch (NumberFormatException ex) {
                    invalidIdefs.add(s);
                    continue;
                }

                Atom atom = getMolecule().getAtom(idef);
                if (atom != null) {
                    validIdefs.add(s);
                    items.add(atom);
                } else {
                    invalidIdefs.add(s);
                }
            }


            if (validIdefs.size() == idefs.size()) {
                StringBuilder sb = new StringBuilder();
                for (Object obj : items) {
                    if (obj instanceof Atom) {
                        sb.append(String.format("%s [%s]", ((Atom) obj).toString(), ((Atom) obj).getResidue().toString())).append("\n");
                    }
                }
                setResultLabel(getStructure().getName() + ": \n" + sb.toString(), true);
                okButton.setEnabled(true);
            } else {
                StringBuilder sb = new StringBuilder();
                for (String invalid : invalidIdefs) {
                    sb.append(invalid).append("\n");
                }
                setResultLabel(String.format("Atom(s) with given ID not found! %s", sb.toString()), false);
            }
        }
    }

    private void doClose(int returnStatus) {
        this.returnStatus = returnStatus;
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

        bindingSiteItemButtonGroup = new javax.swing.ButtonGroup();
        jLabel1 = new javax.swing.JLabel();
        residueRadioButton = new javax.swing.JRadioButton();
        atomRadioButton = new javax.swing.JRadioButton();
        chainLabel = new javax.swing.JLabel();
        chainComboBox = new javax.swing.JComboBox<Chain>();
        residueIdLabel = new javax.swing.JLabel();
        residueIdTextField = new javax.swing.JTextField();
        atomIdLabel = new javax.swing.JLabel();
        atomIdTextField = new javax.swing.JTextField();
        resultTitleLabel = new javax.swing.JLabel();
        jSeparator1 = new javax.swing.JSeparator();
        cancelButton = new javax.swing.JButton();
        okButton = new javax.swing.JButton();
        searchButton = new javax.swing.JButton();
        structureComboBox = new javax.swing.JComboBox<Structure>();
        structureLabel = new javax.swing.JLabel();
        jScrollPane1 = new javax.swing.JScrollPane();
        resultLabel = new javax.swing.JLabel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setTitle(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.title")); // NOI18N
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                closeDialog(evt);
            }
        });

        jLabel1.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.jLabel1.text")); // NOI18N

        bindingSiteItemButtonGroup.add(residueRadioButton);
        residueRadioButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        residueRadioButton.setSelected(true);
        residueRadioButton.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.residueRadioButton.text")); // NOI18N
        residueRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                residueRadioButtonActionPerformed(evt);
            }
        });

        bindingSiteItemButtonGroup.add(atomRadioButton);
        atomRadioButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        atomRadioButton.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.atomRadioButton.text")); // NOI18N
        atomRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                atomRadioButtonActionPerformed(evt);
            }
        });

        chainLabel.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.chainLabel.text")); // NOI18N

        residueIdLabel.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.residueIdLabel.text")); // NOI18N

        residueIdTextField.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.residueIdTextField.text")); // NOI18N
        residueIdTextField.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                residueIdTextFieldActionPerformed(evt);
            }
        });

        atomIdLabel.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.atomIdLabel.text")); // NOI18N

        atomIdTextField.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.atomIdTextField.text")); // NOI18N
        atomIdTextField.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                atomIdTextFieldActionPerformed(evt);
            }
        });

        resultTitleLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        resultTitleLabel.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.resultTitleLabel.text")); // NOI18N

        cancelButton.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.cancelButton.text")); // NOI18N
        cancelButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cancelButtonActionPerformed(evt);
            }
        });

        okButton.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.okButton.text")); // NOI18N
        okButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                okButtonActionPerformed(evt);
            }
        });

        searchButton.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.searchButton.text")); // NOI18N
        searchButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                searchButtonActionPerformed(evt);
            }
        });

        structureComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                structureComboBoxActionPerformed(evt);
            }
        });

        structureLabel.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.structureLabel.text")); // NOI18N

        jScrollPane1.setBorder(null);

        resultLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        resultLabel.setText(org.openide.util.NbBundle.getMessage(NewBindingSiteItemDialog.class, "NewBindingSiteItemDialog.resultLabel.text")); // NOI18N
        jScrollPane1.setViewportView(resultLabel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(okButton, javax.swing.GroupLayout.PREFERRED_SIZE, 65, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cancelButton))
                    .addGroup(layout.createSequentialGroup()
                        .addGap(10, 10, 10)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jSeparator1)
                            .addGroup(layout.createSequentialGroup()
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(atomRadioButton)
                                    .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                        .addGroup(javax.swing.GroupLayout.Alignment.LEADING, layout.createSequentialGroup()
                                            .addComponent(chainLabel)
                                            .addGap(28, 28, 28)
                                            .addComponent(chainComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                        .addGroup(javax.swing.GroupLayout.Alignment.LEADING, layout.createSequentialGroup()
                                            .addComponent(structureLabel)
                                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                            .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 100, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                    .addComponent(residueRadioButton)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGap(21, 21, 21)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addGroup(layout.createSequentialGroup()
                                                .addComponent(residueIdLabel)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(residueIdTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 92, javax.swing.GroupLayout.PREFERRED_SIZE))
                                            .addGroup(layout.createSequentialGroup()
                                                .addComponent(atomIdLabel)
                                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                                .addComponent(atomIdTextField, javax.swing.GroupLayout.PREFERRED_SIZE, 91, javax.swing.GroupLayout.PREFERRED_SIZE))))
                                    .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 397, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addGap(0, 103, Short.MAX_VALUE))
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(searchButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(resultTitleLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jScrollPane1)))))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(structureLabel)
                    .addComponent(structureComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chainLabel)
                    .addComponent(chainComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(residueRadioButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(residueIdLabel)
                    .addComponent(residueIdTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(atomRadioButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(atomIdLabel)
                    .addComponent(atomIdTextField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 11, Short.MAX_VALUE)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(resultTitleLabel)
                    .addComponent(searchButton)
                    .addComponent(jScrollPane1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 63, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 7, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(cancelButton)
                    .addComponent(okButton))
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void residueRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_residueRadioButtonActionPerformed
        setAtomGUIEnabled(false);
        setResidueGUIEnabled(true);
    }//GEN-LAST:event_residueRadioButtonActionPerformed

    private void atomRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_atomRadioButtonActionPerformed
        setResidueGUIEnabled(false);
        setAtomGUIEnabled(true);
    }//GEN-LAST:event_atomRadioButtonActionPerformed

    private void atomIdTextFieldActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_atomIdTextFieldActionPerformed
    }//GEN-LAST:event_atomIdTextFieldActionPerformed

    private void okButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_okButtonActionPerformed
        doClose(RET_OK);
    }//GEN-LAST:event_okButtonActionPerformed

    private void cancelButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cancelButtonActionPerformed
        doClose(RET_CANCEL);
    }//GEN-LAST:event_cancelButtonActionPerformed

    private void closeDialog(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_closeDialog
        doClose(RET_CANCEL);
    }//GEN-LAST:event_closeDialog

    private void searchButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_searchButtonActionPerformed
        validateInput();
    }//GEN-LAST:event_searchButtonActionPerformed

    private void residueIdTextFieldActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_residueIdTextFieldActionPerformed
    }//GEN-LAST:event_residueIdTextFieldActionPerformed

    private void structureComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_structureComboBoxActionPerformed
        chainComboBoxModel.removeAllElements();
        // available chains are determined
        for (Chain molecule : getStructure().getChains()) {
            if (!molecule.hasNoAminoAcidResidue()) {
                chainComboBoxModel.addElement(molecule);
            }
        }
    }//GEN-LAST:event_structureComboBoxActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel atomIdLabel;
    private javax.swing.JTextField atomIdTextField;
    private javax.swing.JRadioButton atomRadioButton;
    private javax.swing.ButtonGroup bindingSiteItemButtonGroup;
    private javax.swing.JButton cancelButton;
    private javax.swing.JComboBox<Chain> chainComboBox;
    private javax.swing.JLabel chainLabel;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JButton okButton;
    private javax.swing.JLabel residueIdLabel;
    private javax.swing.JTextField residueIdTextField;
    private javax.swing.JRadioButton residueRadioButton;
    private javax.swing.JLabel resultLabel;
    private javax.swing.JLabel resultTitleLabel;
    private javax.swing.JButton searchButton;
    private javax.swing.JComboBox<Structure> structureComboBox;
    private javax.swing.JLabel structureLabel;
    // End of variables declaration//GEN-END:variables
}
