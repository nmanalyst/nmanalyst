package cz.caver.gui.dynamics.constrained;

import caver.CalculationSettings;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.color.Color;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.caver2.api.Caver2Tunnel;
import cz.caver.caver2.api.Caver2TunnelResult;
import cz.caver.caver2.api.Producer;
import cz.caver.caver2.computation.ConstrainedDynamicChannelComputation;
import cz.caver.caver2.triangulations.DelaunayTriangulatorOld;
import cz.caver.controller.selection.SelectionController;
import cz.caver.gui.tunnel.BindingSitePanel;
import cz.caver.gui.tunnel.TunnelTopComponent;
import cz.caver.gui.tunnel.NewBindingSiteItemDialog;
import cz.caver.gui.tunnel.ResidueTypePanel;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.selection.SelectionToActiveSiteDialog;
import cz.caver.gui.site.ConvertSiteDialog;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.renderable.RenderableStructure;
import java.awt.Component;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.Action;
import javax.vecmath.Vector3f;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.Actions;
import org.openide.util.ContextAwareAction;
import org.openide.util.Lookup;
import org.openide.windows.TopComponent;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.WindowManager;

/**
 * Top component which displays something.
 */
@ConvertAsProperties(
        dtd = "-//cz.caver.gui.dynamics.constrained//ConstrainedDynamicTunnel//EN",
        autostore = false)
@TopComponent.Description(
        preferredID = "ConstrainedDynamicTunnelTopComponent",
        //iconBase="SET/PATH/TO/ICON/HERE", 
        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false)
@ActionID(category = "Window", id = "cz.caver.gui.dynamics.constrained.ConstrainedDynamicTunnelTopComponent")
@ActionReference(path = "Menu/Window" /*, position = 333 */)
@TopComponent.OpenActionRegistration(
        displayName = "#CTL_ConstrainedDynamicTunnelAction",
        preferredID = "ConstrainedDynamicTunnelTopComponent")
@Messages({
    "CTL_ConstrainedDynamicTunnelAction=ConstrainedDynamicTunnel",
    "CTL_ConstrainedDynamicTunnelTopComponent=ConstrainedDynamicTunnel Window",
    "HINT_ConstrainedDynamicTunnelTopComponent=This is a ConstrainedDynamicTunnel window"
})
public final class ConstrainedDynamicTunnelTopComponent extends TopComponent {

    private StructureController structureController;
    private SiteController siteController;
    private SelectionController selectionController;
    private TunnelController tunnelController;    
    private RenderManager renderManager;
    /**
     * Programatic change of absolute position spinners.
     */
    private boolean programmaticPositionChange;
    /**
     * when the user change a parameter after that it is not necessary to run
     * the whole computation again
     */
    private boolean haveToRecompute = false;

    public ConstrainedDynamicTunnelTopComponent() {
        initComponents();
        setName(Bundle.CTL_ConstrainedDynamicTunnelTopComponent());
        setToolTipText(Bundle.HINT_ConstrainedDynamicTunnelTopComponent());

        structureController = Lookup.getDefault().lookup(StructureController.class);
        siteController = Lookup.getDefault().lookup(SiteController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);        
    }

