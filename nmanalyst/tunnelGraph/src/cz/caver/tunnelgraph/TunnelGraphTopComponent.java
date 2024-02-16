package cz.caver.tunnelgraph;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.tunnelgraph.calculators.Param;
import cz.caver.tunnelgraph.chartpanel.TunnelChartPanel;
import cz.caver.tunnelgraph.settings.TunnelGraphSettingsController;
import cz.caver.tunnelgraph.tunnels.GraphTunnelEvent;
import cz.caver.tunnelgraph.tunnels.GraphTunnelListener;
import cz.caver.tunnelgraph.tunnels.TunnelGraphController;
import cz.caver.tunnelgraph.types.GraphTypeItem;
import cz.caver.tunnelgraph.types.GraphType;
import cz.caver.tunnelgraph.util.GraphUtils;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.jfree.chart.plot.XYPlot;
import org.jfree.data.xy.XYDataset;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;

/**
 * Tunnel graph main window
 */
@ConvertAsProperties(dtd = "-//cz.caver.tunnelgraph//TunnelGraph//EN", autostore = false)
//@TopComponent.Description(preferredID = "TunnelGraphTopComponent", iconBase = "resources/graph.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "visualization", openAtStartup = false, position = 20)
//@ActionID(category = "Window", id = "cz.caver.tunnelgraph.TunnelGraphTopComponent")
//@ActionReference(path = "Menu/Tunnel", position = 31)
//@TopComponent.OpenActionRegistration(displayName = "#CTL_TunnelGraphAction", preferredID = "TunnelGraphTopComponent")
@NbBundle.Messages({
    "CTL_TunnelGraphAction=Graph",
    "CTL_TunnelGraphTopComponent=Tunnel Graph",
    "HINT_TunnelGraphTopComponent=Tunnel Graph window"
})
public final class TunnelGraphTopComponent extends TopComponent implements GraphTunnelListener {

    private static final float IMAGE_DPI = 300.0f;
    
    private Log log = new Log(TunnelGraphTopComponent.class);
    
    //private static final Logger log = new Logger(TunnelGraphTopComponent.class.getName());
    private final TunnelGraphController graphController;
    private TunnelGraphSettingsController settingController;
    private final Graph2DPanel graph2D;
    private final Graph3DPanel graph3D;
    private boolean isActive = false;

    public TunnelGraphTopComponent() {
        graphController = Lookup.getDefault().lookup(TunnelGraphController.class);
        settingController = Lookup.getDefault().lookup(TunnelGraphSettingsController.class);

        initComponents();
        setName(Bundle.CTL_TunnelGraphTopComponent());
        setToolTipText(Bundle.HINT_TunnelGraphTopComponent());
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.FALSE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.FALSE);

        graph2D = new Graph2DPanel();
        graph2D.setAlignmentY(JPanel.LEFT_ALIGNMENT);
        graph3D = new Graph3DPanel();
        graph3D.setAlignmentY(JPanel.LEFT_ALIGNMENT);

        graphPanel.add(graph2D);
        graphPanel.add(graph3D);
        show2D();

        this.settingsLabel.setVisible(false);
        this.jPanel5.setVisible(false);

        this.graph2DRadioButton.setVisible(false);
        this.graph3DRadioButton.setVisible(false);

        showSettings(false);

        this.setExportGUI(false);
        
