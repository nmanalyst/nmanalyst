/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.controller.info;

import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.model.Gate;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.Structure;
import java.awt.Component;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

/**
 *
 * @author ondra
 */
public class ChannelInfoDialog extends javax.swing.JDialog {

    private Structure struct = null;
    
    /**
     * Creates new form ChannelInfoDialog
     */
    public ChannelInfoDialog(java.awt.Frame parent, Structure structure) {
        super(parent, false);
        initComponents();               
    
        this.struct = structure;
        
        // position is set
        Rectangle r = parent.getBounds();
        int x = r.x + (r.width - getSize().width) / 2;
        int y = r.y + (r.height - getSize().height) / 2;
        setLocation(x, y);
        
        
    }
    
    /**
     * 
     * @param channel 
     */
    public void setChannel(TunnelSnapshot channel) {
        
        if(channel == null)
            return;
        
        //this.setTitle(channel.getName());        
        
        // nastavim bottleneck
        this.widthValueLBL.setText(Float.toString(channel.getBottleneckRadius()));        
        // nastavim tooltip
        String toolTip = "<html>";
        for(int i = 0; i < channel.getSphereCount(); i++)
            toolTip += "gate " + (i+1) + " - " + channel.getSphere(i).w + "<br>";
        toolTip += "</html>";
        this.widthValueLBL.setToolTipText(toolTip);
        
        
        this.averageWidthValueLBL.setText(Float.toString(channel.getAverageWidth()));
        this.lengthValueLBL.setText(Integer.toString(channel.getSphereCount()));
        this.curvatureValueLBL.setText(Float.toString(channel.getCurvature()));
        
        // nastavim brany        
        this.setGates(channel, this.struct);
        
        // nastavim residua
        this.setResidues(channel, this.struct);        
        
        // nastavim atomy
        this.setAtoms(channel, this.struct);
    }
    
    /**
     * 
     * @param channel 
     */
    private void setResidues(TunnelSnapshot channel, Structure struct) {
        
        // get all residues which are on the boundary of the channel
        List<Residue> resids = new ArrayList<Residue>();
        
        for(Gate gate : channel.getGates()) {
            for(int i = 0; i < gate.getVertices().length; i++) {
                Residue residue = struct.getAtomBySerialNumber(gate.getVertices()[i]).getResidue();
                
                if(!resids.contains(residue))
                    resids.add(residue);
            }
        }
        
        // for each residue generate a control (label?)
        int counter = 0;
        for(Residue res : resids) {
            ResidueLabel lbl = new ResidueLabel(++counter, res);
            
            this.residuesP.add(lbl);                        
        }
        //this.scrollPane.invalidate();
    }
    
    /**
     * 
     * @param channel
     * @param struct 
     */
    private void setAtoms(TunnelSnapshot channel, Structure struct) {
        
        // get all residues which are on the boundary of the channel
        List<Atom> atoms = new ArrayList<Atom>();
        
        for(Gate gate : channel.getGates()) {
            for(int i = 0; i < gate.getVertices().length; i++) {
                Atom atom = struct.getAtomBySerialNumber(gate.getVertices()[i]);
                
                if(!atoms.contains(atom))
                    atoms.add(atom);
            }
        }
        
        // for each residue generate a control (label?)
        int counter = 0;
        for(Atom atom : atoms) {
            AtomLabel lbl = new AtomLabel(++counter, atom);
            
            this.atomsP.add(lbl);                        
        }
        //this.scrollPane.invalidate();
    }
    
    private void setGates(TunnelSnapshot channel, Structure struct) {
        
        // get all residues which are on the boundary of the channel
        List<List<Atom>> gates = new ArrayList<List<Atom>>();
        
        for(Gate gate : channel.getGates()) {
            List<Atom> gateA = new ArrayList<Atom>();
            for(int i = 0; i < gate.getVertices().length; i++) {
                Atom atom = struct.getAtomBySerialNumber(gate.getVertices()[i]);
                
                gateA.add(atom);                
            }
            
            gates.add(gateA);
        }
        
        // for each residue generate a control (label?)        
        for(int i = 0; i < gates.size(); i++) {
            GateLabel lbl = new GateLabel(i+1, channel.getSphere(i).w, gates.get(i));
            
            this.gatesP.add(lbl);                        
        }
        //this.scrollPane.invalidate();
    }
            
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        lengthLBL = new javax.swing.JLabel();
        lengthValueLBL = new javax.swing.JLabel();
        widthValueLBL = new javax.swing.JLabel();
        widthLBL = new javax.swing.JLabel();
        jButton1 = new javax.swing.JButton();
        averageWidthLBL = new javax.swing.JLabel();
        averageWidthValueLBL = new javax.swing.JLabel();
        curvatureValueLBL = new javax.swing.JLabel();
        curvatureLBL = new javax.swing.JLabel();
        scrollPane = new javax.swing.JScrollPane();
        residuesP = new javax.swing.JPanel();
        scrollPane1 = new javax.swing.JScrollPane();
        atomsP = new javax.swing.JPanel();
        scrollPane3 = new javax.swing.JScrollPane();
        gatesP = new javax.swing.JPanel();
        clearSelectionBTN = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setAlwaysOnTop(true);

        lengthLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.lengthLBL.text")); // NOI18N

        lengthValueLBL.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        lengthValueLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.lengthValueLBL.text")); // NOI18N

        widthValueLBL.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        widthValueLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.widthValueLBL.text")); // NOI18N

        widthLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.widthLBL.text")); // NOI18N