    /**
     * 
     */
    private void runComputation() {
        ConstrainedDynamicChannelComputation comp = new ConstrainedDynamicChannelComputation();
        
        // set the triangulator
        comp.setTriangulator(new DelaunayTriangulatorOld());
        
        // fill the data producer
        Producer producer = new Producer();        
        Structure structure = getSelectedStructure();        
        for(int i = 0; i < structure.getSnapshotCount(); i++) {
            Vector3f[] positions = new Vector3f[structure.getAtomCount()];
            float[] radii = new float[structure.getAtomCount()];    
            
            for(int a = 0; a < structure.getAtomCount(); a++) {
                positions[a] = structure.getAtoms().get(a).getPosition(i);
                radii[a] = structure.getAtoms().get(a).getType().getVDWRadius();
            }
            producer.addSnapshot(i, positions, radii);
        }        
        comp.setProducer(producer);
        
        // TODO: add constraints
        //comp.addConstraint();
        
        
        // convert Caver2 result to Caver3 result and add it to GUI
        List<Tunnel> tunnels = new ArrayList<>();
        TunnelResult result = new TunnelResult();
        Caver2TunnelResult c2tunnels = comp.compute();
        for (Caver2Tunnel c2t : c2tunnels.getTunnels()) {
            Tunnel t = new Tunnel(c2t);
            t.setTunnelResult(result);
            tunnels.add(t);
        }
        result.addTunnels(tunnels);
        
        tunnelController.addTunnelResult(structure, result);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        startingPointPanel = new javax.swing.JPanel();
        bindingSiteLabel = new javax.swing.JLabel();
        siteComboBox = new javax.swing.JComboBox<>();
        itemsRadioButton = new javax.swing.JRadioButton();
        bindingSiteItemsScrollPane = new javax.swing.JScrollPane();
        bindingSiteItemsPanel = new javax.swing.JPanel();
        restoreItemsButton = new javax.swing.JButton();
        addItemButton = new javax.swing.JButton();
        absoluteRadioButton = new javax.swing.JRadioButton();
        xCoordLabel = new javax.swing.JLabel();
        xCoordSpinner = new javax.swing.JSpinner();
        yCoordLabel = new javax.swing.JLabel();
        yCoordSpinner = new javax.swing.JSpinner();
        zCoordLabel = new javax.swing.JLabel();
        zCoordSpinner = new javax.swing.JSpinner();
        createFromSelectionButton = new javax.swing.JButton();
        showStartingPointButton = new javax.swing.JButton();
        convertStartingPointButton = new javax.swing.JButton();
        selectItemsButton = new javax.swing.JButton();
        showCenterConnectionCheckBox = new javax.swing.JCheckBox();
        createFromCavityButton = new javax.swing.JButton();
        channelSettingsPanel = new javax.swing.JPanel();
        channelSettingsSeparator = new javax.swing.JSeparator();
        includedResidueTypesLabel = new javax.swing.JLabel();
        includedResidueTypesScrollPane = new javax.swing.JScrollPane();
        includedResidueTypesPanel = new javax.swing.JPanel();
        dynamicTunnelLabel = new javax.swing.JLabel();
        caverComputationSettings = new javax.swing.JPanel();
        approximationNumberLabel = new javax.swing.JLabel();
        minProbeRadiusLabel = new javax.swing.JLabel();
        minProbeRadiusSpinner = new javax.swing.JSpinner();
        approximationNumberCombo = new javax.swing.JComboBox<>();
        dynamicTunnelComputationPanel = new javax.swing.JPanel();
        dynamicFromFrameLabel = new javax.swing.JLabel();
        dynamicFromFrameSpinner = new javax.swing.JSpinner();
        dynamicToFrameLabel = new javax.swing.JLabel();
        dynamicSparseParameterLabel = new javax.swing.JLabel();
        dynamicSparsityParameterSpinner = new javax.swing.JSpinner();
        dynamicToFrameSpinner = new javax.swing.JSpinner();
        detailedListCheckBox = new javax.swing.JCheckBox();
        excludeSelectionCheckBox = new javax.swing.JCheckBox();
        computeChannelsButton = new javax.swing.JButton();

        startingPointPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.startingPointPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(bindingSiteLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.bindingSiteLabel.text")); // NOI18N

        siteComboBox.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        siteComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                siteComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(itemsRadioButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.itemsRadioButton.text")); // NOI18N
        itemsRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                itemsRadioButtonActionPerformed(evt);
            }
        });

        bindingSiteItemsScrollPane.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        bindingSiteItemsPanel.setBackground(new java.awt.Color(255, 255, 255));
        bindingSiteItemsPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        bindingSiteItemsPanel.addContainerListener(new java.awt.event.ContainerAdapter() {
            public void componentAdded(java.awt.event.ContainerEvent evt) {
                bindingSiteItemsPanelComponentAdded(evt);
            }
            public void componentRemoved(java.awt.event.ContainerEvent evt) {
                bindingSiteItemsPanelComponentRemoved(evt);
            }
        });
        bindingSiteItemsPanel.setLayout(new javax.swing.BoxLayout(bindingSiteItemsPanel, javax.swing.BoxLayout.Y_AXIS));
        bindingSiteItemsScrollPane.setViewportView(bindingSiteItemsPanel);

