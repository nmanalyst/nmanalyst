package cz.caver.nma.gui;

import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Chain;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMADataType;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import static cz.caver.nma.gui.OpenModeFileWizardAction.showOpenWizard;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMACorrelationListener;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.nma.renderer.WaterArrowsRenderingType;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.DatasetEventListener;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.visitlab.renderer.events.IStructureRenderingListener;
import cz.visitlab.structure.controller.IStructureActivityListener;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.NumberFormatter;
import org.apache.commons.lang3.ArrayUtils;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = NMATopComponent.UNIQUE_NAME, iconBase = "resources/logo-GEAR-2.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
@ActionID(category = "Window", id = "#PACKAGE_NMATopComponent" + "." + NMATopComponent.UNIQUE_NAME)
@ActionReferences({
    @ActionReference(path = "Menu/Structure", position = 5, separatorAfter = 6),
    @ActionReference(path = "Toolbars/Computation", position = 5)})
@TopComponent.OpenActionRegistration(displayName = "#CTL_NMATopComponent", preferredID = NMATopComponent.UNIQUE_NAME)
@NbBundle.Messages({
    "CTL_NMATopComponent=Normal Mode Analysis",
    "HINT_NMATopComponent=Normal Mode Analysis",
    "PACKAGE_NMATopComponent=cz.caver.nma.gui"
})
public class NMATopComponent extends TopComponent implements NMAListener, NMACombinationListener, StructureListener, IStructureActivityListener, StructureModificationListener,
        WorkspaceStateListener, IStructureRenderingListener, TunnelListener, SelectionListener, DatasetEventListener, ItemListener, NMACorrelationListener {

    /**
     * The unique name under which this top component is registered in the
     * window manager.
     */
    public final static String UNIQUE_NAME = "NMATopComponent";
    private final StructureController structureController;
    private final NMAController nmaController;
    private RenderManager renderManager;
    protected final TunnelController tunnelController;
    protected final SelectionController selectionController;
    protected final WorkspaceController workspaceController;
    protected final StructureColorController structureColorController;
    /**
     * The default model for nma combo box.
     */
    protected final DefaultListModel<String> chainListModel = new DefaultListModel<>();
    protected final DefaultListModel<String> chainCompSelListModel = new DefaultListModel<>();
    protected final DefaultListModel<NMA> nmaListModel = new DefaultListModel<>();
    protected final DefaultListModel<NMA> nmaListSelModel = new DefaultListModel<>();

    protected Set<NMA> nmaListSelCurrentIndicesNMASet = new HashSet<>();

    protected HashMap<Structure, boolean[]> enabledFlagsChainByStruct = new HashMap<>();

    /**
     * The default model for selection combo box *
     */
    public final DefaultComboBoxModel<GlobalSelection> selectionComboBoxModel = new DefaultComboBoxModel<>();

    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;
    /**
     * Constructs and initializes this top component with default settings.
     */
    private ModeTrajectory modeTrajectoryTest = null;

    private boolean advancedSettings = false;
    private static final Log log = new Log(Functions.class);

    public NMATopComponent() {
        // The super constructors registers automatically this as a listener.

        // Registers the WorkspaceStateListener.
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        wc.addWorkspaceStateListener(this);

        // Initialize all components.
        initComponents();

        setName(Bundle.CTL_NMATopComponent());
        setToolTipText(Bundle.HINT_NMATopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

        // TODO finish
        ListSelectionModel model = nmaListSel.getSelectionModel();
        model.addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {

            }
        });

        init();
        SwingUtilities.invokeLater(() -> this.refresh(false));
        SwingUtilities.invokeLater(() -> refreshComboBoxes(true));
    }

    private void init(IDataset<? extends IDataItem_OLD> dataset) {
        dataset.registerListener(this);
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);

        nmaController.registerListener(this);
        renderManager.registerListener(this);
        tunnelController.addTunnelEventListener(this);
        workspaceController.addWorkspaceStateListener(this);

        initNumberSpinner(vertexThresholdSpinner, 0.0, 100.0, 0.4);
        initNumberSpinner(correlationsSpinner1, 95.0, 100.0, 95.0);
        initNumberSpinner(correlationsSpinnerNeg1, 95.0, 100.0, 95.0);

        jPanel1.setVisible(true);
    }

    private void initNumberSpinner(JSpinner spinner, double min, double max, double value) {
        SpinnerNumberModel numModel = new SpinnerNumberModel(value, min, max, 0.1);
        spinner.setModel(numModel);
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.###########"));
        enableImmediateValidation(spinner);
    }

    public void enableImmediateValidation(JSpinner spinner) {
        JSpinner.NumberEditor editor = (JSpinner.NumberEditor) spinner.getEditor();
        NumberFormatter formatter = (NumberFormatter) editor.getTextField().getFormatter();
        formatter.setCommitsOnValidEdit(true);
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane4 = new javax.swing.JScrollPane();
        nmaComputationPanel = new javax.swing.JPanel();
        nmaGetPanel = new javax.swing.JPanel();
        importButton = new javax.swing.JButton();
        modeWizardButton = new javax.swing.JButton();
        jLabel1 = new javax.swing.JLabel();
        computedForChainsjLabel = new javax.swing.JLabel();
        computeModes = new javax.swing.JButton();
        nmaTrajectoryPanel = new javax.swing.JPanel();
        computeTrajButton = new javax.swing.JButton();
        amplitudeLabel = new javax.swing.JLabel();
        amplitude = new javax.swing.JLabel();
        nmaChainSelectionLabel = new javax.swing.JLabel();
        nmaSlider = new javax.swing.JSlider();
        jScrollPane1 = new javax.swing.JScrollPane();
        chainList = new javax.swing.JList<>();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        trajToAllTunnelsCheckBox = new javax.swing.JCheckBox();
        isTrajMinimized = new javax.swing.JCheckBox();
        advancedSettingsCheckBox = new javax.swing.JCheckBox();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        modeRangeLowerJLabel = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        modeRangeSlider = new cz.caver.gui.rangeslider.RangeSlider();
        modeRangeUpperJLabel = new javax.swing.JLabel();
        jScrollPane5 = new javax.swing.JScrollPane();
        chainCompSelList = new javax.swing.JList<>();
        jLabel3 = new javax.swing.JLabel();
        nmaSelectionPanel = new javax.swing.JPanel();
        jScrollPane3 = new javax.swing.JScrollPane();
        nmaListSel = new javax.swing.JList<>();
        addModeButton = new javax.swing.JButton();
        removeModeButton = new javax.swing.JButton();
        jScrollPane2 = new javax.swing.JScrollPane();
        nmaList = new javax.swing.JList<>();
        nmaSelectedLabel = new javax.swing.JLabel();
        nmaAvailableLabel = new javax.swing.JLabel();
        nmaNMAPanel = new javax.swing.JPanel();
        jPanel2 = new javax.swing.JPanel();
        nmaVisualizationPanel1 = new javax.swing.JPanel();
        corrButton1 = new javax.swing.JButton();
        correlationStrategyButton1 = new javax.swing.JToggleButton();
        correlationsSpinner1 = new javax.swing.JSpinner();
        jLabel12 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        correlationsSpinnerNeg1 = new javax.swing.JSpinner();
        nmaVisualizationPanel = new javax.swing.JPanel();
        fluctButton = new javax.swing.JButton();
        vectorfieldRadioButton = new javax.swing.JRadioButton();
        jButton1 = new javax.swing.JButton();
        restoreColoringButton1 = new javax.swing.JButton();
        jPanel1 = new javax.swing.JPanel();
        chartButton = new javax.swing.JButton();
        VoronoiButton = new javax.swing.JButton();
        isWholeSetRadioButton = new javax.swing.JRadioButton();
        isMassWeightedRadioButton = new javax.swing.JRadioButton();
        isRawModesRadioButton = new javax.swing.JRadioButton();
        isOnlyCalphasRadioButton = new javax.swing.JRadioButton();
        isNmVecNormalizedRadioButton = new javax.swing.JRadioButton();
        selectionComboBox = new javax.swing.JComboBox<>();
        ClearVoronoiButton = new javax.swing.JButton();
        solutionComboBox = new javax.swing.JComboBox<>();
        jLabel2 = new javax.swing.JLabel();
        vertexThresholdSpinner = new javax.swing.JSpinner();
        snapshotChoiceJLabel = new javax.swing.JLabel();
        firstSnapshotJSpinner = new javax.swing.JSpinner();
        secondSnapshotJSpinner = new javax.swing.JSpinner();
        motionButton = new javax.swing.JButton();
        isAChainFilterRadioButton = new javax.swing.JRadioButton();

        setPreferredSize(new java.awt.Dimension(470, 400));

        jScrollPane4.setPreferredSize(new java.awt.Dimension(460, 846));

        nmaGetPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaGetPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), new java.awt.Color(0, 102, 255))); // NOI18N
        nmaGetPanel.setPreferredSize(new java.awt.Dimension(452, 46));

        importButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(importButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.importButton.text")); // NOI18N
        importButton.setMaximumSize(new java.awt.Dimension(119, 23));
        importButton.setMinimumSize(new java.awt.Dimension(119, 23));
        importButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                importButtonActionPerformed(evt);
            }
        });

        modeWizardButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(modeWizardButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeWizardButton.text")); // NOI18N
        modeWizardButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                modeWizardButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel1.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.text")); // NOI18N
        computedForChainsjLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.toolTipText")); // NOI18N

        computeModes.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeModes, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeModes.text")); // NOI18N
        computeModes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeModesActionPerformed(evt);
            }
        });

        nmaTrajectoryPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaTrajectoryPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaTrajectoryPanel.setPreferredSize(new java.awt.Dimension(175, 205));

        computeTrajButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeTrajButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeTrajButton.text")); // NOI18N
        computeTrajButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTrajButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(amplitudeLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitudeLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(amplitude, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitude.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(nmaChainSelectionLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaChainSelectionLabel.text")); // NOI18N

        nmaSlider.setMaximum(20);
        nmaSlider.setPaintTicks(true);
        nmaSlider.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider.toolTipText")); // NOI18N
        nmaSlider.setValue(5);
        nmaSlider.setName("Amplitude"); // NOI18N
        nmaSlider.setPreferredSize(new java.awt.Dimension(200, 25));
        nmaSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                nmaSliderStateChanged(evt);
            }
        });

        jScrollPane1.setPreferredSize(new java.awt.Dimension(100, 130));

        chainList.setModel(chainListModel);
        chainList.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        chainList.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                chainListMouseClicked(evt);
            }
        });
        jScrollPane1.setViewportView(chainList);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel5, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel5.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel6, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel6.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(trajToAllTunnelsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.trajToAllTunnelsCheckBox.text")); // NOI18N
        trajToAllTunnelsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                trajToAllTunnelsCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isTrajMinimized, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isTrajMinimized.text")); // NOI18N
        isTrajMinimized.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isTrajMinimizedActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(advancedSettingsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.advancedSettingsCheckBox.text")); // NOI18N
        advancedSettingsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedSettingsCheckBoxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout nmaTrajectoryPanelLayout = new javax.swing.GroupLayout(nmaTrajectoryPanel);
        nmaTrajectoryPanel.setLayout(nmaTrajectoryPanelLayout);
        nmaTrajectoryPanelLayout.setHorizontalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(computeTrajButton)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                                .addComponent(amplitudeLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(amplitude))
                            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                                .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 8, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(jLabel6)))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                        .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                            .addComponent(nmaChainSelectionLabel)
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addGap(126, 126, 126))
                        .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                            .addComponent(isTrajMinimized)
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                            .addComponent(trajToAllTunnelsCheckBox)))
                    .addComponent(advancedSettingsCheckBox))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        nmaTrajectoryPanelLayout.setVerticalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addGap(0, 2, Short.MAX_VALUE)
                        .addComponent(advancedSettingsCheckBox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(trajToAllTunnelsCheckBox)
                            .addComponent(isTrajMinimized))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(nmaChainSelectionLabel)))
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addComponent(computeTrajButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(amplitudeLabel)
                            .addComponent(amplitude))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(jLabel5)
                            .addComponent(jLabel6))))
                .addGap(0, 15, Short.MAX_VALUE))
        );

        org.openide.awt.Mnemonics.setLocalizedText(jLabel7, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel7.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel8, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel8.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(modeRangeLowerJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeRangeLowerJLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel10, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel10.text")); // NOI18N

        modeRangeSlider.setMinimum(7);
        modeRangeSlider.setLowerValue(7);
        modeRangeSlider.setUpperValue(33);
        modeRangeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeSliderStateChanged(evt);
            }
        });
        modeRangeSlider.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseReleased(java.awt.event.MouseEvent evt) {
                modeRangeSliderMouseReleased(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(modeRangeUpperJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeRangeUpperJLabel.text")); // NOI18N

        chainCompSelList.setModel(chainCompSelListModel);
        chainCompSelList.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                chainCompSelListMousePressed(evt);
            }
        });
        jScrollPane5.setViewportView(chainCompSelList);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel3.text")); // NOI18N

        javax.swing.GroupLayout nmaGetPanelLayout = new javax.swing.GroupLayout(nmaGetPanel);
        nmaGetPanel.setLayout(nmaGetPanelLayout);
        nmaGetPanelLayout.setHorizontalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addComponent(jLabel7)
                        .addGap(25, 25, 25)
                        .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 19, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addGap(10, 10, 10)
                                .addComponent(modeRangeLowerJLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(118, 118, 118)
                                .addComponent(modeRangeUpperJLabel))
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                        .addComponent(jLabel1)
                                        .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                            .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 84, javax.swing.GroupLayout.PREFERRED_SIZE)
                                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                            .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 65, javax.swing.GroupLayout.PREFERRED_SIZE)))
                                    .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(jLabel10))))
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(modeWizardButton))
                            .addComponent(computeModes, javax.swing.GroupLayout.PREFERRED_SIZE, 202, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(149, 149, 149)
                        .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaGetPanelLayout.createSequentialGroup()
                .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 604, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        nmaGetPanelLayout.setVerticalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(modeWizardButton))
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addGap(27, 27, 27)
                                .addComponent(computeModes))
                            .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(35, 35, 35))
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaGetPanelLayout.createSequentialGroup()
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel1)
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addGap(31, 31, 31)
                                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jScrollPane5, javax.swing.GroupLayout.PREFERRED_SIZE, 39, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)))
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addComponent(jLabel7, javax.swing.GroupLayout.Alignment.TRAILING)
                        .addComponent(jLabel8, javax.swing.GroupLayout.Alignment.TRAILING)
                        .addComponent(jLabel10, javax.swing.GroupLayout.Alignment.TRAILING))
                    .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(modeRangeLowerJLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 14, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeRangeUpperJLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 129, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        nmaSelectionPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectionPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        nmaListSel.setModel(nmaListSelModel);
        nmaListSel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                nmaListSelMousePressed(evt);
            }
        });
        nmaListSel.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                nmaListSelKeyReleased(evt);
            }
        });
        nmaListSel.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                nmaListSelValueChanged(evt);
            }
        });
        jScrollPane3.setViewportView(nmaListSel);

        org.openide.awt.Mnemonics.setLocalizedText(addModeButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.addModeButton.text")); // NOI18N
        addModeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addModeButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(removeModeButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.removeModeButton.text")); // NOI18N
        removeModeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeModeButtonActionPerformed(evt);
            }
        });

        nmaList.setModel(nmaListModel);
        jScrollPane2.setViewportView(nmaList);

        org.openide.awt.Mnemonics.setLocalizedText(nmaSelectedLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectedLabel.text")); // NOI18N
        nmaSelectedLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectedLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(nmaAvailableLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaAvailableLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaSelectionPanelLayout = new javax.swing.GroupLayout(nmaSelectionPanel);
        nmaSelectionPanel.setLayout(nmaSelectionPanelLayout);
        nmaSelectionPanelLayout.setHorizontalGroup(
            nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaSelectionPanelLayout.createSequentialGroup()
                .addGroup(nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(nmaSelectedLabel)
                    .addGroup(nmaSelectionPanelLayout.createSequentialGroup()
                        .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                            .addComponent(removeModeButton, javax.swing.GroupLayout.PREFERRED_SIZE, 50, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(addModeButton))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(nmaAvailableLabel)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 98, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );
        nmaSelectionPanelLayout.setVerticalGroup(
            nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaSelectionPanelLayout.createSequentialGroup()
                .addGroup(nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(nmaSelectedLabel)
                    .addComponent(nmaAvailableLabel))
                .addGroup(nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaSelectionPanelLayout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(nmaSelectionPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 161, Short.MAX_VALUE)
                            .addComponent(jScrollPane3)))
                    .addGroup(nmaSelectionPanelLayout.createSequentialGroup()
                        .addGap(33, 33, 33)
                        .addComponent(addModeButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(removeModeButton)))
                .addContainerGap())
        );

        nmaNMAPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaNMAPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaNMAPanel.setPreferredSize(new java.awt.Dimension(452, 515));

        nmaVisualizationPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel1.border.title"))); // NOI18N
        nmaVisualizationPanel1.setPreferredSize(new java.awt.Dimension(440, 81));

        org.openide.awt.Mnemonics.setLocalizedText(corrButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.corrButton1.text")); // NOI18N
        corrButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                corrButton1ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(correlationStrategyButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.correlationStrategyButton1.text")); // NOI18N
        correlationStrategyButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                correlationStrategyButton1ActionPerformed(evt);
            }
        });

        correlationsSpinner1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinner1StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel12, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel12.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel13, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel13.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel14, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel14.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel15, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel15.text")); // NOI18N

        correlationsSpinnerNeg1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinnerNeg1StateChanged(evt);
            }
        });

        javax.swing.GroupLayout nmaVisualizationPanel1Layout = new javax.swing.GroupLayout(nmaVisualizationPanel1);
        nmaVisualizationPanel1.setLayout(nmaVisualizationPanel1Layout);
        nmaVisualizationPanel1Layout.setHorizontalGroup(
            nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                        .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(corrButton1)
                            .addComponent(jLabel12))
                        .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                                .addGap(10, 10, 10)
                                .addComponent(correlationStrategyButton1))
                            .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(correlationsSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, 48, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(correlationsSpinnerNeg1, javax.swing.GroupLayout.PREFERRED_SIZE, 48, javax.swing.GroupLayout.PREFERRED_SIZE))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel15)
                                    .addComponent(jLabel13)))))
                    .addComponent(jLabel14))
                .addGap(0, 283, Short.MAX_VALUE))
        );
        nmaVisualizationPanel1Layout.setVerticalGroup(
            nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanel1Layout.createSequentialGroup()
                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(corrButton1)
                    .addComponent(correlationStrategyButton1))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(correlationsSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel12)
                    .addComponent(jLabel13))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaVisualizationPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel14)
                    .addComponent(jLabel15)
                    .addComponent(correlationsSpinnerNeg1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );

        nmaVisualizationPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel.border.title"))); // NOI18N
        nmaVisualizationPanel.setPreferredSize(new java.awt.Dimension(440, 81));

        org.openide.awt.Mnemonics.setLocalizedText(fluctButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.fluctButton.text")); // NOI18N
        fluctButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                fluctButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(vectorfieldRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.vectorfieldRadioButton.text")); // NOI18N
        vectorfieldRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                vectorfieldRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jButton1.text")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(restoreColoringButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.restoreColoringButton1.text")); // NOI18N
        restoreColoringButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreColoringButton1ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout nmaVisualizationPanelLayout = new javax.swing.GroupLayout(nmaVisualizationPanel);
        nmaVisualizationPanel.setLayout(nmaVisualizationPanelLayout);
        nmaVisualizationPanelLayout.setHorizontalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(fluctButton)
                .addGap(18, 18, 18)
                .addComponent(vectorfieldRadioButton)
                .addGap(18, 18, 18)
                .addComponent(restoreColoringButton1, javax.swing.GroupLayout.PREFERRED_SIZE, 130, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton1)
                .addContainerGap(88, Short.MAX_VALUE))
        );
        nmaVisualizationPanelLayout.setVerticalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(fluctButton)
                    .addComponent(vectorfieldRadioButton)
                    .addComponent(jButton1)
                    .addComponent(restoreColoringButton1))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout jPanel2Layout = new javax.swing.GroupLayout(jPanel2);
        jPanel2.setLayout(jPanel2Layout);
        jPanel2Layout.setHorizontalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addGroup(jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 595, Short.MAX_VALUE)
                    .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 595, Short.MAX_VALUE))
                .addGap(0, 0, Short.MAX_VALUE))
        );
        jPanel2Layout.setVerticalGroup(
            jPanel2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel2Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 57, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        nmaVisualizationPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel.AccessibleContext.accessibleName")); // NOI18N

        jPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jPanel1.border.title"))); // NOI18N
        jPanel1.setPreferredSize(new java.awt.Dimension(440, 200));

        org.openide.awt.Mnemonics.setLocalizedText(chartButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.chartButton.text")); // NOI18N
        chartButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chartButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(VoronoiButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.VoronoiButton.text")); // NOI18N
        VoronoiButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                VoronoiButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isWholeSetRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isWholeSetRadioButton.text")); // NOI18N
        isWholeSetRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isWholeSetRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isMassWeightedRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isMassWeightedRadioButton.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(isRawModesRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isRawModesRadioButton.text")); // NOI18N
        isRawModesRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isRawModesRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isOnlyCalphasRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isOnlyCalphasRadioButton.text")); // NOI18N
        isOnlyCalphasRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isOnlyCalphasRadioButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isNmVecNormalizedRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isNmVecNormalizedRadioButton.text")); // NOI18N
        isNmVecNormalizedRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isNmVecNormalizedRadioButtonActionPerformed(evt);
            }
        });

        selectionComboBox.setModel(selectionComboBoxModel);
        selectionComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectionComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(ClearVoronoiButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.ClearVoronoiButton.text")); // NOI18N
        ClearVoronoiButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                ClearVoronoiButtonActionPerformed(evt);
            }
        });

        solutionComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Solution 1: Avg + Vd corr", "Solution 2: VdVert closest to 3", "Solution 3: VdVert closest to 3, Avg 2,1", "Solution 4: Sol1 + Thresh + Vis", "Solution 6: Threshold Proj" }));
        solutionComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                solutionComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel2, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel2.text")); // NOI18N

        vertexThresholdSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                vertexThresholdSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(snapshotChoiceJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.snapshotChoiceJLabel.text")); // NOI18N

        firstSnapshotJSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                firstSnapshotJSpinnerStateChanged(evt);
            }
        });

        secondSnapshotJSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                secondSnapshotJSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(motionButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.motionButton.text")); // NOI18N
        motionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                motionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(isAChainFilterRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isAChainFilterRadioButton.text")); // NOI18N
        isAChainFilterRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isAChainFilterRadioButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(snapshotChoiceJLabel)
                        .addGap(18, 18, 18)
                        .addComponent(ClearVoronoiButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jLabel2))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(17, 17, 17)
                        .addComponent(motionButton)
                        .addGap(18, 18, 18)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(isNmVecNormalizedRadioButton)
                            .addComponent(isAChainFilterRadioButton))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 58, Short.MAX_VALUE)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(isOnlyCalphasRadioButton)
                            .addComponent(isWholeSetRadioButton)
                            .addComponent(isRawModesRadioButton)
                            .addComponent(isMassWeightedRadioButton))))
                .addGap(179, 179, 179))
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(solutionComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(chartButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(secondSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(selectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 86, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(firstSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(vertexThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(VoronoiButton))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(solutionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(secondSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(selectionComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(firstSnapshotJSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(vertexThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(chartButton)
                        .addComponent(VoronoiButton))
                    .addComponent(isMassWeightedRadioButton, javax.swing.GroupLayout.Alignment.TRAILING))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(snapshotChoiceJLabel)
                    .addComponent(ClearVoronoiButton)
                    .addComponent(jLabel2)
                    .addComponent(isWholeSetRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(motionButton)
                        .addComponent(isNmVecNormalizedRadioButton))
                    .addComponent(isRawModesRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(isAChainFilterRadioButton)
                    .addComponent(isOnlyCalphasRadioButton))
                .addGap(9, 9, 9))
        );

        javax.swing.GroupLayout nmaNMAPanelLayout = new javax.swing.GroupLayout(nmaNMAPanel);
        nmaNMAPanel.setLayout(nmaNMAPanelLayout);
        nmaNMAPanelLayout.setHorizontalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addGroup(nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                        .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 595, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 2, Short.MAX_VALUE)))
                .addGap(9, 9, 9))
        );
        nmaNMAPanelLayout.setVerticalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jPanel2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 169, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(48, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout nmaComputationPanelLayout = new javax.swing.GroupLayout(nmaComputationPanel);
        nmaComputationPanel.setLayout(nmaComputationPanelLayout);
        nmaComputationPanelLayout.setHorizontalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                    .addComponent(nmaNMAPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 616, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, nmaComputationPanelLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(nmaGetPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 616, Short.MAX_VALUE))
                .addContainerGap(335, Short.MAX_VALUE))
        );
        nmaComputationPanelLayout.setVerticalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 280, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 444, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(8118, Short.MAX_VALUE))
        );

        jScrollPane4.setViewportView(nmaComputationPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 687, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void importButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_importButtonActionPerformed
        JFileChooser chooser = new JFileChooser(FileUtilities.CAVER_HOME_FOLDER);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        FileNameExtensionFilter filter = new FileNameExtensionFilter("*.txt, *.dat", "txt", "text", "dat", "data");
        chooser.setFileFilter(filter);
        if ((chooser.showDialog(null, "Select NMA file") != JFileChooser.CANCEL_OPTION)) {
            Structure structure = getSelectedStructure();
            // disable structure removal when a computation is being performed.
            StructureTopComponent stp = (StructureTopComponent) WindowManager.getDefault().findTopComponent("StructureTopComponent");
            if (stp != null) {
                stp.getStructurePanel(structure).setCloseEnabled(false);
            }

            nmaController.loadFile(structure, chooser.getSelectedFile())
                    .whenComplete((r, t) -> {
                        setNmaListSelWholeModeRangeSync();
                        java.awt.EventQueue.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                                nmaController.setActiveNmaListSelMapByStruct(getSelectedStructure(), nmaListSelContent);
                                setGUIEnabled(true, true, false);
                            }
                        });
                        // either fnished or failed, re-enable all GUI components
                        if (stp != null) {
                            stp.getStructurePanel(structure).setCloseEnabled(true);
                        }
                    });
        }
    }//GEN-LAST:event_importButtonActionPerformed

    private void modeWizardButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modeWizardButtonActionPerformed
        showOpenWizard(null);
    }//GEN-LAST:event_modeWizardButtonActionPerformed

    private void computeModesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeModesActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        nmaController.computeNormalModes()
                .whenComplete((r, t) -> {
                    setNmaListSelWholeModeRangeSync();
                    java.awt.EventQueue.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                            if (!nmaListSelModel.isEmpty()) {
                                nmaController.setActiveNmaListSelMapByStruct(getSelectedStructure(), nmaListSelContent);
                            }
                        }
                    });
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        setGUIEnabled(true, false, false);
                    });
                });
    }//GEN-LAST:event_computeModesActionPerformed

    private void advancedSettingsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_advancedSettingsCheckBoxActionPerformed
        advancedSettings = advancedSettingsCheckBox.isSelected();
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }//GEN-LAST:event_advancedSettingsCheckBoxActionPerformed

    private void computeTrajButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeTrajButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        Structure struct = nmaController.getSelectedStructure();
        // stops the animation playback if played?
        if (struct.isDynamic()) {
            DynamicsController.getDefault().setStructure(struct);
            DynamicsController.getDefault().stop();
        }

        // Gather modeTrajectory object state
        this.testModeTrajectory();

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (nmaListSelModel.isEmpty() && nmaController.getActiveNMAResultStructSetMap().get(struct) != null) {
                    List<NMA> wholeNMAList = new ArrayList<>(nmaController.getActiveNMAResultStructSetMap().get(struct).iterator().next()
                            .getNMAs().getNMAList().subList(getModeRangeSliderValueLower(), getModeRangeSliderValueUpper()));
                    nmaController.addModeInActiveCombination(struct, wholeNMAList);
                }

                structureController.lockStructureWrite(getSelectedStructure());

                if ((nmaController.getActiveTunnel() != null && nmaController.getActiveTunnel().getStructure().equals(struct))
                        || (nmaController.isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
                    if (!nmaController.getIsTunnelComputedByModeTraj(nmaController.getActiveTunnel())
                            && nmaController.getActiveTunnel().getTunnelSnapshotCount() > 1 // && (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) 
                            // && !nmaController.getActiveCombinationByStruct(structure).getNmalist().isEmpty())
                            // || !tunnelsComputedForMode.equals(nmaController.getActiveModeByStruct(structure)))
                            ) {
                        log.error("Computing Mode Trajectory failed");

                        int reply = JOptionPane.showConfirmDialog(null, "<html><body>Your tunnel trajectory imported from Caver3 computation:<br />   - was imported on a different structure deformation<br />"
                                + "<br />   - is not going to be in sync with the calculating structure deformation <br />"
                                + "<br />Your tunnel trajectory is going to be removed and recomputed. Would you like to continue?<br />"
                                + "</body></html>", "NMA Trajectory Computation", JOptionPane.YES_NO_OPTION);
                        if (reply == JOptionPane.NO_OPTION) {
                            return;
                        }
                    }
                }

                computeTrajetory();
            }
        });
    }//GEN-LAST:event_computeTrajButtonActionPerformed

    private void nmaSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_nmaSliderStateChanged
        this.amplitude.setText(String.format("%d", this.getAmplitudeSliderValue()));
    }//GEN-LAST:event_nmaSliderStateChanged

    private void chainListMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_chainListMouseClicked
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                actionChainListClick();
            }
        });
    }//GEN-LAST:event_chainListMouseClicked

    private void modeRangeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeSliderStateChanged
        this.modeRangeLowerJLabel.setText(String.format("%d", this.getModeRangeSliderValueLower()));
        this.modeRangeUpperJLabel.setText(String.format("%d", this.getModeRangeSliderValueUpper()));
    }//GEN-LAST:event_modeRangeSliderStateChanged

    private void addModeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addModeButtonActionPerformed
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (nmaList.getSelectedIndex() != -1) {
                    Structure struct = nmaController.getSelectedStructure();
                    NMA value = nmaList.getModel().getElementAt(nmaList.getSelectedIndex());
                    if (nmaController.getActiveCombinationByStruct(struct) != null) {
                        nmaController.addModeInActiveCombination(struct, nmaList.getSelectedValuesList());
                    } else if (!nmaListSelModel.isEmpty()) {
                        List<NMA> tempListNMA = IntStream.range(0, nmaListSelModel.size()).mapToObj(nmaListSelModel::get).collect(Collectors.toList());
                        tempListNMA.add(value);
                        nmaController.addModeInActiveCombination(struct, tempListNMA);
                    } else if (nmaList.getSelectedValuesList().size() > 1) {
                        nmaController.addModeInActiveCombination(struct, nmaList.getSelectedValuesList());
                    } else {
                        nmaController.setActiveModeByStruct(struct, value);
                    }
                    List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    nmaController.setActiveNmaListSelMapByStruct(nmaController.getSelectedStructure(), nmaListSelContent);
                    setGUIEnabled(true, true, true);
                }
            }
        });
    }//GEN-LAST:event_addModeButtonActionPerformed

    private void removeModeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeModeButtonActionPerformed
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (!nmaListSel.getSelectedValuesList().isEmpty()) {
                    if (nmaListSel.getSelectedValuesList().size() > 1) {
                        nmaController.removeModeInActiveCombination(nmaController.getSelectedStructure(), nmaListSel.getSelectedValuesList());
                        nmaController.getNmaListSelIndexMapByStruct().remove(nmaController.getSelectedStructure());
                        for (Iterator<NMA> iterator = nmaListSel.getSelectedValuesList().iterator();
                                iterator.hasNext(); /*empty*/) {
                            NMA c = iterator.next();
                            removeModeFromNmaListSel(c);
                            iterator.remove();
                        }
                    } else {
                        if (nmaListSel.getSelectedIndex() <= nmaListSelModel.size() - 1) {
                            removeModeFromNmaListSel((NMA) nmaListSel.getSelectedValue());
                        }
                        // Added removal of single mode before removing it in combination, and in active selected indices map
                        nmaController.getNmaListSelIndexMapByStruct().remove(nmaController.getSelectedStructure());
                        nmaController.removeModeInActiveModeStructMap(nmaController.getSelectedStructure());
                    }
                    // TODO with valueChange listener on nmaListSel, selected content is conserved. Commenting to avoid re-adding
                    //List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    //nmaController.addModeInActiveCombination(nmaController.getSelectedStructure(), nmaListSelContent);
                }
                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                nmaController.setActiveNmaListSelMapByStruct(nmaController.getSelectedStructure(), nmaListSelContent);
                setGUIEnabled(true, true, true);
            }
        });
    }//GEN-LAST:event_removeModeButtonActionPerformed

    private void fluctButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_fluctButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        structureController.lockStructureWrite(getSelectedStructure());
        nmaController.computeFluctuations((NMAResult) nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()), (List<String>) chainList.getSelectedValuesList())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        setGUIEnabled(true, false, false);
                        // Color change for FLuctuations
                        ColoringStrategy nmaColoringStrategy = structureColorController
                                .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
                        try {
                            structureColorController.applyColoringStrategy(nmaColoringStrategy);
                        } catch (NullPointerException ex) {
                            /*ColorSchemeManager cSM = Lookup.getDefault().lookup(ColorSchemeManager.class);
                            cSM.addColorScheme(new ColorScheme.Builder("TEST").build());
                            ColorProfile cpf = new ColorProfile(Lookup.getDefault().lookup(ColorController.class), structureColorController.getColoringGroups().iterator().next());
                            nmaColoringStrategy.setColorScheme(cSM.getColorScheme(nmaColoringStrategy, "TEST"), cpf);
                            structureColorController.setColoringStrategy(nmaColoringStrategy, nmaController.getPreviousStructure());
                            structureColorController.applyColoringStrategy(nmaColoringStrategy);*/
                        } finally {
                            structureController.unlockStructureWrite(getSelectedStructure());
                        }
                        nmaController.setIsColorStrategyFluctWanted(true);
                        structureColorController.fireColoringChanged();
                    });
                });
    }//GEN-LAST:event_fluctButtonActionPerformed

    private void vectorfieldRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_vectorfieldRadioButtonActionPerformed
        if (vectorfieldRadioButton.isSelected()) {
            renderManager.activateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
        } else {
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
        }
        nmaController.setIsVectorField(vectorfieldRadioButton.isSelected());
    }//GEN-LAST:event_vectorfieldRadioButtonActionPerformed

    private void chartButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        nmaController.setBoolSR(false);
        nmaController.testModeExploration(false);
        Tunnel tunnelFromComp = null;

        tunnelFromComp = nmaController.getActiveTunnel();

        nmaController.computeChart((NMAResult) nmaController.getLatestActiveNMAResultByStruct(nmaController.getPreviousStructure()), (List<String>) chainList.getSelectedValuesList(),
                tunnelFromComp)
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                });
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }//GEN-LAST:event_chartButtonActionPerformed

    private void VoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_VoronoiButtonActionPerformed
        Tunnel tunnel = nmaController.getActiveTunnel();

        nmaController.clearVoronoiBuffers();
        GlobalSelection sel = (GlobalSelection) selectionComboBox.getSelectedItem();
        nmaController.computeVoronoiDiagram(getSelectedStructure(), new ArrayList<>(sel.getAtoms()));
        nmaController.visualizeVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe());
    }//GEN-LAST:event_VoronoiButtonActionPerformed

    private void isWholeSetRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isWholeSetRadioButtonActionPerformed
        nmaController.setIsWholeSet(isWholeSetRadioButton.isSelected());
    }//GEN-LAST:event_isWholeSetRadioButtonActionPerformed

    private void isRawModesRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isRawModesRadioButtonActionPerformed
        nmaController.setIsRawModes(isRawModesRadioButton.isSelected());
    }//GEN-LAST:event_isRawModesRadioButtonActionPerformed

    private void isOnlyCalphasRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isOnlyCalphasRadioButtonActionPerformed
        nmaController.setIsOnlyCalphas(isOnlyCalphasRadioButton.isSelected());
    }//GEN-LAST:event_isOnlyCalphasRadioButtonActionPerformed

    private void isNmVecNormalizedRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isNmVecNormalizedRadioButtonActionPerformed
        nmaController.setIsNmVecNormalized(isNmVecNormalizedRadioButton.isSelected());
    }//GEN-LAST:event_isNmVecNormalizedRadioButtonActionPerformed

    private void selectionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectionComboBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_selectionComboBoxActionPerformed

    private void ClearVoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ClearVoronoiButtonActionPerformed
        nmaController.clearVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe());
    }//GEN-LAST:event_ClearVoronoiButtonActionPerformed

    private void solutionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_solutionComboBoxActionPerformed
        nmaController.setActiveTunnelSolution(solutionComboBox.getSelectedItem());
    }//GEN-LAST:event_solutionComboBoxActionPerformed

    private void vertexThresholdSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_vertexThresholdSpinnerStateChanged
        nmaController.setVertexThreshold(getPreciseDoubleValue(vertexThresholdSpinner));
    }//GEN-LAST:event_vertexThresholdSpinnerStateChanged

    private void firstSnapshotJSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_firstSnapshotJSpinnerStateChanged
        nmaController.setFirstSnapshotForComparison((Integer) firstSnapshotJSpinner.getValue());
    }//GEN-LAST:event_firstSnapshotJSpinnerStateChanged

    private void secondSnapshotJSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_secondSnapshotJSpinnerStateChanged
        nmaController.setSecondSnapshotForComparison((Integer) secondSnapshotJSpinner.getValue());
    }//GEN-LAST:event_secondSnapshotJSpinnerStateChanged

    private void motionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_motionButtonActionPerformed
        if (!nmaController.getVoronoiSpheresSnapMap().isEmpty()) {
            nmaController.setEmptyVoronoiSpheresSnapMap();
        }

        renderManager.activateStructureRenderingType(WaterArrowsRenderingType.WATER_ARROW_3D);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI_VERTICES);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI);
        renderManager.refresh();
        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_motionButtonActionPerformed

    private void isAChainFilterRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isAChainFilterRadioButtonActionPerformed
        nmaController.setIsAChainFilter(isAChainFilterRadioButton.isSelected());
    }//GEN-LAST:event_isAChainFilterRadioButtonActionPerformed

    private void modeRangeSliderMouseReleased(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_modeRangeSliderMouseReleased
        nmaController.setModeRangeSliderValue(this.getModeRangeSliderValueLower() - 1, this.getModeRangeSliderValueUpper());
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                actionSetWholeModeListFromSliderAsync();
            }
        });
    }//GEN-LAST:event_modeRangeSliderMouseReleased

    private void nmaListSelMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_nmaListSelMousePressed
        /*if (nmaListSel.locationToIndex(evt.getPoint()) != -1) {
            java.awt.EventQueue.invokeLater(new Runnable() {
                @Override
                public void run() {
                    Structure struct = nmaController.getSelectedStructure();
                    NMA value = (NMA) nmaListSel.getSelectedValue();
                    Set<Integer> listSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
                    List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent);
                    if (nmaController.getNmaListSelIndexMapByStruct().get(struct) == null
                            || !nmaController.getNmaListSelIndexMapByStruct().get(struct).containsAll(listSel)) {
                        // First selection of Mode(s) in nmaListSel
                        if (nmaListSel.getSelectedValuesList().size() == 1) {
                            if (!nmaController.isActiveByStruct(struct, value)) {
                                nmaController.getNmaListSelIndexMapByStruct().put(struct, listSel);
                                if (nmaController.getActiveModeByStruct(struct) == null) {
                                    nmaController.setActiveModeByStruct(struct, value);
                                } else {
                                    // Active Mode was already set and must be unset
                                    nmaController.removeModeInActiveModeStructMap(struct);
                                    nmaController.setActiveModeByStruct(struct, value);
                                }
                            }
                        } else {
                            // Replace to modeCombination. And remove activeModeStruct to only consider modeCombination
                            addModeSubSelToCombination(struct, listSel);
                        }
                    } else {
                        // Deselect mode (in nmaListSel) on click
                        if (nmaController.getNmaListSelIndexMapByStruct().get(struct) != null) {
                            List<NMA> tempListNMA = new ArrayList<>();
                            // CTRL pressed
                            if ((evt.getModifiers() & ActionEvent.CTRL_MASK) == ActionEvent.CTRL_MASK) {

                                Integer tempInt = nmaListSelContent.indexOf(value);
                                nmaController.getNmaListSelIndexMapByStruct().get(struct).remove(tempInt);
                                if (!nmaListSelModel.isEmpty() && tempInt <= nmaListSelModel.size() - 1) {
                                    removeIndexIntervalFromNmaListSel(tempInt, tempInt);
                                }
                                //nmaController.setActiveNmaListSelMapByStruct(struct, stockList);
                                for (int i : nmaController.getNmaListSelIndexMapByStruct().get(struct)) {
                                    if (i < nmaListSelModel.getSize()) {
                                        tempListNMA.add(nmaListSelModel.getElementAt(i));
                                    }
                                }
                                if (tempListNMA.size() == 1) {
                                    nmaController.setActiveModeByStruct(struct, tempListNMA.get(0));
                                } else if (tempListNMA.size() > 1) {
                                    nmaController.replaceModeListInActiveCombination(struct, tempListNMA, true);
                                } else if (tempListNMA.isEmpty() && nmaController.getActiveCombinationByStruct(struct).getNmalist().isEmpty()) {
                                    nmaController.addModeInActiveCombination(struct, nmaListSelContent);
                                } else {
                                    nmaController.removeModeInActiveModeStructMap(struct);
                                    nmaController.addModeInActiveCombination(struct, nmaListSelContent);
                                }
                            } else if ((evt.getModifiers() & ActionEvent.SHIFT_MASK) == ActionEvent.SHIFT_MASK) {
                                System.out.println("TEST");
                                addModeSubSelToCombination(struct, listSel);
                            } else {
                                // Mode is deselected
                                NMA mode = nmaListSelModel.getElementAt(listSel.iterator().next());
                                if (nmaController.getActiveModeByStruct(struct) != mode
                                        && listSel.size() == 1) {
                                    nmaController.getNmaListSelIndexMapByStruct().put(struct, listSel);
                                    nmaController.setActiveModeByStruct(struct, mode);
                                } else {
                                    nmaController.removeModeInActiveModeStructMap(struct);
                                    nmaController.addModeInActiveCombination(struct, nmaListSelContent);
                                    int tempInt = listSel.iterator().next();
                                    if (!nmaListSelModel.isEmpty() && tempInt <= nmaListSelModel.size() - 1) {
                                        removeIndexIntervalFromNmaListSel(tempInt, tempInt);
                                    }
                                    nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent);
                                    nmaController.getNmaListSelIndexMapByStruct().put(struct, Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet()));
                                }
                            }
                        }
                    }
                    refreshGUI(false);
                }
            });
        }*/
    }//GEN-LAST:event_nmaListSelMousePressed

    private void trajToAllTunnelsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_trajToAllTunnelsCheckBoxActionPerformed
        nmaController.setTrajToAllTunnels(trajToAllTunnelsCheckBox.isSelected());
    }//GEN-LAST:event_trajToAllTunnelsCheckBoxActionPerformed

    private void nmaListSelKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_nmaListSelKeyReleased
        /*if (evt.isControlDown() && evt.getKeyCode() == KeyEvent.VK_A) {
            java.awt.EventQueue.invokeLater(new Runnable() {
                @Override
                public void run() {
                    Structure struct = nmaController.getSelectedStructure();
                    Set<Integer> listSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
                    addModeSubSelToCombination(struct, listSel);
                }
            });
        }*/
    }//GEN-LAST:event_nmaListSelKeyReleased

    private void corrButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_corrButton1ActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        if (nmaController.getIsCorrelationStickGoodStructMap() != null
                && nmaController.getIsCorrelationStickGoodStructMap().get(getSelectedStructure()) != null) {
            correlationStrategyButton1.setSelected(nmaController.getIsCorrelationStickGoodStructMap().get(getSelectedStructure()));
        } else {
            correlationStrategyButton1.setSelected(true);
        }
        nmaController.computeCorrelations((NMAResult) nmaController.getLatestActiveNMAResultByStruct(nmaController.getPreviousStructure()), (List<String>) chainList.getSelectedValuesList())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    renderManager.activateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
                });
    }//GEN-LAST:event_corrButton1ActionPerformed

    private void correlationStrategyButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_correlationStrategyButton1ActionPerformed
        // TODO Comment for fun: Weird reverse logic for this toggle button
        if (correlationStrategyButton1.isSelected()) {
            nmaController.activateCorrelationStrategy(renderManager)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        } else {
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
        }
    }//GEN-LAST:event_correlationStrategyButton1ActionPerformed

    private void correlationsSpinner1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinner1StateChanged
        NMAController.getDefault().setCorrelationThreshold((float) getPreciseDoubleValue(correlationsSpinner1) / 100f);
    }//GEN-LAST:event_correlationsSpinner1StateChanged

    private void restoreColoringButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreColoringButton1ActionPerformed
        ColoringStrategy atomColoringStrategy = structureColorController
                .getColoringStrategy(structureColorController.ATOM_COLORING_TYPE, "Atom element (structure)");
        structureColorController.applyColoringStrategy(atomColoringStrategy);
        try {
            structureColorController.fireColoringChanged();
        } catch (NullPointerException ex) {
            RenderingRefresher.requestRefresh();
            nmaController.setIsColorStrategyFluctWanted(false);
        }
        nmaController.setIsColorStrategyFluctWanted(false);
    }//GEN-LAST:event_restoreColoringButton1ActionPerformed

    private void correlationsSpinnerNeg1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinnerNeg1StateChanged
        NMAController.getDefault().setCorrelationThresholdNeg((float) getPreciseDoubleValue(correlationsSpinnerNeg1) / 100f);
    }//GEN-LAST:event_correlationsSpinnerNeg1StateChanged

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        nmaController.selectActiveTunnelLiningResidues(nmaController.getActiveTunnel());
    }//GEN-LAST:event_jButton1ActionPerformed

    private void isTrajMinimizedActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isTrajMinimizedActionPerformed
        nmaController.setTrajMinimized(isTrajMinimized.isSelected());
    }//GEN-LAST:event_isTrajMinimizedActionPerformed

    private void chainCompSelListMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_chainCompSelListMousePressed
        nmaController.setActiveChainCompSelList(chainCompSelList.getSelectedValuesList());
        setGUIEnabled(true, false, false);
    }//GEN-LAST:event_chainCompSelListMousePressed

    private void nmaListSelValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_nmaListSelValueChanged

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Structure struct = nmaController.getSelectedStructure();
                NMA value = (NMA) nmaListSel.getSelectedValue();
                Set<Integer> listSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent);

                if (listSel.size() == 1) {
                    // single mode is selecetd
                    if (!nmaController.isActiveByStruct(struct, value)) {
                        nmaController.getNmaListSelIndexMapByStruct().put(struct, listSel);
                        if (nmaController.getActiveModeByStruct(struct) == null) {
                            nmaController.setActiveModeByStruct(struct, value);
                        } else {
                            // Active Mode was already set and must be unset
                            nmaController.removeModeInActiveModeStructMap(struct);
                            nmaController.setActiveModeByStruct(struct, value);
                        }
                    }
                } else if (!listSel.isEmpty()) {
                    // combination is selected
                    // also adds to getNmaListSelIndexMapByStruct in function call
                    addModeSubSelToCombination(struct, listSel);
                } else if (!nmaListSelContent.isEmpty()) {
                    // nothing is selected, nmaListSel content is the combination
                    nmaController.removeModeInActiveModeStructMap(struct);
                    nmaController.addModeInActiveCombination(struct, nmaListSelContent);
                    /*int tempInt = listSel.iterator().next();
                    if (!nmaListSelModel.isEmpty() && tempInt <= nmaListSelModel.size() - 1) {
                        removeIndexIntervalFromNmaListSel(tempInt, tempInt);
                    }*/
                    nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent);
                    nmaController.getNmaListSelIndexMapByStruct().put(struct, Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet()));
                }
                refreshGUI(false);
            }
        });
    }//GEN-LAST:event_nmaListSelValueChanged

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton ClearVoronoiButton;
    private javax.swing.JButton VoronoiButton;
    private javax.swing.JButton addModeButton;
    private javax.swing.JCheckBox advancedSettingsCheckBox;
    private javax.swing.JLabel amplitude;
    private javax.swing.JLabel amplitudeLabel;
    private javax.swing.JList<String> chainCompSelList;
    private javax.swing.JList<String> chainList;
    private javax.swing.JButton chartButton;
    private javax.swing.JButton computeModes;
    private javax.swing.JButton computeTrajButton;
    private javax.swing.JLabel computedForChainsjLabel;
    private javax.swing.JButton corrButton1;
    private javax.swing.JToggleButton correlationStrategyButton1;
    private javax.swing.JSpinner correlationsSpinner1;
    private javax.swing.JSpinner correlationsSpinnerNeg1;
    private javax.swing.JSpinner firstSnapshotJSpinner;
    private javax.swing.JButton fluctButton;
    private javax.swing.JButton importButton;
    private javax.swing.JRadioButton isAChainFilterRadioButton;
    private javax.swing.JRadioButton isMassWeightedRadioButton;
    private javax.swing.JRadioButton isNmVecNormalizedRadioButton;
    private javax.swing.JRadioButton isOnlyCalphasRadioButton;
    private javax.swing.JRadioButton isRawModesRadioButton;
    private javax.swing.JCheckBox isTrajMinimized;
    private javax.swing.JRadioButton isWholeSetRadioButton;
    private javax.swing.JButton jButton1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel15;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JScrollPane jScrollPane5;
    private javax.swing.JLabel modeRangeLowerJLabel;
    private cz.caver.gui.rangeslider.RangeSlider modeRangeSlider;
    private javax.swing.JLabel modeRangeUpperJLabel;
    private javax.swing.JButton modeWizardButton;
    private javax.swing.JButton motionButton;
    private javax.swing.JLabel nmaAvailableLabel;
    private javax.swing.JLabel nmaChainSelectionLabel;
    private javax.swing.JPanel nmaComputationPanel;
    private javax.swing.JPanel nmaGetPanel;
    private javax.swing.JList<NMA> nmaList;
    private javax.swing.JList<NMA> nmaListSel;
    private javax.swing.JPanel nmaNMAPanel;
    private javax.swing.JLabel nmaSelectedLabel;
    private javax.swing.JPanel nmaSelectionPanel;
    private javax.swing.JSlider nmaSlider;
    private javax.swing.JPanel nmaTrajectoryPanel;
    private javax.swing.JPanel nmaVisualizationPanel;
    private javax.swing.JPanel nmaVisualizationPanel1;
    private javax.swing.JButton removeModeButton;
    private javax.swing.JButton restoreColoringButton1;
    private javax.swing.JSpinner secondSnapshotJSpinner;
    private javax.swing.JComboBox<GlobalSelection> selectionComboBox;
    private javax.swing.JLabel snapshotChoiceJLabel;
    private javax.swing.JComboBox<String> solutionComboBox;
    private javax.swing.JCheckBox trajToAllTunnelsCheckBox;
    private javax.swing.JRadioButton vectorfieldRadioButton;
    private javax.swing.JSpinner vertexThresholdSpinner;
    // End of variables declaration//GEN-END:variables

    private void computeTrajetory() {
        try {
            nmaController.computeTraj(getSelectedStructure())
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                        TopComponent dtc = WindowManager.getDefault().findTopComponent("DynamicsTopComponent");
                        if (!dtc.isOpened()) {
                            dtc.open();
                        }
                        dtc.requestActive();
                        DynamicsController.getDefault().play();
                    });
        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        } finally {
            structureController.unlockStructureWrite(getSelectedStructure());
            // re-enable structure removing
            StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                    .findTopComponent(StructureTopComponent.UNIQUE_ID);
            if (stc != null) {
                stc.getStructurePanel(getSelectedStructure()).setCloseEnabled(true);
            }
        }
    }

    private void actionSetWholeModeListFromSliderAsync() {
        Set<Integer> setSelIndices = new HashSet<>();
        if (!nmaListSelModel.isEmpty()) {
            setSelIndices = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
        }
        nmaListSelCurrentIndicesNMASet = setSelIndices.stream()
                .filter(s -> s <= nmaListSelModel.getSize() - 1)
                .map(i -> nmaListSelModel.getElementAt(i)).collect(Collectors.toSet());
        nmaListSelModel.removeAllElements();
        setNmaListSelWholeRangeAsync();
        List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
        nmaController.setActiveNmaListSelMapByStruct(getSelectedStructure(), nmaListSelContent);

        refreshComboBoxes(true);

        setGUIEnabled(true, true, false);
    }

    private void actionChainListClick() {
        Structure struct = nmaController.getSelectedStructure();
        //String selChainValue = (String) chainListModel.getElementAt(chainList.locationToIndex(evt.getPoint()));
        List<String> allChainList = IntStream.range(0, chainListModel.size()).mapToObj(chainListModel::get).collect(Collectors.toList());
        if (chainList.isEnabled()) {
            Set<Integer> listChainSelInd = Arrays.stream(chainList.getSelectedIndices()).boxed()
                    .filter(i -> enabledFlagsChainByStruct.get(struct)[i])
                    .collect(Collectors.toSet());
            List<String> filteredList
                    = IntStream.range(0, allChainList.size())
                            .filter(i -> {
                                return listChainSelInd.contains(i);
                            })
                            .mapToObj(allChainList::get)
                            .collect(Collectors.toList());
            List<Chain> structChains = struct.getChains().stream()
                    .filter(c -> filteredList.contains(c.getIdentifier()))
                    .collect(Collectors.toList());
            nmaController.setActiveChainListByStruct(struct, structChains);
            refreshGUI(false);
        }
    }

    /**
     *
     * @param struct
     * @param listSel
     */
    private void addModeSubSelToCombination(Structure struct, Set<Integer> listSel) {
        nmaController.getNmaListSelIndexMapByStruct().put(struct, listSel);
        if (!nmaController.getActiveCombinationByStruct(struct).getNmalist().containsAll(nmaListSel.getSelectedValuesList())
                || (nmaListSel.getSelectedValuesList().size() <= nmaController.getActiveCombinationByStruct(struct).getNmalist().size())) {
            if (nmaController.getActiveModeByStruct(struct) != null) {
                nmaController.removeModeInActiveModeStructMap(struct);
            }
            nmaController.replaceModeListInActiveCombination(struct, nmaListSel.getSelectedValuesList(), true);
        }
        if (nmaController.getActiveModeByStruct(struct) != null) {
            nmaController.removeModeInActiveModeStructMap(struct);
        }
    }

    private void setNmaListSelWholeRangeAsync() {
        if (nmaController.getActiveNMAResultStructSetMap().get(getSelectedStructure()) != null) {
            List<NMA> wholeNMAList = new ArrayList<>(nmaController.getActiveNMAResultStructSetMap().get(getSelectedStructure()).iterator().next().getNMAs().getNMAList().subList(getModeRangeSliderValueLower() - 1, getModeRangeSliderValueUpper()));
            if (nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                    && (!wholeNMAList.containsAll(nmaListSelCurrentIndicesNMASet) || nmaListSelCurrentIndicesNMASet.isEmpty())) {
                // Code to obtain the new selection indices. Not propagated down the active mode combination yet.
                /*Set<NMA> intersection = new HashSet<>(wholeNMAList);
                intersection.retainAll(nmaListSelCurrentIndicesNMASet);
                nmaController.getNmaListSelIndexMapByStruct().put(getSelectedStructure(), new HashSet<>(
                        intersection.stream().map(i -> wholeNMAList.indexOf(i)).collect(Collectors.toSet())));*/

                nmaController.getNmaListSelIndexMapByStruct().put(getSelectedStructure(), new HashSet<>());
            }
            if (nmaController.getActiveModeByStruct(getSelectedStructure()) != null) {
                if (nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure()) != null) {
                    nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure())
                            .remove(nmaController.getActiveNmaListSelMapByStruct(getSelectedStructure()).indexOf(nmaController.getActiveModeByStruct(getSelectedStructure())));
                }
                nmaController.removeModeInActiveModeStructMap(getSelectedStructure());
            } else if (nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null) {
                if (nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure()) != null) {
                    List<NMA> listSelNMA = nmaController.getActiveNmaListSelMapByStruct(getSelectedStructure());
                    NMACombination activeNMAComb = nmaController.getActiveCombinationByStruct(getSelectedStructure());
                    nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure())
                            .removeAll(activeNMAComb.getNmalist().stream().map(x -> listSelNMA.indexOf(x)).collect(Collectors.toList()));
                }
            }
            nmaController.replaceModeListInActiveCombination(getSelectedStructure(), wholeNMAList, false);
        }
    }

    private void setNmaListSelWholeModeRangeSync() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                setNmaListSelWholeRangeAsync();
            }
        });
    }

    private double getPreciseDoubleValue(JSpinner spinner) throws NumberFormatException {
        if (spinner != null) {
            JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
            BigDecimal bd = new BigDecimal(editor.getTextField().getText());

            if (Math.abs(bd.doubleValue() - (Double) spinner.getValue()) > 1e-3) {
                throw new NumberFormatException("Values doesn't correspond!");
            }

            return bd.doubleValue();
        }
        return 0d;
    }

    /**
     * Brings GUI up to date with the recent changes in the Analyst.
     *
     * @param refreshStructures if {@code true} the structure combo box will be
     * refreshed
     * @param refreshComboBoxes if {@code true} the GUI will we be
     * activated/deactivated
     */
    private void refreshComboBoxes(boolean refreshNma) {
        Structure structure = getSelectedStructure();
        if (structure != null) {
            if (selectionComboBoxModel.getSize() > 0) {
                selectionComboBoxModel.removeAllElements();
            }
            selectionController.getActiveSelections().forEach((globalSelection) -> selectionComboBoxModel.addElement(globalSelection));

            // Chain list data
            if (refreshNma) {

                List<Integer> ind = new ArrayList<>();
                List<String> selectedChains = chainList.getSelectedValuesList();
                List<String> structListString = structure.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList());
                for (String st : selectedChains) {
                    ind.add(structListString.indexOf(st));
                }

                chainListModel.removeAllElements();
                for (Chain ch : structure.getChains()) {
                    chainListModel.addElement(ch.getIdentifier());
                }

                refreshChainList(structure, chainCompSelList);

                nmaController.setActiveChainCompSelList(chainCompSelList.getSelectedValuesList());

                //java.awt.EventQueue.invokeLater(new Runnable() {
                //    @Override
                //    public void run() {
                sortNmaListContent(structure);

                if (nmaController.getNmaListSelIndexMapByStruct().get(nmaController.getSelectedStructure()) != null) {
                    Set<Integer> alreadySelectedIndex = nmaController.getNmaListSelIndexMapByStruct().get(nmaController.getSelectedStructure());
                    NMACombination activeComb = nmaController.getActiveCombinationByStruct(getSelectedStructure());
                    if (activeComb != null) {
                        Set<NMA> activeModes = activeComb.getNmalist();
                        if (alreadySelectedIndex.size() > 0 && alreadySelectedIndex.iterator().next() <= nmaListSelModel.getSize() - 1) {
                            SETSelectedIndicesNmaListSel(ArrayUtils.toObject(alreadySelectedIndex.stream().mapToInt(Number::intValue).toArray()));
                            List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                            nmaController.setActiveNmaListSelMapByStruct(nmaController.getSelectedStructure(), nmaListSelContent);
                        } else if (!activeModes.isEmpty()) {
                            refreshADDModesToNmaListSel(activeModes);
                        } else if (nmaListSelModel.getSize() > 0) {
                            System.out.println("TEST");
                        }
                    } else {
                        removeAllElementsFromNmaListSel();
                    }
                    setGUIEnabled(true, true, false);
                } else {
                    // TODO First refresh after adding The structure. Also from computed modes?
                    System.out.println("TEST");
                    /*nmaListSelModel.removeAllElements();
                    setNmaListSelWholeRangeAsync();
                    List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    nmaController.setActiveNmaListSelMapByStruct(getSelectedStructure(), nmaListSelContent);*/
                }
                //}
                //});

                if (nmaController.getLatestActiveNMAResultByStruct(structure) != null) {
                    StringBuilder sb = new StringBuilder();
                    List<String> computedForChainList = nmaController.getLatestActiveNMAResultByStruct(structure).getNMAs().getComputedForChainList();
                    List<String> chainListString = IntStream.range(0, chainListModel.size()).mapToObj(chainListModel::get).collect(Collectors.toList());
                    if (!computedForChainList.isEmpty()) {
                        computedForChainList.forEach(s -> sb.append(s).append(", "));
                        sb.setLength(sb.length() - 2);
                        computedForChainsjLabel.setText(sb.toString());

                        // Manage clickable chains in chainList based on computedCforChainList
                        List<String> differences = chainListString.stream()
                                .filter(element -> !computedForChainList.contains(element))
                                .collect(Collectors.toList());
                        boolean[] enabledFlags = new boolean[chainListString.size()];
                        Arrays.fill(enabledFlags, Boolean.TRUE);
                        enabledFlagsChainByStruct.put(structure, enabledFlags);

                        for (String chainStringInd : differences) {
                            enabledFlags[chainListModel.indexOf(chainStringInd)] = false;
                        }

                        Integer[] indices = new Integer[ind.size()];
                        ind.toArray(indices);
                        int[] chainIndArray = Arrays.stream(indices).mapToInt(Integer::intValue).toArray();
                        chainList.setSelectionModel(new DisabledItemSelectionModel());
                        chainList.setSelectedIndices(chainIndArray);

                        List<Chain> structChains = structure.getChains().stream()
                                .filter(c -> chainList.getSelectedValuesList().contains(c.getIdentifier()))
                                .collect(Collectors.toList());
                        nmaController.setActiveChainListByStruct(structure, structChains);

                        //chainList.setSelectionMode(ListSelectionModel.SINGLE_INTERVAL_SELECTION);
                        chainList.setCellRenderer(new DisabledItemListCellRenderer());
                    } else {
                        computedForChainsjLabel.setText("");
                    }
                } else {
                    computedForChainsjLabel.setText("");
                }
            }
        } else {
            if (refreshNma) {
                chainListModel.removeAllElements();
                nmaListModel.removeAllElements();
                nmaListSelModel.removeAllElements();
            }
        }
        // enable/disable rest of GUI
        if (chainListModel.getSize() > 0) {
            setGUIEnabled(true, true, false);
        } else {
            setGUIEnabled(false, true, true);
        }
    }

    protected void refreshDefaultSelectionChainList() {
        Structure struct = nmaController.getSelectedStructure();
        List<String> allChainList = IntStream.range(0, chainListModel.size()).mapToObj(chainListModel::get).collect(Collectors.toList());

        List<Integer> allChainListEnabledIndex = IntStream.range(0, chainListModel.size()).boxed()
                .filter(i -> enabledFlagsChainByStruct.get(struct)[i])
                .collect(Collectors.toList());

        List<String> filteredList
                = IntStream.range(0, allChainList.size())
                        .filter(i -> {
                            return allChainListEnabledIndex.contains(i);
                        })
                        .mapToObj(allChainList::get)
                        .collect(Collectors.toList());

        List<Chain> structChains = struct.getChains().stream()
                .filter(c -> filteredList.contains(c.getIdentifier()))
                .collect(Collectors.toList());

        chainList.setSelectedIndices(allChainListEnabledIndex.stream().mapToInt(Integer::intValue).toArray());

        nmaController.setActiveChainListByStruct(struct, structChains);
    }

    protected void refreshChainList(Structure structure, JList<String> listToRefresh) {
        DefaultListModel<String> listModel = (DefaultListModel<String>) listToRefresh.getModel();

        List<Integer> ind = new ArrayList<>();
        List<String> selectedChains = listToRefresh.getSelectedValuesList();

        listModel.removeAllElements();
        for (Chain ch : structure.getChains()) {
            listModel.addElement(ch.getIdentifier());
        }

        List<String> structListString = structure.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList());
        for (String st : selectedChains) {
            ind.add(structListString.indexOf(st));
        }
        Integer[] indices = new Integer[ind.size()];
        ind.toArray(indices);
        int[] chainIndArray = Arrays.stream(indices).mapToInt(Integer::intValue).toArray();
        listToRefresh.setSelectedIndices(chainIndArray);
        // Always select the first chain in the list?
        //if (ind.isEmpty()) {
        //    listToRefresh.setSelectedIndex(0);
        //}
    }

    @Override
    public void itemStateChanged(ItemEvent event) {
        List<String> chainListString = IntStream.range(0, chainListModel.size()).mapToObj(chainListModel::get).collect(Collectors.toList());
        String[] ITEMS = chainListString.stream().toArray(String[]::new);

        for (int index : chainCompSelList.getSelectedIndices()) {
            enabledFlagsChainByStruct.get(nmaController.getSelectedStructure())[index] = true;
        }
        chainList.repaint();
    }

    @Override
    public void onCorrelationThresholdChanged() {
    }

    @Override
    public void onCorrelationsComputed() {
    }

    @Override
    public void onCorrelationSticksChanged() {
        correlationStrategyButton1.setSelected(nmaController.getIsCorrelationStickGoodStructMap().get(getSelectedStructure()));
    }

    private class DisabledItemListCellRenderer extends DefaultListCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            Component comp = super.getListCellRendererComponent(list, value, index, false, false);
            JComponent jc = (JComponent) comp;
            boolean[] enabledFlags = enabledFlagsChainByStruct.get(nmaController.getSelectedStructure());
            if (enabledFlags != null && index <= enabledFlags.length - 1 && enabledFlags[index]) {
                if (isSelected /*& cellHasFocus*/) {
                    comp.setForeground(Color.black);
                    comp.setBackground(Color.green);
                } else {
                    comp.setForeground(Color.blue);
                }
                /*if (!isSelected) {
                    if ((value.toString()).trim().equals("yellow")) {
                        comp.setForeground(Color.orange);
                        comp.setBackground(Color.magenta);
                    }
                }*/
                return comp;
            }
            comp.setEnabled(false);
            return comp;
        }
    }

    private class DisabledItemSelectionModel extends DefaultListSelectionModel {

        private static final long serialVersionUID = 1L;

        @Override
        public void setSelectionInterval(int index0, int index1) {
            boolean[] enabledFlags = enabledFlagsChainByStruct.get(nmaController.getSelectedStructure());
            if (enabledFlags != null && enabledFlags[index0]) {
                super.setSelectionInterval(index0, index0);
            } else if (enabledFlags != null) {
                /*
                 * The previously selected index is before this one,
                 * so walk forward to find the next selectable item.
                 */
                if (getAnchorSelectionIndex() < index0) {
                    for (int i = index0; i < enabledFlags.length; i++) {
                        if (enabledFlags[i]) {
                            super.setSelectionInterval(i, i);
                            return;
                        }
                    }
                } /*
                 * Otherwise, walk backward to find the next selectable item.
                 */ else {
                    for (int i = index0; i >= 0; i--) {
                        if (enabledFlags[i]) {
                            super.setSelectionInterval(i, i);
                            return;
                        }
                    }
                }
            }
        }
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.Bundle.CTL_NMATopComponent());
        } else {
            setName(cz.caver.nma.gui.Bundle.CTL_NMATopComponent() + " (" + title + ")");
        }
    }

    public void refresh(boolean isTrajectoryExcluded) {
        if (loading) {
            return;
        }
        refreshGUI(isTrajectoryExcluded);

        Structure structure = getSelectedStructure();
        if (structure == null) {
            setGUIEnabled(false, true, false);
            return;
        }
        // single structure is selected
        nmaController.setPreviousStructure(structure);
        // currently active structure is set
        setWindowTitle(structure.getName());
        setComputationEnabled(true);

        Lookup.getDefault().lookup(NMAController.class).setVertexThreshold(getPreciseDoubleValue(vertexThresholdSpinner));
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

    private int getAmplitudeSliderValue() {
        return ((int) this.nmaSlider.getValue());
    }

    public int getModeRangeSliderValueLower() {
        return ((int) this.modeRangeSlider.getLowerValue());
    }

    public int getModeRangeSliderValueUpper() {
        return ((int) this.modeRangeSlider.getUpperValue());
    }

    public List<String> getSelectedListChains() {
        return (List<String>) chainList.getSelectedValuesList();
    }

    public JCheckBox getTrajToAllTunnelsCheckBox() {
        return trajToAllTunnelsCheckBox;
    }

    public JCheckBox getIsTrajMinimized() {
        return isTrajMinimized;
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI(boolean excludeTrajButton) {
        // window title with current structure is cleared
        setWindowTitle(null);

        // advanced settings
        nmaSelectionPanel.setVisible(advancedSettings);
        nmaNMAPanel.setVisible(advancedSettings);

        revalidate();
        setGUIEnabled(true, false, excludeTrajButton);
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    public void setGUIEnabled(boolean enabled, boolean isImportExcluded, boolean isTrajectoryExcluded) {
        setModeSelectionGUIEnabled(enabled);
        if (!isTrajectoryExcluded) {
            setTrajectoryGUIEnabled();
        }
        setModeVisualizationGUIEnabled(enabled);

        if (!isImportExcluded) {
            if (getSelectedStructure() != null) {
                setComputationEnabled(enabled);
            } else {
                setComputationEnabled(false);
            }
        }

        if (nmaComputationPanel != null) {
            nmaComputationPanel.revalidate();
            nmaComputationPanel.repaint();
        }
    }

    public void setComputationEnabled(boolean enabled) {
        if (importButton != null && modeWizardButton != null && computeModes != null) {
            importButton.setEnabled(enabled);
            modeWizardButton.setEnabled(enabled);
            computeModes.setEnabled(enabled
                    && !nmaController.getActiveChainCompSelList().isEmpty());
        }
    }

    private void setModeVisualizationGUIEnabled(boolean enabled) {
        if (fluctButton != null && corrButton1 != null && correlationStrategyButton1 != null && correlationsSpinner1 != null && vectorfieldRadioButton != null) {
            fluctButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            restoreColoringButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            jButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            corrButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            correlationStrategyButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            correlationsSpinner1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            correlationsSpinnerNeg1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            vectorfieldRadioButton.setEnabled(
                    Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                    && (/*Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    || */Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(getSelectedStructure()) != null)
                    && !nmaListSelModel.isEmpty());
            if (!vectorfieldRadioButton.isEnabled() && vectorfieldRadioButton.isSelected()) {
                vectorfieldRadioButton.setSelected(false);
            } else if (vectorfieldRadioButton.isEnabled() && renderManager.isStructureRenderingTypePresent(NMARenderingType.NMA_ARROW_VECTORFIELD)) {
                vectorfieldRadioButton.setSelected(true);
            }
        }
    }

    private void setTrajectoryGUIEnabled() {
        if (computeTrajButton != null && nmaSlider != null && chainList != null && amplitude != null) {
            nmaSlider.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(getSelectedStructure()) != null)
                    && !nmaListSelModel.isEmpty()
            );
            computeTrajButton.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(getSelectedStructure()) != null)
                    && !nmaListSelModel.isEmpty()
                    && !nmaController.getActiveChainListByStruct(getSelectedStructure()).isEmpty()
            );
            trajToAllTunnelsCheckBox.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(getSelectedStructure()) != null)
                    && !nmaListSelModel.isEmpty()
                    && nmaController.getActiveTunnel() != null);
            isTrajMinimized.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(getSelectedStructure()) != null)
                    && !nmaListSelModel.isEmpty()
            );
            //isTrajMinimized.setEnabled(false);
            chainList.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            amplitude.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(getSelectedStructure()) != null)
                    && !nmaListSelModel.isEmpty()
            );
        }
    }

    private void setModeSelectionGUIEnabled(boolean enabled) {
        if (nmaList != null && nmaListSel != null && addModeButton != null && removeModeButton != null) {
            nmaList.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            nmaListSel.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            addModeButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            removeModeButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);

            modeRangeLowerJLabel.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            modeRangeUpperJLabel.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            modeRangeSlider.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        }
    }

    /**
     * Enables/disables container and all of its descendants.
     *
     * @param enabled
     */
    private void setContainerEnabled(Container parent, boolean enabled) {
        for (Component c : parent.getComponents()) {
            c.setEnabled(enabled);
        }
    }

    public ModeTrajectory testModeTrajectory() {
        this.modeTrajectoryTest = new ModeTrajectory();

        modeTrajectoryTest.setAmplitude(this.getAmplitudeSliderValue());
        modeTrajectoryTest.setStructure(getSelectedStructure());

        modeTrajectoryTest.setTunnel(nmaController.getActiveTunnel());

        modeTrajectoryTest.setChains(nmaController.getActiveChainListByStruct(getSelectedStructure()));

        if (this.nmaController.getActiveModeTrajectoryStructSetMap().get(getSelectedStructure()) != null) {
            if (!this.nmaController.getActiveModeTrajectoryStructSetMap().get(getSelectedStructure()).contains(modeTrajectoryTest)) {
                // filtering out trajectories with empty AtomMapById

                this.nmaController.addActiveModeTrajectorySet(getSelectedStructure(), modeTrajectoryTest);
                return modeTrajectoryTest;
            } else {
                return modeTrajectoryTest;
            }
        } else if (!modeTrajectoryTest.getChains().isEmpty()) {
            this.nmaController.addActiveModeTrajectorySet(getSelectedStructure(), modeTrajectoryTest);
            return modeTrajectoryTest;
        }
        return null;
    }

    public JRadioButton getIsMassWeightedRadioButton() {
        return isMassWeightedRadioButton;
    }

    public JRadioButton getIsNmVecNormalizedRadioButton() {
        return isNmVecNormalizedRadioButton;
    }

    public JRadioButton getIsRawModesRadioButton() {
        return isRawModesRadioButton;
    }

    public JRadioButton getIsWholeSetRadioButton() {
        return isWholeSetRadioButton;
    }

    public JList<String> getChainList() {
        return chainList;
    }

    public JRadioButton getIsOnlyCalphasRadioButton() {
        return isOnlyCalphasRadioButton;
    }

    public JPanel getNmaComputationPanel() {
        return nmaComputationPanel;
    }

    public JList<NMA> getNmaListSel() {
        return nmaListSel;
    }

    @Override
    public void structureAdded(StructureEvent e) {
        if (getSelectedStructure() == null) {
            nmaController.setPreviousStructure(e.getStructure());
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // clear last structure if needed
        if (e.getStructure() == nmaController.getPreviousStructure()) {
            nmaController.setPreviousStructure(null);
        }
        SwingUtilities.invokeLater(() -> refreshComboBoxes(true));
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        SwingUtilities.invokeLater(() -> this.refresh(true));
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        // isOpened() boolean if TopComponent is opened
        if (!isOpened()) {
            return;
        }

        Structure structure = getSelectedStructure();
        if (structure != null) {
            structureSelected(structure);
        } else if (nmaController.getPreviousStructure() != null) {
            structureDeselected(nmaController.getPreviousStructure());
        }
        if (nmaController.getDataset(NMADataType.NMA) != null) {
            nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
        }
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                // force first time selection of chainList for default mode actions
                //refresh(false);
                refreshComboBoxes(true);

                // force first time selection of chainList for default mode actions
                if (/*chainList.getSelectedValuesList().isEmpty() && */!chainListModel.isEmpty()) {
                    if (!enabledFlagsChainByStruct.isEmpty() && enabledFlagsChainByStruct.containsKey(structure)) {
                        refreshDefaultSelectionChainList();
                    } else {
                        chainList.setSelectedIndex(0);
                        //actionChainListClick();
                    }
                    //chainList.setSelectedIndex(0);
                    //refreshChainList(structure, chainList);

                    //actionChainListClick();
                }
                actionSetWholeModeListFromSliderAsync();

                refresh(false);

                revalidate();
                repaint();
            }
        });
    }

    private void structureSelected(Structure structure) {
        // backup CAVER 3 starting site parameters
        // force site loading since controllers state may change during the load
        // synchronize with global CAVER 3 parameters
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        if (nmaController.getPreviousStructure() != null) {
            // sites may not be loaded yet
            structureDeselected(nmaController.getPreviousStructure());
        }
        // Keep track of previously selected structure
        if (structures.size() == 1) {
            nmaController.setPreviousStructure(structures.get(0));
        }

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                // JB: moved from controller
                setGUIEnabled(false, true, false);
                refresh(false);
                refreshComboBoxes(true);
            }
        });
    }

    private void structureDeselected(Structure structure) {
        // reset site in CAVER 3 parameters when structure is deselected
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {

    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {

    }

    @Override
    public void nmaResultAdded(NMAEvent e) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (!structureController.getActiveStructures().isEmpty()) {
                    setGUIEnabled(true, false, false);
                }

                refresh(false);
                refreshComboBoxes(true);

                // force first time selection of chainList for default mode actions
                if (/*chainList.getSelectedValuesList().isEmpty() &&*/!chainListModel.isEmpty()) {
                    if (!enabledFlagsChainByStruct.isEmpty() && enabledFlagsChainByStruct.containsKey(e.getStructure())) {
                        refreshDefaultSelectionChainList();
                    } else {
                        chainList.setSelectedIndex(0);
                        //actionChainListClick();
                    }
                    //refreshChainList(e.getStructure(), chainList);
                    //refreshDefaultSelectionChainList();
                    //actionChainListClick();
                }

                revalidate();
                repaint();
            }
        });
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        SwingUtilities.invokeLater(() -> {
            this.refresh(false);
            nmaController.getNmaListSelIndexMapByStruct().keySet().removeIf(k -> k.equals(nmaController.getSelectedStructure()));
        });
        SwingUtilities.invokeLater(() -> refreshComboBoxes(true));
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(true));
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
        nmaListSel.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                checkNmaListSelContentforSingleMode(getSelectedStructure());

                // select the activated single normal mode in nmaListSel
                Set<Integer> alreadySelectedIndices = nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure());
                if (alreadySelectedIndices != null) {
                    Integer[] indices = new Integer[alreadySelectedIndices.size()];
                    alreadySelectedIndices.toArray(indices);
                    boolean testInd = alreadySelectedIndices.stream().allMatch(i -> (i <= nmaListSelModel.size() - 1));
                    if (!nmaListSelModel.isEmpty() && testInd) {
                        SETSelectedIndicesNmaListSel(indices);
                    }
                } else {
                    List<NMA> tempNMAList = Arrays.asList(((DefaultListModel<NMA>) nmaListSelModel).toArray())
                            .stream()
                            .filter(NMA.class::isInstance)
                            .map(NMA.class::cast)
                            .collect(Collectors.toList());
                    int testIndNMAList = tempNMAList.indexOf(nmaController.getActiveModeByStruct(getSelectedStructure()));
                    if (!nmaListSelModel.isEmpty() && testIndNMAList <= nmaListSelModel.size() - 1) {
                        SETSelectedIndicesNmaListSel(ArrayUtils.toObject(new int[]{testIndNMAList}));
                    }
                }
                // TODO should reselecting mode 0 after removal be needed?
                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                nmaController.setActiveNmaListSelMapByStruct(getSelectedStructure(), nmaListSelContent);
            }
        });
    }

    @Override
    public void activeNMASetsChanged() {
        SwingUtilities.invokeLater(() -> this.refresh(false));
        SwingUtilities.invokeLater(() -> refreshComboBoxes(true));
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
    }

    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Structure struct = nmaController.getSelectedStructure();
                nmaListSel.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
                //nmaController.setActiveCombinationChart((GenericProperty) nmaController.getActiveCombinedChart());
                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                if (nmaController.getActiveCombinationByStruct(struct) != null
                        && nmaController.getNmaListSelIndexMapByStruct().get(struct) != null) {
                    // Check if some Modes are added to the combination
                    LinkedHashSet<NMA> tempActiveNMAList = nmaController.getActiveCombinationByStruct(struct).getNmalist();
                    if (tempActiveNMAList.size() > nmaListSelContent.size()) {
                        removeAllElementsFromNmaListSel();
                    }
                    checkNmaListSelContentforCombination(struct);
                    Set<Integer> alreadySelectedIndices = nmaController.getNmaListSelIndexMapByStruct().get(struct);
                    Integer[] indicesArray = new Integer[alreadySelectedIndices.size()];
                    alreadySelectedIndices.toArray(indicesArray);
                    try {
                        SETSelectedIndicesNmaListSel(indicesArray);
                    } catch (IndexOutOfBoundsException ex) {
                        throw new UnsupportedOperationException("Not supported yet.");
                    }
                    nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent);
                } else if (nmaController.getActiveCombinationByStruct(struct) != null) {
                    // First iteration of adding from the normal list one (or several) selected mode(s)
                    checkNmaListSelContentforCombination(struct);
                    if (nmaListSelModel.getSize() > 1) {
                        checkNmaListSelSelection(new HashSet<>(nmaController.getActiveCombinationByStruct(struct).getNmalist()));
                    } else if (nmaListSelModel.getSize() == 1) {
                        NMA value = nmaListSelModel.getElementAt(0);
                        if (!nmaController.isActiveByStruct(struct, value)) {
                            nmaController.setActiveModeByStruct(struct, value);
                        }
                    }
                }

                // Color change for FLuctuations
                nmaController.colorChangedFluctuations(nmaController.getSelectedStructure());
            }
        });
    }

    public void checkNmaListSelContentforCombination(Structure struct) {
        Set<NMA> activeModes = nmaController.getActiveCombinationByStruct(struct).getNmalist();
        nmaController.checkModeSelsForCombinationByStruct(struct);
        ADDModesToNmaListSel(activeModes);
        if (nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure()) != null) {
            //sortNmaListSelContent();
        } else {
            List<NMA> tempNMAList = Arrays.asList(((DefaultListModel<NMA>) nmaListSelModel).toArray())
                    .stream()
                    .filter(NMA.class::isInstance)
                    .map(NMA.class::cast)
                    .collect(Collectors.toList());
            List<NMA> modeFromComb = nmaController.getActiveCombinationByStruct(struct).getNmalist().stream().filter(n -> n.isSelected()).collect(Collectors.toList());
            if (tempNMAList.size() != modeFromComb.size()) {
                List<Integer> tempListint = new ArrayList<>();
                for (NMA nma : modeFromComb) {
                    boolean testInd = tempListint.stream().allMatch(i -> (i <= nmaListSelModel.size() - 1));
                    if (!nmaListSelModel.isEmpty() && testInd) {
                        tempListint.add(nmaListSelModel.indexOf(nma));
                    }
                }
                Integer[] indices = new Integer[tempListint.size()];
                tempListint.toArray(indices);
                boolean testInd = tempListint.stream().allMatch(i -> (i <= nmaListSelModel.size() - 1));
                if (!nmaListSelModel.isEmpty() && testInd) {
                    SETSelectedIndicesNmaListSel(indices);
                }
                nmaController.getNmaListSelIndexMapByStruct().put(getSelectedStructure(), new HashSet<>(tempListint));
            }
        }
    }

    public void checkNmaListSelContentforSingleMode(Structure struct) {
        NMA activeMode = nmaController.getActiveModeByStruct(struct);
        if (activeMode != null) {
            if (!activeMode.isSelected()) {
                activeMode.setSelected(true, true);
            }
            ADDModeToNmaListSel(activeMode);
        }
        Set<Integer> nmaListSelIndexList = nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure());
        if (nmaListSelIndexList != null && !nmaListSelIndexList.isEmpty()) {
            sortNmaListSelContent();
        }
    }

    public void sortNmaListContent(Structure structure) {
        if (nmaController.getLatestActiveNMAResultByStruct(structure) != null) {
            List<NMA> tempNMAList = nmaController.getLatestActiveNMAResultByStruct(structure).getNMAs().getNMAList()
                    .stream()
                    .filter(NMA.class::isInstance)
                    .filter(p -> p.getNumber() > 5)
                    .map(NMA.class::cast)
                    .collect(Collectors.toList());

            tempNMAList.sort(Comparator.comparing(NMA::getInternalId));

            nmaListModel.removeAllElements();
            for (NMA mode : tempNMAList) {
                if (!nmaListModel.contains(mode)) {
                    nmaListModel.addElement(mode);
                }
            }

        }
    }

    public void sortNmaListSelContent() {
        List<NMA> tempNMAList = Arrays.asList(((DefaultListModel<NMA>) nmaListSelModel).toArray())
                .stream()
                .filter(NMA.class::isInstance)
                .map(NMA.class::cast)
                .collect(Collectors.toList());
        tempNMAList.sort(Comparator.comparing(NMA::getInternalId));
        removeAllElementsFromNmaListSel();
        for (NMA mode : tempNMAList) {
            if (!nmaListSelModel.contains(mode)) {
                nmaListSelModel.addElement(mode);
            }
        }
    }

    public void sortNmaListSelIndexMapByStruct() {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                List<NMA> tempNMAList = Arrays.asList(((DefaultListModel<NMA>) nmaListSelModel).toArray())
                        .stream()
                        .filter(NMA.class::isInstance)
                        .map(NMA.class::cast)
                        .collect(Collectors.toList());

                // Get selected mode(s)
                List<NMA> tempNMASelList = new ArrayList<>();
                for (Integer i : nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure())) {
                    if (i != -1 && i < nmaListSelModel.getSize()) {
                        if (i <= nmaListSelModel.size() - 1) {
                            tempNMASelList.add(nmaListSelModel.getElementAt(i));
                        }
                    }
                }

                if (nmaController.getNmaListSelIndexMapByStruct().get(getSelectedStructure()) != null) {
                    List<Integer> tempListIndexSel = new ArrayList<>();
                    NMA activeNMA = nmaController.getActiveModeByStruct(getSelectedStructure());
                    Set<NMA> activeNMACombList = nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist();
                    if (tempNMASelList.size() == 1) {
                        if (tempNMASelList.get(0).equals(activeNMA)) {
                            tempListIndexSel.add(tempNMAList.indexOf(tempNMASelList.get(0)));
                        } else if (tempNMAList.contains(activeNMA)) {
                            tempListIndexSel.add(tempNMAList.indexOf(activeNMA));
                        }
                    } else if (tempNMASelList.size() > 1) {
                        if (tempNMASelList.containsAll(activeNMACombList)) {
                            for (NMA nm : tempNMASelList) {
                                tempListIndexSel.add(tempNMAList.indexOf(nm));
                            }
                        } else {
                            for (NMA nm : activeNMACombList) {
                                tempListIndexSel.add(tempNMAList.indexOf(nm));
                            }
                        }
                    }
                    if (!tempListIndexSel.isEmpty()) {
                        nmaController.getNmaListSelIndexMapByStruct().put(getSelectedStructure(), new HashSet<>(tempListIndexSel));
                    }
                }
            }
        });
    }

    /**
     *
     * @param tempActiveNMAList
     */
    public void checkNmaListSelSelection(Set<NMA> tempActiveNMAList) {
        List<Integer> tempListint = new ArrayList<>();
        for (NMA nma : tempActiveNMAList) {
            tempListint.add(nmaListSelModel.indexOf(nma));
        }
        if (nmaController.getNmaListSelIndexMapByStruct().get(nmaController.getSelectedStructure()) != null
                && tempListint.size() < nmaListSelModel.getSize()) {
            Integer[] indices = new Integer[tempListint.size()];
            tempListint.toArray(indices);
            boolean testInd = tempListint.stream().allMatch(i -> (i <= nmaListSelModel.size() - 1));
            if (!nmaListSelModel.isEmpty() && testInd) {
                SETSelectedIndicesNmaListSel(indices);
            }
            List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
            nmaController.setActiveNmaListSelMapByStruct(nmaController.getSelectedStructure(), nmaListSelContent);
        }
    }

    public void SETSelectedIndicesNmaListSel(Integer[] indices) {
        int[] selectedInd = Arrays.stream(indices).mapToInt(Integer::intValue).toArray();
        int[] selectedIndFromList = nmaListSel.getSelectedIndices();

        HashSet<Integer> set1 = new HashSet<Integer>(Arrays.stream(selectedInd).boxed().collect(Collectors.toList()));
        HashSet<Integer> set2 = new HashSet<Integer>(Arrays.stream(selectedIndFromList).boxed().collect(Collectors.toList()));
        boolean isSelArrraysEqual = set1.equals(set2);

        if (!isSelArrraysEqual || nmaListSel.getSelectedValuesList().isEmpty()) {
            nmaListSel.setSelectedIndices(selectedInd);
        }
    }

    public void ADDModeToNmaListSel(NMA mode) {
        if (!nmaListSelModel.contains(mode)) {
            nmaListSelModel.addElement(mode);
        }
    }

    public void ADDModesToNmaListSel(Set<NMA> modesToAdd) {
        for (NMA mode : modesToAdd) {
            if (!nmaListSelModel.contains(mode)) {
                nmaListSelModel.addElement(mode);
            }
        }
    }

    public void refreshADDModesToNmaListSel(Set<NMA> modesToAdd) {
        nmaListSelModel.removeAllElements();
        for (NMA mode : modesToAdd) {
            if (!nmaListSelModel.contains(mode)) {
                nmaListSelModel.addElement(mode);
            }
        }
    }

    public void removeModeFromNmaListSel(NMA mode) {
        if (nmaListSelModel.contains(mode)) {
            nmaListSelModel.removeElement(mode);
        }
    }

    public void removeAllElementsFromNmaListSel() {
        nmaListSelModel.removeAllElements();
    }

    public void removeIndexIntervalFromNmaListSel(int index0, int index1) {
        nmaListSel.removeSelectionInterval(index0, index1);
    }

    public void selectModeInNmaListSelFromEvent() {
        Structure struct = nmaController.getSelectedStructure();
        Set<Integer> selectedIndexfromGUINmaListSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
        // Selection of Mode(s) in nmaListSel
        // Active single mode
        if (nmaListSel.getSelectedValuesList().size() == 1) {
            NMA value = (NMA) nmaListSelModel.getElementAt(0);
            if (!nmaController.isActiveByStruct(struct, value)) {
                nmaController.getNmaListSelIndexMapByStruct().put(struct, selectedIndexfromGUINmaListSel);
                nmaController.setActiveModeByStruct(struct, value);
            }
        } else {
            // Ative modeCombination
            // Replace to modeCombination. And remove activeModeStruct to only consider modeCombination
            nmaController.getNmaListSelIndexMapByStruct().put(struct, selectedIndexfromGUINmaListSel);
            nmaController.replaceModeListInActiveCombination(struct, nmaListSel.getSelectedValuesList(), true);
            if (nmaController.getActiveModeByStruct(struct) != null) {
                nmaController.removeModeInActiveModeStructMap(struct);
            }
        }
    }

    public void deselectModeInNmaListSelFromEvent() {
        Structure struct = nmaController.getSelectedStructure();
        Set<Integer> selectedIndexfromGUINmaListSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
        Set<Integer> selectedIndexfromMapNmaListSel = nmaController.getNmaListSelIndexMapByStruct().get(struct);

        if (selectedIndexfromMapNmaListSel != null) {
            selectedIndexfromMapNmaListSel.removeAll(selectedIndexfromGUINmaListSel);
            if (nmaListSel.getSelectedValuesList().size() == 1) {
                nmaController.removeModeInActiveModeStructMap(struct);
                int tempInt = selectedIndexfromGUINmaListSel.iterator().next();
                if (!nmaListSelModel.isEmpty() && tempInt <= nmaListSelModel.size() - 1) {
                    removeIndexIntervalFromNmaListSel(tempInt, tempInt);
                }
                List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                nmaController.setActiveNmaListSelMapByStruct(struct, nmaListSelContent);
            }
        }
    }

    @Override
    public void activeNMACombinationSetsChanged() {
        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onWorkspaceSaveStarted() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onWorkspaceSaveFinished() {
    }

    /**
     * {@inheritDoc}
     * <p>
     * There is no reaction mapped to this event yet.
     */
    @Override
    public void onWorkspaceLoadStarted() {
        loading = true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the GUI will be refreshed.
     */
    @Override
    public void onWorkspaceLoadFinished() {
        loading = false;
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }

    @Override
    public void structureRenderingStarted() {
    }

    @Override
    public void structureRenderingFinished() {
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e
    ) {
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e
    ) {
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e
    ) {
    }

    @Override
    public void onDatasetReplaced(IDataType dataType, IDataset<? extends IDataItem_OLD> dataset
    ) {
//        nMAPanel1.getChart().fireChartChanged();
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.NMA;
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void tunnelRemoved(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void activeTunnelSetsChanged() {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void selectionAdded(GlobalSelection selection
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void selectionRemoved(GlobalSelection selection
    ) {
        SwingUtilities.invokeLater(() -> refreshComboBoxes(false));
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection
    ) {
    }

    @Override
    public void onDatasetModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items,
            boolean removed
    ) {

    }

    @Override
    public void onDatasetItemsVisibilityModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items
    ) {

    }

    @Override
    public void onDatasetItemsSelectionModified(IDataset<? extends IDataItem_OLD> dataset, Collection<? extends IDataItem_OLD> items
    ) {
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                // Selection is changed from SNMV
                Structure struct = nmaController.getSelectedStructure();

                Set<Integer> selectedIndexfromGUINmaListSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toSet());
                Set<Integer> selectedIndexfromMapNmaListSel = nmaController.getNmaListSelIndexMapByStruct().get(struct);

                if (selectedIndexfromMapNmaListSel == null || !selectedIndexfromMapNmaListSel.containsAll(selectedIndexfromGUINmaListSel)) {
                    // Selection of Mode(s) in nmaListSel
                    selectModeInNmaListSelFromEvent();
                } else {
                    // Deselect mode (in nmaListSel) on click
                    deselectModeInNmaListSelFromEvent();
                }
            }
        });
    }

    @Override
    public void activeStructuresRemoved() {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureLockStateChanged(StructureRenderingEvent event
    ) {
        //throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

}