        jButton1.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.jButton1.text")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        averageWidthLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.averageWidthLBL.text")); // NOI18N

        averageWidthValueLBL.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        averageWidthValueLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.averageWidthValueLBL.text")); // NOI18N

        curvatureValueLBL.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        curvatureValueLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.curvatureValueLBL.text")); // NOI18N

        curvatureLBL.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.curvatureLBL.text")); // NOI18N

        scrollPane.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.scrollPane.border.title"))); // NOI18N

        residuesP.setLayout(new javax.swing.BoxLayout(residuesP, javax.swing.BoxLayout.Y_AXIS));
        scrollPane.setViewportView(residuesP);

        scrollPane1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.scrollPane1.border.title"))); // NOI18N

        atomsP.setLayout(new javax.swing.BoxLayout(atomsP, javax.swing.BoxLayout.Y_AXIS));
        scrollPane1.setViewportView(atomsP);

        scrollPane3.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.scrollPane3.border.title"))); // NOI18N

        gatesP.setLayout(new javax.swing.BoxLayout(gatesP, javax.swing.BoxLayout.Y_AXIS));
        scrollPane3.setViewportView(gatesP);

        clearSelectionBTN.setText(org.openide.util.NbBundle.getMessage(ChannelInfoDialog.class, "ChannelInfoDialog.clearSelectionBTN.text")); // NOI18N
        clearSelectionBTN.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                clearSelectionBTNActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(layout.createSequentialGroup()
                                .addGap(22, 22, 22)
                                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addGroup(layout.createSequentialGroup()
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(averageWidthLBL, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                            .addComponent(widthLBL, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                        .addGap(5, 5, 5)
                                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                            .addComponent(widthValueLBL, javax.swing.GroupLayout.PREFERRED_SIZE, 62, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addComponent(averageWidthValueLBL, javax.swing.GroupLayout.PREFERRED_SIZE, 62, javax.swing.GroupLayout.PREFERRED_SIZE))
                                        .addGap(1, 1, 1))
                                    .addGroup(layout.createSequentialGroup()
                                        .addComponent(lengthLBL, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(lengthValueLBL, javax.swing.GroupLayout.PREFERRED_SIZE, 62, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addGroup(layout.createSequentialGroup()
                                        .addComponent(curvatureLBL, javax.swing.GroupLayout.DEFAULT_SIZE, 82, Short.MAX_VALUE)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(curvatureValueLBL, javax.swing.GroupLayout.PREFERRED_SIZE, 62, javax.swing.GroupLayout.PREFERRED_SIZE))))
                            .addGroup(layout.createSequentialGroup()
                                .addContainerGap()
                                .addComponent(scrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 122, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(18, 18, 18)
                                .addComponent(scrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 122, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(18, 18, 18)
                        .addComponent(scrollPane, javax.swing.GroupLayout.PREFERRED_SIZE, 122, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addComponent(clearSelectionBTN)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jButton1)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(widthLBL)
                    .addComponent(widthValueLBL))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(averageWidthLBL)
                    .addComponent(averageWidthValueLBL))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lengthLBL)
                    .addComponent(lengthValueLBL))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(curvatureLBL)
                    .addComponent(curvatureValueLBL))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(scrollPane1, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 278, Short.MAX_VALUE)
                    .addComponent(scrollPane3, javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scrollPane, javax.swing.GroupLayout.Alignment.LEADING))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jButton1)
                    .addComponent(clearSelectionBTN))
                .addContainerGap())
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        this.setVisible(false);
    }//GEN-LAST:event_jButton1ActionPerformed

    /**
     * 
     * @param evt 
     */
    private void clearSelectionBTNActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_clearSelectionBTNActionPerformed
        this.clearSelection(this.atomsP);
        this.clearSelection(this.gatesP);
        this.clearSelection(this.residuesP);
    }//GEN-LAST:event_clearSelectionBTNActionPerformed

    /**
     * 
     */
    private void clearSelection(JPanel panel) {
        for(Component c : panel.getComponents()) {
            if(c instanceof ItemLabel) {
                ((ItemLabel)c).deselect();
            }
        }
    }
    
    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /*
         * Set the Nimbus look and feel
         */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /*
         * If Nimbus (introduced in Java SE 6) is not available, stay with the
         * default look and feel. For details see
         * http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException ex) {
            java.util.logging.Logger.getLogger(ChannelInfoDialog.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(ChannelInfoDialog.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(ChannelInfoDialog.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(ChannelInfoDialog.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /*
         * Create and display the dialog
         */
        //java.awt.EventQueue.invokeLater(new Runnable() {

//            public void run() {
//                ChannelInfoDialog dialog = new ChannelInfoDialog(new javax.swing.JFrame(), true);
//                dialog.addWindowListener(new java.awt.event.WindowAdapter() {
//
//                    @Override
//                    public void windowClosing(java.awt.event.WindowEvent e) {
//                        System.exit(0);
//                    }
//                });
//                dialog.setVisible(true);
//            }
       // });
    }
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel atomsP;
    private javax.swing.JLabel averageWidthLBL;
    private javax.swing.JLabel averageWidthValueLBL;
    private javax.swing.JButton clearSelectionBTN;
    private javax.swing.JLabel curvatureLBL;
    private javax.swing.JLabel curvatureValueLBL;
    private javax.swing.JPanel gatesP;
    private javax.swing.JButton jButton1;
    private javax.swing.JLabel lengthLBL;
    private javax.swing.JLabel lengthValueLBL;
    private javax.swing.JPanel residuesP;
    private javax.swing.JScrollPane scrollPane;
    private javax.swing.JScrollPane scrollPane1;
    private javax.swing.JScrollPane scrollPane3;
    private javax.swing.JLabel widthLBL;
    private javax.swing.JLabel widthValueLBL;
    // End of variables declaration//GEN-END:variables
}
