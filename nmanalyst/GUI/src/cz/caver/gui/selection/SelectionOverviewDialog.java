package cz.caver.gui.selection;

import com.caversoft.core.math.utilities.MathUtilities;
import cz.caver.controller.selection.GlobalSelection;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.util.Comparator;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.TransferHandler;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SelectionOverviewDialog extends javax.swing.JDialog {

    static final String CAVER_ICON = "/resources/caver_icon.png";
    
    private GlobalSelection selection = null;
    
    /**
     * Creates new form SelectionOverviewDialog
     */
    public SelectionOverviewDialog(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        
        initComponents();
        
        // TODO init from designer when Class<?> can be generates
        DefaultTableModel model = new DefaultTableModel(
                new Object [][] {},
                new String [] {
                    "Element", "Identifier", "Chain", "Structure"
                }) {
            Class<?>[] types = new Class<?>[] {
                String.class, Object.class, String.class, String.class
            };

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return types[columnIndex];
            }

            @Override
            public boolean isCellEditable(int rowIndex, int columnIndex) {
                return false;
            }
        };

        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
        sorter.setComparator(1, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                int n1 = Integer.MIN_VALUE;
                if (o1 instanceof Atom) {
                    n1 = ((Atom) o1).getSerialNumber();
                } else if (o1 instanceof Residue) {
                    n1 = ((Residue) o1).getSequenceNumber();
                }
                
                int n2 = Integer.MIN_VALUE;
                if (o2 instanceof Atom) {
                    n2 = ((Atom) o2).getSerialNumber();
                } else if (o2 instanceof Residue) {
                    n2 = ((Residue) o2).getSequenceNumber();
                }
                
                return Integer.compare(n1, n2);
            }
        });
        
        elementsTable.setModel(model);
        elementsTable.setRowSorter(sorter);
        elementsTable.setTransferHandler(new TransferHandler() {
            @Override
            protected Transferable createTransferable(JComponent c) {
                return createElementsStringSelection();
            }

            @Override
            public int getSourceActions(JComponent c) {
                return COPY;
            }
        });
        
        setIconImage(new ImageIcon(getClass().getResource(CAVER_ICON)).getImage());
        setLocationRelativeTo(parent);
    }

    /**
     * Sets all atoms and residues from the selection.
     * @param selection 
     */
    public void setSelection(GlobalSelection selection) {
        this.selection = selection;
        
        setTitle(selection.getName());

        DefaultTableModel model = (DefaultTableModel) elementsTable.getModel();
        model.setRowCount(0);
        
        // list all residues to the GUI
        if (residuesCheckbox.isSelected()) {
            for (Residue residue : selection.getResidues()) {
                model.addRow(new Object[] {
                    "residue",
                    residue,
                    residue.getChain().getIdentifier(),
                    residue.getStructure().getName()
                });
            }
        }
        
        residuesNumberLabel.setText(Integer.toString(selection.getResidues().size()));
        
        // list atoms to the GUI
        if (atomsCheckbox.isSelected()) {
            for (Atom atom : selection.getAtoms()) {
                model.addRow(new Object[] {
                    "atom",
                    atom,
                    atom.getChain().getIdentifier(),
                    atom.getStructure().getName()
                });
            }
        }
        
        atomsNumberLabel.setText(Integer.toString(selection.getAtomCount()));
    }

    private StringSelection createElementsStringSelection() {
        if (elementsTable.getRowCount() == 0) {
            return new StringSelection("");
        }
        
        DefaultTableModel model = (DefaultTableModel) elementsTable.getModel();
        int[] rows = elementsTable.getSelectedRows();
        if (rows.length == 0) {
            rows = MathUtilities.rangeClosed(0, elementsTable.getRowCount() - 1);
        }

        StringBuilder sb = new StringBuilder();
        // append columns
        if (copyColumnsCheck.isSelected()) {
            sb.append("Element\t");
            sb.append("Number\t");
            sb.append("Identifier\t");
            sb.append("Chain\t");
            sb.append("Structure\n");
        }
        // append rows (sorted)
        for (int r : rows) {
            int mr = elementsTable.getRowSorter().convertRowIndexToModel(r);
            String type = (String) model.getValueAt(mr, 0);
            String element = model.getValueAt(mr, 1).toString().replace(' ', '\t');
            String chain = (String) model.getValueAt(mr, 2);
            String structure = (String) model.getValueAt(mr, 3);
            // append row
            sb.append(type);
            sb.append("\t");
            sb.append(element);
            sb.append("\t");
            sb.append(chain);
            sb.append("\t");
            sb.append(structure);
            sb.append("\n");
        }
        
        return new StringSelection(sb.toString());
    }
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        closeButton = new javax.swing.JButton();
        itemsPanelScroll = new javax.swing.JScrollPane();
        elementsTable = new javax.swing.JTable();
        atomsCheckbox = new javax.swing.JCheckBox();
        residuesCheckbox = new javax.swing.JCheckBox();
        jLabel1 = new javax.swing.JLabel();
        jLabel2 = new javax.swing.JLabel();
        residuesNumberLabel = new javax.swing.JLabel();
        atomsNumberLabel = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        clipboardButton = new javax.swing.JButton();
        copyColumnsCheck = new javax.swing.JCheckBox();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setMinimumSize(new java.awt.Dimension(431, 240));

        org.openide.awt.Mnemonics.setLocalizedText(closeButton, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.closeButton.text")); // NOI18N
        closeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                closeButtonActionPerformed(evt);
            }
        });

        itemsPanelScroll.setHorizontalScrollBarPolicy(javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        elementsTable.setAutoCreateRowSorter(true);
        elementsTable.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {

            },
            new String [] {

            }
        ));
        itemsPanelScroll.setViewportView(elementsTable);
        if (elementsTable.getColumnModel().getColumnCount() > 0) {
            elementsTable.getColumnModel().getColumn(0).setHeaderValue(org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.elementsTable.columnModel.title0")); // NOI18N
            elementsTable.getColumnModel().getColumn(1).setHeaderValue(org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.elementsTable.columnModel.title1")); // NOI18N
            elementsTable.getColumnModel().getColumn(2).setHeaderValue(org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.elementsTable.columnModel.title2")); // NOI18N
            elementsTable.getColumnModel().getColumn(3).setHeaderValue(org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.elementsTable.columnModel.title3")); // NOI18N
        }

        atomsCheckbox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(atomsCheckbox, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.atomsCheckbox.text")); // NOI18N
        atomsCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                atomsCheckboxActionPerformed(evt);
            }
        });

        residuesCheckbox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(residuesCheckbox, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.residuesCheckbox.text")); // NOI18N
        residuesCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                residuesCheckboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.jLabel1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.jLabel2.text")); // NOI18N

        residuesNumberLabel.setFont(residuesNumberLabel.getFont().deriveFont(residuesNumberLabel.getFont().getStyle() | java.awt.Font.BOLD));
        org.openide.awt.Mnemonics.setLocalizedText(residuesNumberLabel, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.residuesNumberLabel.text")); // NOI18N

        atomsNumberLabel.setFont(atomsNumberLabel.getFont().deriveFont(atomsNumberLabel.getFont().getStyle() | java.awt.Font.BOLD));
        org.openide.awt.Mnemonics.setLocalizedText(atomsNumberLabel, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.atomsNumberLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.jLabel3.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(clipboardButton, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.clipboardButton.text")); // NOI18N
        clipboardButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                clipboardButtonActionPerformed(evt);
            }
        });

        copyColumnsCheck.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(copyColumnsCheck, org.openide.util.NbBundle.getMessage(SelectionOverviewDialog.class, "SelectionOverviewDialog.copyColumnsCheck.text")); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(itemsPanelScroll, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel2)
                            .addComponent(jLabel1))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(atomsNumberLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 58, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(residuesNumberLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 58, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(clipboardButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(closeButton))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(jLabel3)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(atomsCheckbox)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(residuesCheckbox))
                            .addComponent(copyColumnsCheck))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(atomsCheckbox)
                    .addComponent(residuesCheckbox)
                    .addComponent(jLabel3))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(itemsPanelScroll, javax.swing.GroupLayout.DEFAULT_SIZE, 180, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(copyColumnsCheck)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(closeButton)
                        .addComponent(clipboardButton))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel1)
                            .addComponent(residuesNumberLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jLabel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(atomsNumberLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void closeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_closeButtonActionPerformed
        setVisible(false);
    }//GEN-LAST:event_closeButtonActionPerformed

    private void atomsCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_atomsCheckboxActionPerformed
        setSelection(selection);
    }//GEN-LAST:event_atomsCheckboxActionPerformed

    private void residuesCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_residuesCheckboxActionPerformed
        setSelection(selection);
    }//GEN-LAST:event_residuesCheckboxActionPerformed

    private void clipboardButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_clipboardButtonActionPerformed
        StringSelection ess = createElementsStringSelection();
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(ess, null);
    }//GEN-LAST:event_clipboardButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JCheckBox atomsCheckbox;
    private javax.swing.JLabel atomsNumberLabel;
    private javax.swing.JButton clipboardButton;
    private javax.swing.JButton closeButton;
    private javax.swing.JCheckBox copyColumnsCheck;
    private javax.swing.JTable elementsTable;
    private javax.swing.JScrollPane itemsPanelScroll;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JCheckBox residuesCheckbox;
    private javax.swing.JLabel residuesNumberLabel;
    // End of variables declaration//GEN-END:variables
}