        init();
    }
    
    private void setExportGUI(boolean state) {
        this.saveBTN.setEnabled(state);
        this.exportBTN.setEnabled(state);
    }

    private void init() {
        graphController.addListener(this);
    }

    /**
     *
     * @return
     */
    private GraphPanel getActivePanel() {
        if (this.graph2D.isVisible()) {
            return this.graph2D;
        } else if (this.graph3D.isVisible()) {
            return this.graph3D;
        }

        return null;
    }

    private void switchGraphType(GraphType type) {
        switch (type) {
            case TUNNEL_PROFILES:
                this.show2D();
                break;
            case TUNNEL_BOTTLENECK:
                // TODO:
                break;
            case HEAT_MAP:
                this.show3D();
                break;
        }
    }

    @Override
    public void tunnelAdded(GraphTunnelEvent event) {
        if (!graphController.getTunnels().isEmpty() && !isActive) {
            activate();
        }
    }

    /**
     *
     */
    private void setStaticGraphTypes() {
        this.graphTypeCB.removeAllItems();

        this.graphTypeCB.addItem(new GraphTypeItem(GraphType.TUNNEL_PROFILES, "Tunnel Profiles"));
        //this.graphTypeCB.addItem(new GraphTypeComboItem(GraphTypes.TUNNEL_BOTTLENECK, "Tunnel Bottleneck"));
    }

    /**
     *
     */
    private void setDynamicGraphTypes() {
        this.graphTypeCB.removeAllItems();

        this.graphTypeCB.addItem(new GraphTypeItem(GraphType.TUNNEL_PROFILES, "Tunnel Profiles"));
        //this.graphTypeCB.addItem(new GraphTypeComboItem(GraphTypes.TUNNEL_BOTTLENECK, "Tunnel Bottlenecks"));
        this.graphTypeCB.addItem(new GraphTypeItem(GraphType.HEAT_MAP, "Heat Map"));
    }

    /**
     * Show static or dynamic graphs, based on snapshots in current molecule
     * whose tunnels are currently shown.
     */
    public void activate() {
        isActive = true;

        this.setExportGUI(true);
        
        if (graphController.getCurrentStruture().isDynamic()) {
            this.setDynamicGraphTypes();
            //graphTypePanel.setVisible(true);

            graph2DRadioButton.setEnabled(true);
            graph3DRadioButton.setEnabled(true);

            if (graph3DRadioButton.isSelected()) {
                show3D();
            } else {
                graph2DRadioButton.setSelected(true);
                show2D();
            }
        } else {
            this.setStaticGraphTypes();
            //graphTypePanel.setVisible(false);
            show2D();
        }
    }

    @Override
    public void tunnelRemoved(GraphTunnelEvent event) {
        if (graphController.getTunnels().isEmpty()) {
            isActive = false;
            this.setExportGUI(false);
            graph2DRadioButton.setEnabled(false);
            graph3DRadioButton.setEnabled(false);
        }
    }

    @Override
    public void tunnelChanged(GraphTunnelEvent event) {
    }

    public boolean clearGraph() {
        if (JOptionPane.showConfirmDialog(this, "Do you really want to delete the graph?", "Question",
                JOptionPane.YES_NO_OPTION) != JOptionPane.OK_OPTION) {
            return false;
        }
        Structure structure = graphController.getCurrentStruture();
        if (structure != null) {
            graphController.removeStructure(structure);
        }

        for (int i = graph2D.getDataSetCollection().size() - 1; i >= 0; i--) {
            graph2D.getDataSetCollection().removeDataSet(i);
        }
        revalidate();
        repaint();

        return true;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        graphTypeButtonGroup = new javax.swing.ButtonGroup();
        jFrame1 = new javax.swing.JFrame();
        layeredPane = new cz.caver.tunnelgraph.TunnelGraphLayeredPane();
        jPanel2 = new javax.swing.JPanel();
        graphTypePanel = new javax.swing.JPanel();
        graph2DRadioButton = new javax.swing.JRadioButton();
        graph3DRadioButton = new javax.swing.JRadioButton();
        graphTypeCB = new javax.swing.JComboBox<>();
        saveBTN = new javax.swing.JButton();
        exportBTN = new javax.swing.JButton();
        graphScrollPane = new javax.swing.JScrollPane();
        graphPanel = new javax.swing.JPanel();
        jPanel1 = new javax.swing.JPanel();
        jPanel3 = new javax.swing.JPanel();
        settingsLabel = new javax.swing.JLabel();
        jPanel4 = new javax.swing.JPanel();
        jPanel5 = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jCheckBox1 = new javax.swing.JCheckBox();
        jLabel6 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jCheckBox2 = new javax.swing.JCheckBox();
        jPanel6 = new javax.swing.JPanel();

        javax.swing.GroupLayout jFrame1Layout = new javax.swing.GroupLayout(jFrame1.getContentPane());
        jFrame1.getContentPane().setLayout(jFrame1Layout);
        jFrame1Layout.setHorizontalGroup(
            jFrame1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 400, Short.MAX_VALUE)
        );
        jFrame1Layout.setVerticalGroup(
            jFrame1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 300, Short.MAX_VALUE)
        );

        setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.LINE_AXIS));

        jPanel2.setLayout(new javax.swing.BoxLayout(jPanel2, javax.swing.BoxLayout.PAGE_AXIS));

        graphTypePanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 10, 5, 5));
        graphTypePanel.setAlignmentX(0.0F);
        graphTypePanel.setMaximumSize(new java.awt.Dimension(32000, 33));

        graphTypeButtonGroup.add(graph2DRadioButton);
        graph2DRadioButton.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(graph2DRadioButton, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.graph2DRadioButton.text")); // NOI18N
        graph2DRadioButton.setEnabled(false);
        graph2DRadioButton.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                graph2DRadioButtonItemStateChanged(evt);
            }
        });
        graph2DRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                graph2DRadioButtonActionPerformed(evt);
            }
        });

        graphTypeButtonGroup.add(graph3DRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(graph3DRadioButton, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.graph3DRadioButton.text")); // NOI18N
        graph3DRadioButton.setEnabled(false);
        graph3DRadioButton.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                graph3DRadioButtonItemStateChanged(evt);
            }
        });

        graphTypeCB.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                graphTypeCBActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(saveBTN, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.saveBTN.text")); // NOI18N
        saveBTN.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveBTNActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(exportBTN, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.exportBTN.text")); // NOI18N
        exportBTN.setActionCommand(org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.exportBTN.actionCommand")); // NOI18N
        exportBTN.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exportBTNActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout graphTypePanelLayout = new javax.swing.GroupLayout(graphTypePanel);
        graphTypePanel.setLayout(graphTypePanelLayout);
        graphTypePanelLayout.setHorizontalGroup(
            graphTypePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(graphTypePanelLayout.createSequentialGroup()
                .addComponent(graph2DRadioButton, javax.swing.GroupLayout.PREFERRED_SIZE, 70, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(graph3DRadioButton, javax.swing.GroupLayout.PREFERRED_SIZE, 80, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(graphTypeCB, javax.swing.GroupLayout.PREFERRED_SIZE, 147, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(saveBTN)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(exportBTN)
                .addContainerGap(105, Short.MAX_VALUE))
        );
        graphTypePanelLayout.setVerticalGroup(
            graphTypePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(graphTypePanelLayout.createSequentialGroup()
                .addGroup(graphTypePanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(graph2DRadioButton)
                    .addComponent(graph3DRadioButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(graphTypeCB, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(saveBTN)
                    .addComponent(exportBTN))
                .addGap(0, 22, Short.MAX_VALUE))
        );

        jPanel2.add(graphTypePanel);

        graphScrollPane.setBorder(null);
        graphScrollPane.setAlignmentX(0.0F);

        graphPanel.setLayout(new javax.swing.BoxLayout(graphPanel, javax.swing.BoxLayout.Y_AXIS));
        graphScrollPane.setViewportView(graphPanel);

        jPanel2.add(graphScrollPane);

        layeredPane.setLayer(jPanel2, javax.swing.JLayeredPane.PALETTE_LAYER);
        layeredPane.add(jPanel2);
        jPanel2.setBounds(0, 0, 0, 0);

        jPanel1.setBackground(new java.awt.Color(204, 255, 204));
        jPanel1.setOpaque(false);
        jPanel1.setLayout(new javax.swing.BoxLayout(jPanel1, javax.swing.BoxLayout.Y_AXIS));

        jPanel3.setBorder(javax.swing.BorderFactory.createMatteBorder(0, 0, 1, 0, new java.awt.Color(0, 0, 0)));
        jPanel3.setAlignmentX(0.0F);
        jPanel3.setOpaque(false);
        jPanel3.setLayout(new java.awt.BorderLayout());

        settingsLabel.setIcon(new javax.swing.ImageIcon(getClass().getResource("/cz/caver/tunnelgraph/images/openSettings.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(settingsLabel, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.settingsLabel.text")); // NOI18N
        settingsLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 5, 5, 5));
        settingsLabel.setMaximumSize(new java.awt.Dimension(70, 23));
        settingsLabel.setOpaque(true);
        settingsLabel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                settingsLabelMouseClicked(evt);
            }
        });
        jPanel3.add(settingsLabel, java.awt.BorderLayout.LINE_START);

        jPanel1.add(jPanel3);

        jPanel4.setBorder(javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, new java.awt.Color(0, 0, 0)));
        jPanel4.setLayout(new javax.swing.BoxLayout(jPanel4, javax.swing.BoxLayout.Y_AXIS));

        jPanel5.setAlignmentX(0.0F);

        jLabel2.setFont(new Font("Dialog", Font.BOLD, 12));
        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jLabel2.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jLabel3.text")); // NOI18N

        Param selectedAction3D = settingController.getSelectAction3D();
        boolean snapshotAction3D = selectedAction3D == null ? false : selectedAction3D.equals(Param.SNAPSHOT);
        jCheckBox1.setSelected(snapshotAction3D);
        org.openide.awt.Mnemonics.setLocalizedText(jCheckBox1, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jCheckBox1.text")); // NOI18N
        jCheckBox1.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                jCheckBox1ItemStateChanged(evt);
            }
        });

        jLabel6.setFont(new Font("Dialog", Font.BOLD, 12));
        org.openide.awt.Mnemonics.setLocalizedText(jLabel6, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jLabel6.text")); // NOI18N

        jLabel7.setFont(new Font("Dialog", Font.BOLD, 12));
        org.openide.awt.Mnemonics.setLocalizedText(jLabel7, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jLabel7.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel8, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jLabel8.text")); // NOI18N

        Param selectedAction2D = settingController.getSelectAction2D();
        boolean snapshotAction2D = selectedAction2D == null ? false : selectedAction2D.equals(Param.SNAPSHOT);
        jCheckBox2.setSelected(snapshotAction2D);
        org.openide.awt.Mnemonics.setLocalizedText(jCheckBox2, org.openide.util.NbBundle.getMessage(TunnelGraphTopComponent.class, "TunnelGraphTopComponent.jCheckBox2.text")); // NOI18N
        jCheckBox2.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                jCheckBox2ItemStateChanged(evt);
            }
        });

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addComponent(jLabel6)
                        .addGap(18, 18, 18)
                        .addComponent(jLabel3)
                        .addGap(48, 48, 48)
                        .addComponent(jCheckBox2))
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel2)
                            .addGroup(jPanel5Layout.createSequentialGroup()
                                .addComponent(jLabel7)
                                .addGap(18, 18, 18)
                                .addComponent(jLabel8)))
                        .addGap(48, 48, 48)
                        .addComponent(jCheckBox1)))
                .addContainerGap(344, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addGap(13, 13, 13)
                .addComponent(jLabel2)
                .addGap(37, 37, 37)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel6)
                    .addComponent(jLabel3)
                    .addComponent(jCheckBox2))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(jLabel7)
                        .addComponent(jLabel8))
                    .addComponent(jCheckBox1))
                .addContainerGap())
        );

        jPanel4.add(jPanel5);

        jPanel6.setBackground(new java.awt.Color(210, 213, 255));
        jPanel6.setBorder(javax.swing.BorderFactory.createMatteBorder(1, 0, 0, 0, new java.awt.Color(0, 0, 153)));
        jPanel6.setAlignmentX(0.0F);
        jPanel6.setLayout(new javax.swing.BoxLayout(jPanel6, javax.swing.BoxLayout.LINE_AXIS));
        jPanel4.add(jPanel6);

        jPanel1.add(jPanel4);

        layeredPane.setLayer(jPanel1, 101);
        layeredPane.add(jPanel1);
        jPanel1.setBounds(0, 0, 25, 25);

        add(layeredPane);
    }// </editor-fold>//GEN-END:initComponents

    private void graph2DRadioButtonItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_graph2DRadioButtonItemStateChanged
        show2D();
}//GEN-LAST:event_graph2DRadioButtonItemStateChanged

    private void graph3DRadioButtonItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_graph3DRadioButtonItemStateChanged
        show3D();
}//GEN-LAST:event_graph3DRadioButtonItemStateChanged

    private void settingsLabelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_settingsLabelMouseClicked
        showSettings(!jPanel4.isVisible());
}//GEN-LAST:event_settingsLabelMouseClicked

    private void jCheckBox1ItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_jCheckBox1ItemStateChanged
        Param param = null;
        if (jCheckBox1.isSelected()) {
            param = Param.SNAPSHOT;
        }
        settingController.setSelectAction3D(param);
}//GEN-LAST:event_jCheckBox1ItemStateChanged

    private void jCheckBox2ItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_jCheckBox2ItemStateChanged
        Param param = null;
        if (jCheckBox2.isSelected()) {
            param = Param.SNAPSHOT;
        }
        settingController.setSelectAction2D(param);
}//GEN-LAST:event_jCheckBox2ItemStateChanged

    private void graph2DRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_graph2DRadioButtonActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_graph2DRadioButtonActionPerformed

    private void saveBTNActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveBTNActionPerformed
        GraphPanel p = this.getActivePanel();

        if (p == null) {
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

        FileNameExtensionFilter pngFilter = new FileNameExtensionFilter("PNG - portable network grafics files (*.png)", "png");
        fileChooser.addChoosableFileFilter(pngFilter);
        fileChooser.setFileFilter(pngFilter);

        int code = fileChooser.showDialog(null, "Select File");
        if (code == JFileChooser.APPROVE_OPTION) {
            try {

                File selectedFile = FileUtilities.ensureExtension(fileChooser.getSelectedFile(), ".png");

                if (!FileUtilities.rewriteFileConfirm(selectedFile, fileChooser)) {
                    return;
                }

                if (p instanceof TunnelChartPanel) {
                    ((TunnelChartPanel) p).doSaveAs();
                } else {
                    GraphUtils.exportPNG(selectedFile, p.getChart(), p.getChartWidth(), p.getChartHeight());
                }
            } catch (IOException ex) {
                log.error("Saving of graph to PNG image failed.", ex);
            }
        }
    }//GEN-LAST:event_saveBTNActionPerformed

    private void exportBTNActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exportBTNActionPerformed
        GraphPanel p = getActivePanel();
        if (p == null) {
            return;
        }

        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.FILES_ONLY);

        FileNameExtensionFilter pngFilter = new FileNameExtensionFilter("CSV - comma separated values (*.csv)", "csv");
        fc.addChoosableFileFilter(pngFilter);
        fc.setFileFilter(pngFilter);

        int result = fc.showOpenDialog(null);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }
        
        File file = FileUtilities.ensureExtension(fc.getSelectedFile(), ".csv");
        if (!FileUtilities.rewriteFileConfirm(file, fc)) {
            return;
        }