        org.openide.awt.Mnemonics.setLocalizedText(restoreItemsButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.restoreItemsButton.text")); // NOI18N
        restoreItemsButton.setFocusable(false);
        restoreItemsButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        restoreItemsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreItemsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(addItemButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.addItemButton.text")); // NOI18N
        addItemButton.setFocusable(false);
        addItemButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        addItemButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addItemButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(absoluteRadioButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.absoluteRadioButton.text")); // NOI18N
        absoluteRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                absoluteRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(xCoordLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.xCoordLabel.text")); // NOI18N

        xCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        xCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setPreferredSize(new java.awt.Dimension(45, 20));
        xCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                xCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(yCoordLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.yCoordLabel.text")); // NOI18N

        yCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        yCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                yCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(zCoordLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.zCoordLabel.text")); // NOI18N

        zCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        zCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                zCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(createFromSelectionButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.createFromSelectionButton.text")); // NOI18N
        createFromSelectionButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        createFromSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                createFromSelectionButtonActionPerformed(evt);
            }
        });

        showStartingPointButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(showStartingPointButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.showStartingPointButton.text")); // NOI18N
        showStartingPointButton.setFocusable(false);
        showStartingPointButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        showStartingPointButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showStartingPointButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(convertStartingPointButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.convertStartingPointButton.text")); // NOI18N
        convertStartingPointButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        convertStartingPointButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                convertStartingPointButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(selectItemsButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.selectItemsButton.text")); // NOI18N
        selectItemsButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        selectItemsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectItemsButtonActionPerformed(evt);
            }
        });

        showCenterConnectionCheckBox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(showCenterConnectionCheckBox, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.showCenterConnectionCheckBox.text")); // NOI18N
        showCenterConnectionCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showCenterConnectionCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(createFromCavityButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.createFromCavityButton.text")); // NOI18N
        createFromCavityButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        createFromCavityButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                createFromCavityButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout startingPointPanelLayout = new javax.swing.GroupLayout(startingPointPanel);
        startingPointPanel.setLayout(startingPointPanelLayout);
        startingPointPanelLayout.setHorizontalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(bindingSiteLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(siteComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGap(21, 21, 21)
                        .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(startingPointPanelLayout.createSequentialGroup()
                                .addComponent(restoreItemsButton)
                                .addGap(2, 2, 2)
                                .addComponent(addItemButton)
                                .addGap(2, 2, 2)
                                .addComponent(createFromSelectionButton)
                                .addGap(2, 2, 2)
                                .addComponent(selectItemsButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(createFromCavityButton))
                            .addComponent(bindingSiteItemsScrollPane)))
                    .addGroup(startingPointPanelLayout.createSequentialGroup()
                        .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(itemsRadioButton)
                            .addComponent(showCenterConnectionCheckBox)
                            .addGroup(startingPointPanelLayout.createSequentialGroup()
                                .addComponent(showStartingPointButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(convertStartingPointButton, javax.swing.GroupLayout.PREFERRED_SIZE, 212, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGroup(startingPointPanelLayout.createSequentialGroup()
                                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, startingPointPanelLayout.createSequentialGroup()
                                        .addGap(21, 21, 21)
                                        .addComponent(xCoordLabel)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(xCoordSpinner, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                                    .addComponent(absoluteRadioButton, javax.swing.GroupLayout.Alignment.LEADING))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(yCoordLabel)
                                .addGap(2, 2, 2)
                                .addComponent(yCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(zCoordLabel)
                                .addGap(2, 2, 2)
                                .addComponent(zCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        startingPointPanelLayout.setVerticalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(bindingSiteLabel)
                    .addComponent(siteComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(0, 0, 0)
                .addComponent(itemsRadioButton)
                .addGap(0, 0, 0)
                .addComponent(bindingSiteItemsScrollPane, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(3, 3, 3)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(restoreItemsButton)
                    .addComponent(addItemButton)
                    .addComponent(createFromSelectionButton)
                    .addComponent(selectItemsButton)
                    .addComponent(createFromCavityButton))
                .addGap(0, 0, 0)
                .addComponent(absoluteRadioButton)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(xCoordLabel)
                    .addComponent(yCoordLabel)
                    .addComponent(yCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(zCoordLabel)
                    .addComponent(zCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(xCoordSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(convertStartingPointButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(showStartingPointButton))
                .addGap(4, 4, 4)
                .addComponent(showCenterConnectionCheckBox))
        );

        channelSettingsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.channelSettingsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(includedResidueTypesLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.includedResidueTypesLabel.text")); // NOI18N

        includedResidueTypesScrollPane.setVerticalScrollBarPolicy(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS);

        includedResidueTypesPanel.setBackground(new java.awt.Color(255, 255, 255));
        includedResidueTypesPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        includedResidueTypesPanel.setLayout(new javax.swing.BoxLayout(includedResidueTypesPanel, javax.swing.BoxLayout.Y_AXIS));
        includedResidueTypesScrollPane.setViewportView(includedResidueTypesPanel);

        org.openide.awt.Mnemonics.setLocalizedText(dynamicTunnelLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.dynamicTunnelLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(approximationNumberLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.approximationNumberLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(minProbeRadiusLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.minProbeRadiusLabel.text")); // NOI18N

        minProbeRadiusSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                minProbeRadiusSpinnerminProbeRadiusChanged(evt);
            }
        });

        approximationNumberCombo.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "1", "4", "6", "8", "12", "20" }));
        approximationNumberCombo.setSelectedIndex(5);
        approximationNumberCombo.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                approximationNumberComboActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout caverComputationSettingsLayout = new javax.swing.GroupLayout(caverComputationSettings);
        caverComputationSettings.setLayout(caverComputationSettingsLayout);
        caverComputationSettingsLayout.setHorizontalGroup(
            caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(caverComputationSettingsLayout.createSequentialGroup()
                .addComponent(minProbeRadiusLabel)
                .addGap(2, 2, 2)
                .addComponent(minProbeRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 72, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(26, 26, 26)
                .addComponent(approximationNumberLabel)
                .addGap(2, 2, 2)
                .addComponent(approximationNumberCombo, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(36, 36, 36))
        );
        caverComputationSettingsLayout.setVerticalGroup(
            caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(caverComputationSettingsLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(minProbeRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(minProbeRadiusLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(approximationNumberLabel)
                        .addComponent(approximationNumberCombo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addGap(3, 3, 3))
        );

        org.openide.awt.Mnemonics.setLocalizedText(dynamicFromFrameLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.dynamicFromFrameLabel.text")); // NOI18N

        dynamicFromFrameSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));

        org.openide.awt.Mnemonics.setLocalizedText(dynamicToFrameLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.dynamicToFrameLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(dynamicSparseParameterLabel, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.dynamicSparseParameterLabel.text")); // NOI18N
        dynamicSparseParameterLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        dynamicSparseParameterLabel.setVerticalTextPosition(javax.swing.SwingConstants.TOP);

        dynamicSparsityParameterSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));

        dynamicToFrameSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));

        javax.swing.GroupLayout dynamicTunnelComputationPanelLayout = new javax.swing.GroupLayout(dynamicTunnelComputationPanel);
        dynamicTunnelComputationPanel.setLayout(dynamicTunnelComputationPanelLayout);
        dynamicTunnelComputationPanelLayout.setHorizontalGroup(
            dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(dynamicTunnelComputationPanelLayout.createSequentialGroup()
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(dynamicFromFrameLabel)
                    .addComponent(dynamicSparseParameterLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(dynamicTunnelComputationPanelLayout.createSequentialGroup()
                        .addComponent(dynamicFromFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(dynamicToFrameLabel)
                        .addGap(75, 75, 75)
                        .addComponent(dynamicToFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 67, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(dynamicSparsityParameterSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        dynamicTunnelComputationPanelLayout.setVerticalGroup(
            dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(dynamicTunnelComputationPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(dynamicFromFrameLabel)
                    .addComponent(dynamicFromFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(dynamicToFrameLabel)
                    .addComponent(dynamicToFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(dynamicSparseParameterLabel)
                    .addComponent(dynamicSparsityParameterSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(0, 0, 0))
        );

        org.openide.awt.Mnemonics.setLocalizedText(detailedListCheckBox, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.detailedListCheckBox.text")); // NOI18N
        detailedListCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                detailedListCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(excludeSelectionCheckBox, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.excludeSelectionCheckBox.text")); // NOI18N

        javax.swing.GroupLayout channelSettingsPanelLayout = new javax.swing.GroupLayout(channelSettingsPanel);
        channelSettingsPanel.setLayout(channelSettingsPanelLayout);
        channelSettingsPanelLayout.setHorizontalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(channelSettingsSeparator)
                    .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                        .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(dynamicTunnelComputationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(caverComputationSettings, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(includedResidueTypesScrollPane)
                            .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                                .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(dynamicTunnelLabel)
                                    .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                                        .addComponent(detailedListCheckBox)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(excludeSelectionCheckBox))
                                    .addComponent(includedResidueTypesLabel))
                                .addGap(0, 0, Short.MAX_VALUE)))
                        .addGap(2, 2, 2))))
        );
        channelSettingsPanelLayout.setVerticalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, channelSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(dynamicTunnelLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(dynamicTunnelComputationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(channelSettingsSeparator, javax.swing.GroupLayout.PREFERRED_SIZE, 2, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(caverComputationSettings, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(4, 4, 4)
                .addComponent(includedResidueTypesLabel)
                .addGap(3, 3, 3)
                .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(detailedListCheckBox)
                    .addComponent(excludeSelectionCheckBox))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(includedResidueTypesScrollPane, javax.swing.GroupLayout.PREFERRED_SIZE, 118, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );

        computeChannelsButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeChannelsButton, org.openide.util.NbBundle.getMessage(ConstrainedDynamicTunnelTopComponent.class, "ConstrainedDynamicTunnelTopComponent.computeChannelsButton.text")); // NOI18N
        computeChannelsButton.setFocusable(false);
        computeChannelsButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                computeChannelsButtonMouseEntered(evt);
            }
        });
        computeChannelsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeChannelsButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(startingPointPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(channelSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(computeChannelsButton)
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addComponent(startingPointPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(channelSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computeChannelsButton)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void siteComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_siteComboBoxActionPerformed
        // if a binding site is selected
        if (siteComboBox.getSelectedItem() != null) {
            if (getSelectedBindingSite().isEmpty()) {
                absoluteRadioButtonActionPerformed(evt);
            } else {
                itemsRadioButtonActionPerformed(evt);
            }
            // copy of selected binding site is set as current
            siteController.setCurrentSite(getSelectedBindingSite());
            refreshBindingSiteItemsPanel();
            // position of selected binding site is updated
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
            updateSelectedIncludedResidues();
            if (siteController.isCurrentSiteVisible()) {
                //renderManager.hideBindingSite(getSelectedStructure());
                renderManager.showBindingSite(getSelectedStructure());
            }
        }
    }//GEN-LAST:event_siteComboBoxActionPerformed

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController.getActiveStructures().isEmpty()) {
            return null;
        }
        return structureController.getFirstActiveStructure();
    }

    /**
     * Checks all residues types that are necessary for currently selected
     * residues defining the binding site.
     */
    private void updateSelectedIncludedResidues() {
//        // reset selected residues
//        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
//            ResidueTypeItem rti = (ResidueTypeItem) includedResidueTypesPanel.getComponent(i);
//            rti.setSelected(false);
//        }
//
//        // check relevant residues types
//        for (int i = 0; i < bindingSiteItemsPanel.getComponentCount(); i++) {
//            BindingSiteItem bsi = (BindingSiteItem) bindingSiteItemsPanel.getComponent(i);
//
//            Residue residue;
//            if (bsi.getItem() instanceof Atom) {
//                residue = ((Atom) bsi.getItem()).getResidue();
//            } else {
//                residue = (Residue) bsi.getItem();
//            }
//
//            for (int j = 0; j < includedResidueTypesPanel.getComponentCount(); j++) {
//                ResidueTypeItem rti = (ResidueTypeItem) includedResidueTypesPanel.getComponent(j);
//                if (!rti.isSelected()) {
//                    if (rti.getLabel().equals(residue.getIdentifier())) {
//                        rti.setSelected(true);
//                    } else if (rti.getLabel().equals("AA")) {
//                        rti.setSelected(true);
//                    }
//                }
//            }
//        }
    }

    /**
     * Sets the starting point's absolute position.
     *
     * @param position given position.
     */
    private void setAbsolutePosition(Vector3f position) {
        programmaticPositionChange = true;
        xCoordSpinner.setValue(position.x);
        yCoordSpinner.setValue(position.y);
        zCoordSpinner.setValue(position.z);
        programmaticPositionChange = false;
    }

    private void refreshBindingSiteItemsPanel() {
        // all previous residue items are removed
        bindingSiteItemsPanel.removeAll();
        // residue items for currently selected binding site are added
        for (Residue residue : siteController.getCurrentSite().getResidues()) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, residue));
        }
        for (Atom atom : siteController.getCurrentSite().getAtoms()) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, atom));
        }
        
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
    }

    /**
     * Returns currently selected binding site.
     *
     * @return
     */
    private Site getSelectedBindingSite() {
        return (Site) siteComboBox.getSelectedItem();
    }

    /**
     * Enables/disables binding site's absolute position settings.
     *
     * @param enabled
     */
    private void setBindingSiteAbsolutePositionGUIEnabled(boolean enabled) {
        xCoordLabel.setEnabled(enabled);
        yCoordLabel.setEnabled(enabled);
        zCoordLabel.setEnabled(enabled);
        xCoordSpinner.setEnabled(enabled);
        yCoordSpinner.setEnabled(enabled);
        zCoordSpinner.setEnabled(enabled);
    }

    /**
     * Enables/disables GUI for custom binding site items definition.
     *
     * @param enabled
     */
    private void setBindingSiteItemsGUIEnabled(boolean enabled) {
        bindingSiteItemsScrollPane.setEnabled(enabled);
        //bindingSiteItemsPanel.setEnabled(enabled);
        if (enabled) {
            bindingSiteItemsPanel.setBackground(Color.white);
        } else {
            bindingSiteItemsPanel.setBackground(Color.LIGHT_GRAY);
        }
        for (int i = 0; i < bindingSiteItemsPanel.getComponentCount(); i++) {
            bindingSiteItemsPanel.getComponent(i).setEnabled(enabled);
        }
        if (siteComboBox.getItemCount() == 0) {
            restoreItemsButton.setEnabled(false);
            selectItemsButton.setEnabled(false);
        } else {
            restoreItemsButton.setEnabled(enabled);
            selectItemsButton.setEnabled(enabled);
        }
        addItemButton.setEnabled(enabled);
    }

    /**
     * Returns items (atoms and residues) for all present items defining current
     * binding site.
     *
     * @return list of atoms or residues
     */
    private List<StructureElement> getBindingSiteItems() {
        List<StructureElement> items = new ArrayList<>();
        if (bindingSiteItemsPanel.getComponentCount() > 0) {
            for (int i = 0; i < bindingSiteItemsPanel.getComponentCount(); i++) {
                BindingSitePanel bsp = (BindingSitePanel) bindingSiteItemsPanel.getComponent(i);
                items.add(bsp.getElement());
            }
        }
        return items;
    }

    private void itemsRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_itemsRadioButtonActionPerformed
        itemsRadioButton.setSelected(true);
        setBindingSiteAbsolutePositionGUIEnabled(false);
        setBindingSiteItemsGUIEnabled(true);
        if (siteController.getCurrentSite() != null) {
            siteController.getCurrentSite().addItems(getBindingSiteItems());
            // position of selected binding site is updated
            siteController.getCurrentSite().calculatePosition();
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
        }
        startingPointPanel.repaint();
    }//GEN-LAST:event_itemsRadioButtonActionPerformed

    private void bindingSiteItemsPanelComponentAdded(java.awt.event.ContainerEvent evt) {//GEN-FIRST:event_bindingSiteItemsPanelComponentAdded
        this.haveToRecompute = true;
    }//GEN-LAST:event_bindingSiteItemsPanelComponentAdded

    private void bindingSiteItemsPanelComponentRemoved(java.awt.event.ContainerEvent evt) {//GEN-FIRST:event_bindingSiteItemsPanelComponentRemoved
        this.haveToRecompute = true;
    }//GEN-LAST:event_bindingSiteItemsPanelComponentRemoved

    private void restoreItemsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreItemsButtonActionPerformed
        // all previous residue items are removed
        bindingSiteItemsPanel.removeAll();
        // copy of selected binding site is set as current
        siteController.setCurrentSite(getSelectedBindingSite());
        // residue items for currently selected binding site are added
        for (Residue residue : getSelectedBindingSite().getResidues()) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, residue));
        }
        
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
        // position of selected binding site is updated
        setAbsolutePosition(siteController.getCurrentSite().getPosition());
    }//GEN-LAST:event_restoreItemsButtonActionPerformed

    private void addItemButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addItemButtonActionPerformed
        NewBindingSiteItemDialog dialog = new NewBindingSiteItemDialog(WindowManager.getDefault().getMainWindow(), true, getSelectedStructure());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            for (Object object : dialog.getItems()) {
                addBindingSiteItem(object);
            }
        }
    }//GEN-LAST:event_addItemButtonActionPerformed

    /**
     * Adds a new item (atom or residue) defining the binding site.
     *
     * @param item
     */
    private void addBindingSiteItem(Object item) {
        this.addBindingSiteItem(item, false);
    }

    /**
     * Adds a new item (atom or residue) defining the binding site.
     *
     * @param item
     * @param silent if true no gizmo update is performed.
     */
    private void addBindingSiteItem(Object item, boolean silent) {
        if (item instanceof Atom) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, (Atom) item));
            siteController.getCurrentSite().addAtom((Atom) item);
        }
        if (item instanceof Residue) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, (Residue) item));
            siteController.getCurrentSite().addResidue((Residue) item);
        }
        
        if (!silent) {
            siteController.recalculateCurrentSitePosition();
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
        }
        // if structure has no sites
        if (!siteController.hasSites(getSelectedStructure())) {
            Site newBS = new Site(/*siteController.generateSiteId(getSelectedStructure()), */getSelectedStructure(), SiteSource.CUSTOM);
            for (Atom atom : siteController.getCurrentSite().getAtoms()) {
                newBS.addAtom(atom);
            }
            for (Residue residue : siteController.getCurrentSite().getResidues()) {
                newBS.addResidue(residue);
            }
            newBS.setPosition(siteController.getCurrentSite().getPosition());
            siteController.addSite(getSelectedStructure(), newBS);
        }

        this.updateSelectedIncludedResidues();
        if (getBindingSiteItems().isEmpty()) {
            selectItemsButton.setEnabled(false);
        } else {
            selectItemsButton.setEnabled(true);
        }

        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
    }

    public void removeBindingSiteItem(Object item) {
        if (item instanceof Atom) {
            siteController.getCurrentSite().removeAtom((Atom) item);
        }
        if (item instanceof Residue) {
            siteController.getCurrentSite().removeResidue((Residue) item);
        }
        
        siteController.recalculateCurrentSitePosition();
        setAbsolutePosition(siteController.getCurrentSite().getPosition());

        this.updateSelectedIncludedResidues();
        if (getBindingSiteItems().isEmpty()) {
            selectItemsButton.setEnabled(false);
        } else {
            selectItemsButton.setEnabled(true);
        }

        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
    }

    private void absoluteRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_absoluteRadioButtonActionPerformed
        absoluteRadioButton.setSelected(true);
        setBindingSiteItemsGUIEnabled(false);
        setBindingSiteAbsolutePositionGUIEnabled(true);
        if (siteController.getCurrentSite() != null) {
            siteController.getCurrentSite().removeItems();
            siteController.setCurrentSiteAbsolutePosition(getAbsolutePosition());
        }
        startingPointPanel.repaint();
    }//GEN-LAST:event_absoluteRadioButtonActionPerformed

    /**
     * Returns currently set binding site's absolute position.
     *
     * @return absolute position coordinates
     */
    private Vector3f getAbsolutePosition() {
        return new Vector3f((Float) xCoordSpinner.getValue(), (Float) yCoordSpinner.getValue(), (Float) zCoordSpinner.getValue());
    }

    private void xCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_xCoordSpinnerStateChanged
        this.haveToRecompute = true;
        if (!programmaticPositionChange) {
            Vector3f pos = getAbsolutePosition();
            siteController.setCurrentSiteAbsolutePosition(pos);
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), pos);
        }
    }//GEN-LAST:event_xCoordSpinnerStateChanged

    private void yCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_yCoordSpinnerStateChanged
        this.haveToRecompute = true;
        if (!programmaticPositionChange) {
            Vector3f pos = getAbsolutePosition();
            siteController.setCurrentSiteAbsolutePosition(pos);
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), pos);
        }
    }//GEN-LAST:event_yCoordSpinnerStateChanged

    private void zCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_zCoordSpinnerStateChanged
        this.haveToRecompute = true;
        if (!programmaticPositionChange) {
            Vector3f pos = getAbsolutePosition();
            siteController.setCurrentSiteAbsolutePosition(pos);
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), pos);
        }
    }//GEN-LAST:event_zCoordSpinnerStateChanged

    private void createFromSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_createFromSelectionButtonActionPerformed
        SelectionToActiveSiteDialog dialog = new SelectionToActiveSiteDialog(selectionController.getSelections().get(0));
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            Site bs = dialog.getSelection().toSite(dialog.getStructure());
            if (!bs.isEmpty()) {
                siteController.addSite(dialog.getStructure(), bs);
                StructureController sc = Lookup.getDefault().lookup(StructureController.class);
                sc.setActiveStructure(dialog.getStructure());
                TunnelTopComponent tc = (TunnelTopComponent) WindowManager.getDefault().findTopComponent("TunnelTopComponent");
                tc.setSelectedBindingSite(bs);
                // copy of selected binding site is set as current
                siteController.setCurrentSite(getSelectedBindingSite());
                refreshBindingSiteItemsPanel();
                // position of selected binding site is updated
                setAbsolutePosition(siteController.getCurrentSite().getPosition());
                updateSelectedIncludedResidues();
            }
            // copy of selected binding site is set as current
            siteController.setCurrentSite(getSelectedBindingSite());
            refreshBindingSiteItemsPanel();
            // position of selected binding site is updated
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
            updateSelectedIncludedResidues();
        }
    }//GEN-LAST:event_createFromSelectionButtonActionPerformed

    private void showStartingPointButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showStartingPointButtonActionPerformed
        if (siteController.isCurrentSiteVisible()) {
            siteController.setCurrentSiteVisible(false);
            renderManager.hideBindingSite(getSelectedStructure());
            showStartingPointButton.setText("Show Starting Point");
            this.showCenterConnectionCheckBox.setEnabled(false);
        } else {
            siteController.setCurrentSiteVisible(true);
            renderManager.showBindingSite(getSelectedStructure());
            showStartingPointButton.setText("Hide Starting Point");
            this.showCenterConnectionCheckBox.setEnabled(true);
        }
    }//GEN-LAST:event_showStartingPointButtonActionPerformed

    private void convertStartingPointButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_convertStartingPointButtonActionPerformed
        ConvertSiteDialog dialog = new ConvertSiteDialog(WindowManager.getDefault().getMainWindow(), true, getSelectedStructure());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            Functions.convertSite(dialog.getStructure(), getSelectedStructure(), getAbsolutePosition(), dialog.isAlignment());
        }
    }//GEN-LAST:event_convertStartingPointButtonActionPerformed

    private void selectItemsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectItemsButtonActionPerformed
        if (!siteController.getCurrentSite().isEmpty()) {
            for (Object o : getBindingSiteItems()) {
                if (o instanceof Atom) {
                    selectionController.select((Atom) o);
                }
                if (o instanceof Residue) {
                    selectionController.select((Residue) o);
                }
            }
        }
    }//GEN-LAST:event_selectItemsButtonActionPerformed

    private void showCenterConnectionCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showCenterConnectionCheckBoxActionPerformed
        RenderableStructure rs = this.renderManager.getRenderableStructure(this.getSelectedStructure());

        rs.setShowASGizmoToStructureCentreConnection(this.showCenterConnectionCheckBox.isSelected());

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_showCenterConnectionCheckBoxActionPerformed

    private void createFromCavityButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_createFromCavityButtonActionPerformed
        Action a = Actions.forID("CavitiesList", "cz.caver.cavities.list.gui.actions.CreateBindingSite");
        if (a instanceof ContextAwareAction) {
            TopComponent tc;
            tc = WindowManager.getDefault().findTopComponent("CavitiesListTopComponent");
            if (tc != null) {
                a = ((ContextAwareAction) a).createContextAwareInstance(tc.getLookup());
            }
            a.actionPerformed(evt);
        } else if (a != null) {
            a.actionPerformed(evt);
        }
    }//GEN-LAST:event_createFromCavityButtonActionPerformed

    private void minProbeRadiusSpinnerminProbeRadiusChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_minProbeRadiusSpinnerminProbeRadiusChanged
        this.haveToRecompute = true;
    }//GEN-LAST:event_minProbeRadiusSpinnerminProbeRadiusChanged

    private void approximationNumberComboActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_approximationNumberComboActionPerformed
        this.haveToRecompute = true;
    }//GEN-LAST:event_approximationNumberComboActionPerformed

    private void detailedListCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_detailedListCheckBoxActionPerformed
        this.refreshResidueTypeItems();
    }//GEN-LAST:event_detailedListCheckBoxActionPerformed

    /**
     * Checks, if residue type with given label is already present.
     *
     * @param label
     * @return
     */
    private ResidueTypePanel includeResidueTypePresent(String label) {
        for (int i = 0; i < includedResidueTypesPanel.getComponentCount(); i++) {
            ResidueTypePanel rti = (ResidueTypePanel) includedResidueTypesPanel.getComponent(i);
            if (rti.getLabel().equals(label)) {
                return rti;
            }
        }
        return null;
    }

    /**
     * Determines residue items included into channel computation.
     */
    private void refreshResidueTypeItems() {
        Set<String> previouslyCheckedItems = new HashSet<>();

        for (Component comp : this.includedResidueTypesPanel.getComponents()) {
            ResidueTypePanel item = (ResidueTypePanel) comp;
            if (item.isSelected()) {
                previouslyCheckedItems.add(item.getLabel());
            }
        }

        // all previous residue type items are removed
        includedResidueTypesPanel.removeAll();
        // if water residues are present in the structure
        if (getSelectedStructure() == null) {
            includedResidueTypesPanel.revalidate();
            includedResidueTypesPanel.repaint();
            return;
        }

        if (this.detailedListCheckBox.isSelected()) {
            for (Residue r : getSelectedStructure().getResidues()) {
                String idef = Caver3.getResidueUILabel(r);

                boolean selected = false;

                String identifier = r.getIdentifier().toUpperCase();

                if (r.isSolvent()) {
                    selected = previouslyCheckedItems.contains("HOH");
                } else if (r.isLigand()) {
                    selected = previouslyCheckedItems.contains(identifier);
                } else if (r.isAminoAcid()) {
                    // special AA: HIE, HID, PYL, SEC
                    if (/*CalculationSettings.ALL_SHORT_NAMES.contains(identifier) // xjurc: FIXME FIXME FIXME
                            &&*/ !CalculationSettings.SHORT_NAMES.contains(identifier)) {
                        if (previouslyCheckedItems.contains(identifier)) {
                            selected = true;
                        } else {
                            selected = false;
                        }
                    } else {
                        selected = previouslyCheckedItems.contains("AA");
                    }
                }

                includedResidueTypesPanel.add(new ResidueTypePanel(idef, selected, r.getChainSequenceIdef(), r.getIdentifier()));
            }
        } else {
            boolean selected;
            if (getSelectedStructure().getWaterResidueCount() > 0) {
                selected = tunnelController.getIncludedResidueTypes().contains("HOH");

                if (!previouslyCheckedItems.isEmpty()) {
                    selected = true;
                    for (Residue r : getSelectedStructure().getWaterResidues()) {
                        if (!previouslyCheckedItems.contains(Caver3.getResidueUILabel(r))) {
                            selected = false;
                            break;
                        }
                    }
                }

                includedResidueTypesPanel.add(new ResidueTypePanel("HOH", selected, "HOH", null));
            }

            // if amino acids are presetn in the structure
            if (getSelectedStructure().getAminoAcidResidueCount() > 0) {
                // detailed specification of residues
                includedResidueTypesPanel.add(new ResidueTypePanel("AA", true, "AA", null));

                // find all non-standard residues (from ALL_SHORT_NAMES - SHORT_NAMES)
                for (Residue r : getSelectedStructure().getResidues()) {
                    if (/*CalculationSettings.ALL_SHORT_NAMES.contains(r.getIdentifier().toUpperCase()) // xjurc: FIXME FIXME FIXME
                            &&*/ !CalculationSettings.SHORT_NAMES.contains(r.getIdentifier().toUpperCase())
                            && includeResidueTypePresent(r.getIdentifier().toUpperCase()) == null) {
                        selected = true;
                        //if (!previouslyCheckedItems.isEmpty() && !previouslyCheckedItems.contains(Caver3.getResidueUILabel(r))) {
                        //    selected = false;
                        //}

                        includedResidueTypesPanel.add(new ResidueTypePanel(r.getIdentifier().toUpperCase(), selected, r.getIdentifier().toUpperCase(), r.getIdentifier()));
                    }
                }
            }

            // if other residue types are present in the strucure
            // todo refactor to be built from present residue types (Structure)
            if (getSelectedStructure().getResidueCount() > (getSelectedStructure().getAminoAcidResidueCount() + getSelectedStructure().getWaterResidueCount())) {
                for (Residue residue : getSelectedStructure().getResidues()) {
                    // if residue is not found in data manager and is not already present in the panel, it is added
                    if (((residue.isLigand()) || (!Chemistry.verifyResidue(residue.getIdentifier())))) {
                        selected = tunnelController.getIncludedResidueTypes().contains(residue.getIdentifier());
                        if (!previouslyCheckedItems.isEmpty() && !previouslyCheckedItems.contains(Caver3.getResidueUILabel(residue))) {
                            selected = false;
                        }

                        ResidueTypePanel item = includeResidueTypePresent(residue.getIdentifier());

                        if (item == null) {
                            includedResidueTypesPanel.add(new ResidueTypePanel(residue.getIdentifier(), selected, residue.getIdentifier().toUpperCase(), null));
                        } else {
                            if (item.isSelected()) {
                                item.setSelected(selected);
                            }
                        }
                    }
                }
            }
        }

        includedResidueTypesPanel.revalidate();
        includedResidueTypesPanel.repaint();
    }

    private void computeChannelsButtonMouseEntered(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_computeChannelsButtonMouseEntered
    }//GEN-LAST:event_computeChannelsButtonMouseEntered

    private void computeChannelsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeChannelsButtonActionPerformed
        this.runComputation();
    }//GEN-LAST:event_computeChannelsButtonActionPerformed
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JRadioButton absoluteRadioButton;
    private javax.swing.JButton addItemButton;
    private javax.swing.JComboBox<String> approximationNumberCombo;
    private javax.swing.JLabel approximationNumberLabel;
    private javax.swing.JPanel bindingSiteItemsPanel;
    private javax.swing.JScrollPane bindingSiteItemsScrollPane;
    private javax.swing.JLabel bindingSiteLabel;
    private javax.swing.JPanel caverComputationSettings;
    private javax.swing.JPanel channelSettingsPanel;
    private javax.swing.JSeparator channelSettingsSeparator;
    private javax.swing.JButton computeChannelsButton;
    private javax.swing.JButton convertStartingPointButton;
    private javax.swing.JButton createFromCavityButton;
    private javax.swing.JButton createFromSelectionButton;
    private javax.swing.JCheckBox detailedListCheckBox;
    private javax.swing.JLabel dynamicFromFrameLabel;
    private javax.swing.JSpinner dynamicFromFrameSpinner;
    private javax.swing.JLabel dynamicSparseParameterLabel;
    private javax.swing.JSpinner dynamicSparsityParameterSpinner;
    private javax.swing.JLabel dynamicToFrameLabel;
    private javax.swing.JSpinner dynamicToFrameSpinner;
    private javax.swing.JPanel dynamicTunnelComputationPanel;
    private javax.swing.JLabel dynamicTunnelLabel;
    private javax.swing.JCheckBox excludeSelectionCheckBox;
    private javax.swing.JLabel includedResidueTypesLabel;
    private javax.swing.JPanel includedResidueTypesPanel;
    private javax.swing.JScrollPane includedResidueTypesScrollPane;
    private javax.swing.JRadioButton itemsRadioButton;
    private javax.swing.JLabel minProbeRadiusLabel;
    private javax.swing.JSpinner minProbeRadiusSpinner;
    private javax.swing.JButton restoreItemsButton;
    private javax.swing.JButton selectItemsButton;
    private javax.swing.JCheckBox showCenterConnectionCheckBox;
    private javax.swing.JButton showStartingPointButton;
    private javax.swing.JComboBox<Site> siteComboBox;
    private javax.swing.JPanel startingPointPanel;
    private javax.swing.JLabel xCoordLabel;
    private javax.swing.JSpinner xCoordSpinner;
    private javax.swing.JLabel yCoordLabel;
    private javax.swing.JSpinner yCoordSpinner;
    private javax.swing.JLabel zCoordLabel;
    private javax.swing.JSpinner zCoordSpinner;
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
}