//        List<String> header = new ArrayList<>();
        XYPlot plot = p.getChart().getXYPlot();
//        if (plot.getDomainAxisCount() > 0) {
//            header.add(plot.getDomainAxis(0).getLabel());
//        }

        XYDataset dataset = plot.getDataset();
//        for(int i = 0; i < plot.getRangeAxisCount(); i++) {
//            for(int j = 0; j < plot.getSeriesCount(); j++) {                        
//                header.add(Integer.toString(j + 1) + " - " + plot.getRangeAxis(i).getLabel());
//            }
//        }
        
        try {
            GraphUtils.exportCSV(file, null /*header.toArray(new String[0])*/, dataset);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Failed to export graph to CSV file. "
                    + "See application log for more details.", "Error", JOptionPane.ERROR_MESSAGE);
            log.error(ex);
        }
    }//GEN-LAST:event_exportBTNActionPerformed

    private void graphTypeCBActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_graphTypeCBActionPerformed
        GraphTypeItem item = (GraphTypeItem) this.graphTypeCB.getSelectedItem();

        if (item != null) {
            this.switchGraphType(item.getType());
        }
    }//GEN-LAST:event_graphTypeCBActionPerformed
    
    private void show2D() {
        graph2D.setVisible(true);
        graph2D.setActive(true);
        graph3D.setVisible(false);
        graph3D.setActive(false);
    }

    private void show3D() {
        graph2D.setActive(false);
        graph2D.setVisible(false);
        graph3D.setVisible(true);
        graph3D.setActive(true);
    }

    /**
     * Show or hide the settings menu on the bottom of the component.
     *
     * @param flag indicates whether the component should be closed or opened
     */
    private void showSettings(boolean flag) {
        jPanel4.setVisible(flag);
        if (flag) {
            settingsLabel.setIcon(new javax.swing.ImageIcon(getClass().getResource("/cz/caver/tunnelgraph/images/closeSettings.png")));
        } else {
            settingsLabel.setIcon(new javax.swing.ImageIcon(getClass().getResource("/cz/caver/tunnelgraph/images/openSettings.png")));
        }
    }
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton exportBTN;
    private javax.swing.JRadioButton graph2DRadioButton;
    private javax.swing.JRadioButton graph3DRadioButton;
    private javax.swing.JPanel graphPanel;
    private javax.swing.JScrollPane graphScrollPane;
    private javax.swing.ButtonGroup graphTypeButtonGroup;
    private javax.swing.JComboBox<GraphTypeItem> graphTypeCB;
    private javax.swing.JPanel graphTypePanel;
    private javax.swing.JCheckBox jCheckBox1;
    private javax.swing.JCheckBox jCheckBox2;
    private javax.swing.JFrame jFrame1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private cz.caver.tunnelgraph.TunnelGraphLayeredPane layeredPane;
    private javax.swing.JButton saveBTN;
    private javax.swing.JLabel settingsLabel;
    // End of variables declaration//GEN-END:variables

    /**
     * Open component and initialize to be used with tunnels available through
     * graph tunnel manager. If there are no tunnels in the manager, component
     * controls will be disabled and the top component will be waiting for
     * adding some tunnels.
     *
     * Always starts with 2D graphs opened.
     */
    @Override
    public void componentOpened() {
        //graphController.addListener(this);
        if (!graphController.getTunnels().isEmpty()) {
            activate();
        }
    }

    /**
     * Free all resources from 2D and 3D graphs.
     */
    @Override
    public void componentClosed() {
        //graphController.removeListener(this);
        graph2D.setActive(false);
        graph3D.setActive(false);

        this.setExportGUI(false);
        isActive = false;
    }

    void writeProperties(java.util.Properties p) {
    }

    void readProperties(java.util.Properties p) {
    }
}
