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
import java.util.Optional;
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
        SwingUtilities.invokeLater(() -> nmaController.setIsInitializationCompleted(true));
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
        java.awt.GridBagConstraints gridBagConstraints;

        jScrollPane4 = new javax.swing.JScrollPane();
        nmaComputationPanel = new javax.swing.JPanel();
        nmaGetPanel = new javax.swing.JPanel();
        jPanel5 = new javax.swing.JPanel();
        importButton = new javax.swing.JButton();
        computeModes = new javax.swing.JButton();
        modeWizardButton = new javax.swing.JButton();
        jLabel1 = new javax.swing.JLabel();
        computedForChainsjLabel = new javax.swing.JLabel();
        jPanel4 = new javax.swing.JPanel();
        jLabel3 = new javax.swing.JLabel();
        jScrollPane5 = new javax.swing.JScrollPane();
        chainCompSelList = new javax.swing.JList<>();
        jPanel3 = new javax.swing.JPanel();
        modeRangeUpperJLabel = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        modeRangeLowerJLabel = new javax.swing.JLabel();
        modeRangeSlider = new cz.caver.gui.rangeslider.RangeSlider();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        nmaTrajectoryPanel = new javax.swing.JPanel();
        jPanel6 = new javax.swing.JPanel();
        isTrajMinimized = new javax.swing.JCheckBox();
        jButton1 = new javax.swing.JButton();
        advancedSettingsCheckBox = new javax.swing.JCheckBox();
        trajToAllTunnelsCheckBox = new javax.swing.JCheckBox();
        isScRebuildRMS = new javax.swing.JCheckBox();
        jPanel7 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        chainList = new javax.swing.JList<>();
        nmaChainSelectionLabel = new javax.swing.JLabel();
        jPanel8 = new javax.swing.JPanel();
        nmaSlider = new javax.swing.JSlider();
        jLabel5 = new javax.swing.JLabel();
        amplitude = new javax.swing.JLabel();
        amplitudeLabel = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        computeTrajButton = new javax.swing.JButton();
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
        nmaVisualizationPanel = new javax.swing.JPanel();
        vectorfieldRadioButton = new javax.swing.JRadioButton();
        mustangAlignButton = new javax.swing.JButton();
        jToggleFluctuation = new javax.swing.JToggleButton();
        structuralAlignmentToggleButton = new javax.swing.JToggleButton();
        nmaVisualizationPanel1 = new javax.swing.JPanel();
        corrButton1 = new javax.swing.JButton();
        correlationStrategyButton1 = new javax.swing.JToggleButton();
        correlationsSpinner1 = new javax.swing.JSpinner();
        jLabel12 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        jLabel14 = new javax.swing.JLabel();
        jLabel15 = new javax.swing.JLabel();
        correlationsSpinnerNeg1 = new javax.swing.JSpinner();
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

        computeModes.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeModes, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeModes.text")); // NOI18N
        computeModes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeModesActionPerformed(evt);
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

        computedForChainsjLabel.setBackground(new java.awt.Color(255, 255, 255));
        org.openide.awt.Mnemonics.setLocalizedText(computedForChainsjLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.text")); // NOI18N
        computedForChainsjLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computedForChainsjLabel.toolTipText")); // NOI18N

        jPanel4.setLayout(new java.awt.GridBagLayout());

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel3.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.ipadx = 21;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(20, 10, 0, 0);
        jPanel4.add(jLabel3, gridBagConstraints);

        chainCompSelList.setModel(chainCompSelListModel);
        chainCompSelList.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                chainCompSelListMousePressed(evt);
            }
        });
        chainCompSelList.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                chainCompSelListValueChanged(evt);
            }
        });
        jScrollPane5.setViewportView(chainCompSelList);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridheight = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.ipadx = 86;
        gridBagConstraints.ipady = 20;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(20, 18, 20, 10);
        jPanel4.add(jScrollPane5, gridBagConstraints);

        jPanel3.setLayout(new java.awt.GridBagLayout());

        org.openide.awt.Mnemonics.setLocalizedText(modeRangeUpperJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeRangeUpperJLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 118, 11, 0);
        jPanel3.add(modeRangeUpperJLabel, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel10, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel10.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 5;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 10, 0, 10);
        jPanel3.add(jLabel10, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(modeRangeLowerJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeRangeLowerJLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.ipadx = 11;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 10, 11, 0);
        jPanel3.add(modeRangeLowerJLabel, gridBagConstraints);

        modeRangeSlider.setMaximum(106);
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
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.gridheight = 2;
        gridBagConstraints.ipadx = 164;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 0, 0, 0);
        jPanel3.add(modeRangeSlider, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel7, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel7.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 10, 0, 0);
        jPanel3.add(jLabel7, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel8, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel8.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.ipadx = 13;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 25, 0, 0);
        jPanel3.add(jLabel8, gridBagConstraints);

        javax.swing.GroupLayout jPanel5Layout = new javax.swing.GroupLayout(jPanel5);
        jPanel5.setLayout(jPanel5Layout);
        jPanel5Layout.setHorizontalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel5Layout.createSequentialGroup()
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addGap(10, 10, 10)
                        .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, 119, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(6, 6, 6)
                        .addComponent(modeWizardButton)
                        .addGap(18, 18, 18)
                        .addComponent(computeModes, javax.swing.GroupLayout.PREFERRED_SIZE, 202, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel1)
                        .addGap(18, 18, 18)
                        .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 76, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, 187, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, 442, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(0, 0, Short.MAX_VALUE))
        );
        jPanel5Layout.setVerticalGroup(
            jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel5Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(computeModes)
                    .addGroup(jPanel5Layout.createSequentialGroup()
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(modeWizardButton))
                        .addGroup(jPanel5Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(jPanel5Layout.createSequentialGroup()
                                .addGap(15, 15, 15)
                                .addComponent(jLabel1))
                            .addGroup(jPanel5Layout.createSequentialGroup()
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)))))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel4, javax.swing.GroupLayout.PREFERRED_SIZE, 119, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel3, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(76, 76, 76))
        );

        javax.swing.GroupLayout nmaGetPanelLayout = new javax.swing.GroupLayout(nmaGetPanel);
        nmaGetPanel.setLayout(nmaGetPanelLayout);
        nmaGetPanelLayout.setHorizontalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addGap(49, 49, 49)
                .addComponent(jPanel5, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        nmaGetPanelLayout.setVerticalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel5, javax.swing.GroupLayout.PREFERRED_SIZE, 255, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        nmaTrajectoryPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaTrajectoryPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaTrajectoryPanel.setPreferredSize(new java.awt.Dimension(175, 205));

        jPanel6.setLayout(new java.awt.GridBagLayout());

        org.openide.awt.Mnemonics.setLocalizedText(isTrajMinimized, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isTrajMinimized.text")); // NOI18N
        isTrajMinimized.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isTrajMinimizedActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 10, 0, 0);
        jPanel6.add(isTrajMinimized, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jButton1.text")); // NOI18N
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(33, 10, 30, 0);
        jPanel6.add(jButton1, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(advancedSettingsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.advancedSettingsCheckBox.text")); // NOI18N
        advancedSettingsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedSettingsCheckBoxActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(7, 10, 0, 0);
        jPanel6.add(advancedSettingsCheckBox, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(trajToAllTunnelsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.trajToAllTunnelsCheckBox.text")); // NOI18N
        trajToAllTunnelsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                trajToAllTunnelsCheckBoxActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(3, 10, 0, 6);
        jPanel6.add(trajToAllTunnelsCheckBox, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(isScRebuildRMS, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isScRebuildRMS.text")); // NOI18N
        isScRebuildRMS.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                isScRebuildRMSActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 10, 0, 0);
        jPanel6.add(isScRebuildRMS, gridBagConstraints);

        jPanel7.setLayout(new java.awt.GridBagLayout());

        jScrollPane1.setPreferredSize(new java.awt.Dimension(100, 130));

        chainList.setModel(chainListModel);
        chainList.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        chainList.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                chainListMouseClicked(evt);
            }
        });
        chainList.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                chainListValueChanged(evt);
            }
        });
        jScrollPane1.setViewportView(chainList);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.ipadx = 59;
        gridBagConstraints.ipady = 39;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 10, 11, 10);
        jPanel7.add(jScrollPane1, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(nmaChainSelectionLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaChainSelectionLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 16, 0, 10);
        jPanel7.add(nmaChainSelectionLabel, gridBagConstraints);

        jPanel8.setLayout(new java.awt.GridBagLayout());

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
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.gridheight = 2;
        gridBagConstraints.ipadx = 104;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 4, 0, 0);
        jPanel8.add(nmaSlider, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel5, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel5.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.ipadx = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(22, 10, 0, 0);
        jPanel8.add(jLabel5, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(amplitude, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitude.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 0);
        jPanel8.add(amplitude, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(amplitudeLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitudeLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 10, 0, 0);
        jPanel8.add(amplitudeLabel, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel6, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel6.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 6;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(22, 4, 0, 0);
        jPanel8.add(jLabel6, gridBagConstraints);

        computeTrajButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeTrajButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeTrajButton.text")); // NOI18N
        computeTrajButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTrajButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(11, 10, 0, 0);
        jPanel8.add(computeTrajButton, gridBagConstraints);

        javax.swing.GroupLayout nmaTrajectoryPanelLayout = new javax.swing.GroupLayout(nmaTrajectoryPanel);
        nmaTrajectoryPanel.setLayout(nmaTrajectoryPanelLayout);
        nmaTrajectoryPanelLayout.setHorizontalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addGap(20, 20, 20)
                .addComponent(jPanel8, javax.swing.GroupLayout.PREFERRED_SIZE, 187, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(jPanel7, javax.swing.GroupLayout.PREFERRED_SIZE, 109, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(6, 6, 6)
                .addComponent(jPanel6, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
        nmaTrajectoryPanelLayout.setVerticalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addGap(35, 35, 35)
                        .addComponent(jPanel8, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addGap(6, 6, 6)
                        .addComponent(jPanel7, javax.swing.GroupLayout.PREFERRED_SIZE, 182, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaTrajectoryPanelLayout.createSequentialGroup()
                .addComponent(jPanel6, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addContainerGap())
        );

        nmaSelectionPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectionPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaSelectionPanel.setLayout(new java.awt.GridBagLayout());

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

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.gridheight = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.ipadx = 78;
        gridBagConstraints.ipady = 138;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 18, 0);
        nmaSelectionPanel.add(jScrollPane3, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(addModeButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.addModeButton.text")); // NOI18N
        addModeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addModeButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(33, 6, 0, 0);
        nmaSelectionPanel.add(addModeButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(removeModeButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.removeModeButton.text")); // NOI18N
        removeModeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                removeModeButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.ipadx = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 0);
        nmaSelectionPanel.add(removeModeButton, gridBagConstraints);

        nmaList.setModel(nmaListModel);
        jScrollPane2.setViewportView(nmaList);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.gridheight = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.ipadx = 75;
        gridBagConstraints.ipady = 138;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 18, 6);
        nmaSelectionPanel.add(jScrollPane2, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(nmaSelectedLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectedLabel.text")); // NOI18N
        nmaSelectedLabel.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectedLabel.toolTipText")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(16, 6, 0, 0);
        nmaSelectionPanel.add(nmaSelectedLabel, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(nmaAvailableLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaAvailableLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 4;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(16, 6, 0, 0);
        nmaSelectionPanel.add(nmaAvailableLabel, gridBagConstraints);

        nmaNMAPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaNMAPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaNMAPanel.setPreferredSize(new java.awt.Dimension(452, 515));

        nmaVisualizationPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel.border.title"))); // NOI18N
        nmaVisualizationPanel.setPreferredSize(new java.awt.Dimension(440, 81));

        org.openide.awt.Mnemonics.setLocalizedText(vectorfieldRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.vectorfieldRadioButton.text")); // NOI18N
        vectorfieldRadioButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                vectorfieldRadioButtonActionPerformed(evt);
            }
        });
        nmaVisualizationPanel.add(vectorfieldRadioButton);

        org.openide.awt.Mnemonics.setLocalizedText(mustangAlignButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.mustangAlignButton.text")); // NOI18N
        mustangAlignButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                mustangAlignButtonActionPerformed(evt);
            }
        });
        nmaVisualizationPanel.add(mustangAlignButton);

        org.openide.awt.Mnemonics.setLocalizedText(jToggleFluctuation, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jToggleFluctuation.text")); // NOI18N
        jToggleFluctuation.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jToggleFluctuationActionPerformed(evt);
            }
        });
        nmaVisualizationPanel.add(jToggleFluctuation);

        org.openide.awt.Mnemonics.setLocalizedText(structuralAlignmentToggleButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.structuralAlignmentToggleButton.text")); // NOI18N
        structuralAlignmentToggleButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                structuralAlignmentToggleButtonActionPerformed(evt);
            }
        });
        nmaVisualizationPanel.add(structuralAlignmentToggleButton);

        nmaVisualizationPanel1.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaVisualizationPanel1.border.title"))); // NOI18N
        nmaVisualizationPanel1.setPreferredSize(new java.awt.Dimension(440, 81));
        nmaVisualizationPanel1.setLayout(new java.awt.GridBagLayout());

        org.openide.awt.Mnemonics.setLocalizedText(corrButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.corrButton1.text")); // NOI18N
        corrButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                corrButton1ActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(27, 45, 0, 0);
        nmaVisualizationPanel1.add(corrButton1, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(correlationStrategyButton1, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.correlationStrategyButton1.text")); // NOI18N
        correlationStrategyButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                correlationStrategyButton1ActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 4;
        gridBagConstraints.ipadx = 12;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 45, 0, 0);
        nmaVisualizationPanel1.add(correlationStrategyButton1, gridBagConstraints);

        correlationsSpinner1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinner1StateChanged(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridheight = 2;
        gridBagConstraints.ipadx = 19;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 45, 0, 0);
        nmaVisualizationPanel1.add(correlationsSpinner1, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel12, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel12.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 45, 0, 0);
        nmaVisualizationPanel1.add(jLabel12, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel13, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel13.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(9, 10, 0, 52);
        nmaVisualizationPanel1.add(jLabel13, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel14, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel14.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 45, 0, 0);
        nmaVisualizationPanel1.add(jLabel14, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(jLabel15, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel15.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.gridwidth = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(9, 10, 0, 52);
        nmaVisualizationPanel1.add(jLabel15, gridBagConstraints);

        correlationsSpinnerNeg1.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinnerNeg1StateChanged(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.gridheight = 2;
        gridBagConstraints.ipadx = 19;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 45, 11, 0);
        nmaVisualizationPanel1.add(correlationsSpinnerNeg1, gridBagConstraints);

        javax.swing.GroupLayout nmaNMAPanelLayout = new javax.swing.GroupLayout(nmaNMAPanel);
        nmaNMAPanel.setLayout(nmaNMAPanelLayout);
        nmaNMAPanelLayout.setHorizontalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 262, Short.MAX_VALUE))
                .addContainerGap())
        );
        nmaNMAPanelLayout.setVerticalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 108, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaVisualizationPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 182, javax.swing.GroupLayout.PREFERRED_SIZE)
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
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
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
                .addContainerGap(47, Short.MAX_VALUE)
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

        javax.swing.GroupLayout nmaComputationPanelLayout = new javax.swing.GroupLayout(nmaComputationPanel);
        nmaComputationPanel.setLayout(nmaComputationPanelLayout);
        nmaComputationPanelLayout.setHorizontalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 597, Short.MAX_VALUE)
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 285, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(nmaNMAPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 294, Short.MAX_VALUE))
                    .addComponent(nmaGetPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 597, Short.MAX_VALUE)
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(69, 69, 69)))
                .addGap(241, 241, 241))
        );
        nmaComputationPanelLayout.setVerticalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 278, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 208, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 321, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 321, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(55, 55, 55)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 216, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(885, Short.MAX_VALUE))
        );

        jScrollPane4.setViewportView(nmaComputationPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.PREFERRED_SIZE, 621, javax.swing.GroupLayout.PREFERRED_SIZE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 900, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents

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

        if ((nmaController.getActiveTunnelByStruct(struct) != null && nmaController.getActiveTunnelByStruct(struct).getStructure().equals(struct))
                || (nmaController.isTrajToAllTunnels() && !tunnelController.getActiveTunnelResults().isEmpty())) {
            if (!nmaController.getIsTunnelComputedByModeTraj(nmaController.getActiveTunnelByStruct(struct))
                    && nmaController.getActiveTunnelByStruct(struct).getTunnelSnapshotCount() > 1 // && (!tunnelsComputedForModeComp.equals(nmaController.getActiveCombinationByStruct(structure)) 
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

        /*        java.awt.EventQueue.invokeLater(new Runnable() {
        @Override
        public void run() {
        if (nmaListSelModel.isEmpty() && nmaController.getActiveNMAResultStructSetMap().get(struct) != null) {
        List<NMA> wholeNMAList = new ArrayList<>(nmaController.getActiveNMAResultStructSetMap().get(struct).iterator().next()
        .getNMAs().getNMAList().subList(getModeRangeSliderValueLower(), getModeRangeSliderValueUpper()));
        nmaController.addModeInActiveCombination(struct, wholeNMAList);
        }
        
        structureController.lockStructureWrite(getSelectedStructure());
        
        computeTrajetory();
        }
        });*/
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
                if (nmaListSelModel.isEmpty() && nmaResult.isPresent()) {
                    List<NMA> wholeNMAList = new ArrayList<>(nmaResult.get().getNMAs().getNMAList()
                            .subList(getModeRangeSliderValueLower(), getModeRangeSliderValueUpper()));
                    nmaController.addModeInActiveCombination(struct, wholeNMAList);
                }

                structureController.lockStructureWrite(getSelectedStructure());

                computeTrajetory();
            }
        });


    }//GEN-LAST:event_computeTrajButtonActionPerformed

    private void nmaSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_nmaSliderStateChanged
        this.amplitude.setText(String.format("%d", this.getAmplitudeSliderValue()));
    }//GEN-LAST:event_nmaSliderStateChanged

    private void chainListMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_chainListMouseClicked
        /*java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                actionChainListClick();
            }
        });*/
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
        Structure structure = nmaController.getPreviousStructure();

        tunnelFromComp = nmaController.getActiveTunnelByStruct(structure);

        Optional<NMAResult> latestResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (latestResult.isPresent()) {
            nmaController.computeChart(latestResult.get(), (List<String>) chainList.getSelectedValuesList(),
                    tunnelFromComp)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        }
        SwingUtilities.invokeLater(() -> this.refresh(false));
    }//GEN-LAST:event_chartButtonActionPerformed

    private void VoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_VoronoiButtonActionPerformed
        Tunnel tunnel = nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure());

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

        nmaController.motionModelling();

        //renderManager.activateStructureRenderingType(WaterArrowsRenderingType.WATER_ARROW_3D);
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
        if (nmaController.getIsCorrelationStickEnabledStructMap() != null
                && nmaController.getIsCorrelationStickEnabledStructMap().get(getSelectedStructure()) != null
                && nmaController.getCorrelationStickBooleanStructMap().get(getSelectedStructure()) != null) {
            correlationStrategyButton1.setSelected(nmaController.getCorrelationStickBooleanStructMap().get(getSelectedStructure()));
        } else {
            correlationStrategyButton1.setSelected(false);
        }

        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (nmaResult.isPresent()) {
            nmaController.computeCorrelations(nmaResult.get(), (List<String>) chainList.getSelectedValuesList())
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                        renderManager.activateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
                    });
        }
    }//GEN-LAST:event_corrButton1ActionPerformed

    private void correlationStrategyButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_correlationStrategyButton1ActionPerformed
        Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().getOrDefault(getSelectedStructure(), false);

        if (!currentState) {
            nmaController.activateCorrelationStrategy(renderManager)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        //WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        } else {
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
        }

        nmaController.setCorrelationStickBooleanStructMap(getSelectedStructure(), !currentState);
        correlationStrategyButton1.setSelected(!currentState);

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_correlationStrategyButton1ActionPerformed

    private void correlationsSpinner1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinner1StateChanged
        NMAController.getDefault().setCorrelationThreshold((float) getPreciseDoubleValue(correlationsSpinner1) / 100f);
    }//GEN-LAST:event_correlationsSpinner1StateChanged

    private void correlationsSpinnerNeg1StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinnerNeg1StateChanged
        NMAController.getDefault().setCorrelationThresholdNeg((float) getPreciseDoubleValue(correlationsSpinnerNeg1) / 100f);
    }//GEN-LAST:event_correlationsSpinnerNeg1StateChanged

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        nmaController.selectActiveTunnelLiningResidues(nmaController.getActiveTunnelByStruct(nmaController.getSelectedStructure()));
    }//GEN-LAST:event_jButton1ActionPerformed

    private void isTrajMinimizedActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isTrajMinimizedActionPerformed
        nmaController.setTrajMinimized(isTrajMinimized.isSelected());
    }//GEN-LAST:event_isTrajMinimizedActionPerformed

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

    private void chainCompSelListMousePressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_chainCompSelListMousePressed
        //nmaController.setActiveChainCompSelList(chainCompSelList.getSelectedValuesList());
        //setGUIEnabled(true, false, false);
    }//GEN-LAST:event_chainCompSelListMousePressed

    private void modeWizardButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modeWizardButtonActionPerformed
        showOpenWizard(null);
    }//GEN-LAST:event_modeWizardButtonActionPerformed

    /*
    private void computeModesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeModesActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false, false);
        nmaController.computeNormalModes(getSelectedStructure())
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
*/
    private void computeModesActionPerformed(java.awt.event.ActionEvent evt) {
        // disable all GUI components
        setGUIEnabled(false, false, false);

        // Invoke the computation
        nmaController.computeNormalModesAsync(getSelectedStructure(), result -> {
            setNmaListSelWholeModeRangeSync();

            List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
            if (!nmaListSelModel.isEmpty()) {
                nmaController.setActiveNmaListSelMapByStruct(result.getStructure(), nmaListSelContent);
            }
            // re-enable all GUI components
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                setGUIEnabled(true, false, false);
            });
        });
    }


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

    private void isScRebuildRMSActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isScRebuildRMSActionPerformed
        nmaController.setScRebuildRMS(isScRebuildRMS.isSelected());
    }//GEN-LAST:event_isScRebuildRMSActionPerformed

    private void chainListValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_chainListValueChanged
        java.awt.EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                actionChainListClick();
            }
        });
    }//GEN-LAST:event_chainListValueChanged

    private void chainCompSelListValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_chainCompSelListValueChanged
        nmaController.setActiveChainCompSelListByStruct(getSelectedStructure(), chainCompSelList.getSelectedValuesList());
        setGUIEnabled(true, false, false);
    }//GEN-LAST:event_chainCompSelListValueChanged

    private void jToggleFluctuationActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jToggleFluctuationActionPerformed
        if (jToggleFluctuation.isSelected()) {
            // disable all GUI components
            setGUIEnabled(false, false, false);
            structureController.lockStructureWrite(getSelectedStructure());
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
            if (nmaResult.isPresent()) {
                nmaController.computeFluctuations(nmaResult.get(), (List<String>) chainList.getSelectedValuesList())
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
            }
        } else {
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
        }
    }//GEN-LAST:event_jToggleFluctuationActionPerformed

    private void mustangAlignButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_mustangAlignButtonActionPerformed

        List<Structure> structList = structureController.getStructures();

        for (Iterator<Structure> it = structList.iterator(); it.hasNext();) {
            Structure struc = it.next();
            structureController.lockStructureRead(struc);
        }

        try {
            // Run mustang multiple structure alignment and the actual visual structure alignment
            nmaController.applyMustangMultipleStructureAlignment(structList)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        } finally {
            // TODO Better manage the exceptions?
            for (Iterator<Structure> it = structList.iterator(); it.hasNext();) {
                Structure struc = it.next();
                structureController.unlockStructureRead(struc);
            }
        }

    }//GEN-LAST:event_mustangAlignButtonActionPerformed

    private void structuralAlignmentToggleButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_structuralAlignmentToggleButtonActionPerformed
        if (structuralAlignmentToggleButton.isSelected()) {
            nmaController.setIsStructuralAlignmentToggle(true);
        } else {
            nmaController.setIsStructuralAlignmentToggle(false);
        }
    }//GEN-LAST:event_structuralAlignmentToggleButtonActionPerformed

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
    private javax.swing.JButton importButton;
    private javax.swing.JRadioButton isAChainFilterRadioButton;
    private javax.swing.JRadioButton isMassWeightedRadioButton;
    private javax.swing.JRadioButton isNmVecNormalizedRadioButton;
    private javax.swing.JRadioButton isOnlyCalphasRadioButton;
    private javax.swing.JRadioButton isRawModesRadioButton;
    private javax.swing.JCheckBox isScRebuildRMS;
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
    private javax.swing.JPanel jPanel3;
    private javax.swing.JPanel jPanel4;
    private javax.swing.JPanel jPanel5;
    private javax.swing.JPanel jPanel6;
    private javax.swing.JPanel jPanel7;
    private javax.swing.JPanel jPanel8;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JScrollPane jScrollPane5;
    private javax.swing.JToggleButton jToggleFluctuation;
    private javax.swing.JLabel modeRangeLowerJLabel;
    private cz.caver.gui.rangeslider.RangeSlider modeRangeSlider;
    private javax.swing.JLabel modeRangeUpperJLabel;
    private javax.swing.JButton modeWizardButton;
    private javax.swing.JButton motionButton;
    private javax.swing.JButton mustangAlignButton;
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
    private javax.swing.JSpinner secondSnapshotJSpinner;
    private javax.swing.JComboBox<GlobalSelection> selectionComboBox;
    private javax.swing.JLabel snapshotChoiceJLabel;
    private javax.swing.JComboBox<String> solutionComboBox;
    private javax.swing.JToggleButton structuralAlignmentToggleButton;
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
        if (chainList.isEnabled() && struct != null && enabledFlagsChainByStruct.get(struct) != null) {
            Set<Integer> listChainSelInd = Arrays.stream(chainList.getSelectedIndices()).boxed()
                    .filter(i -> {
                        return enabledFlagsChainByStruct.get(struct)[i];
                    })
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
            refresh(false);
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
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (nmaResult.isPresent()) {
            List<NMA> wholeNMAList = new ArrayList<>(nmaResult.get().getNMAs().getNMAList().subList(getModeRangeSliderValueLower() - 1, getModeRangeSliderValueUpper()));
            if (nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                    && (!wholeNMAList.containsAll(nmaListSelCurrentIndicesNMASet) || nmaListSelCurrentIndicesNMASet.isEmpty())) {
                // Code to obtain the new selection indices. Not propagated down the active mode combination yet.
                Set<NMA> intersection = new HashSet<>(wholeNMAList);
                intersection.retainAll(nmaListSelCurrentIndicesNMASet);
                nmaController.getNmaListSelIndexMapByStruct().put(getSelectedStructure(), new HashSet<>(
                        intersection.stream().map(i -> wholeNMAList.indexOf(i)).collect(Collectors.toSet())));

                //nmaController.getNmaListSelIndexMapByStruct().put(getSelectedStructure(), new HashSet<>());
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

                nmaController.setActiveChainCompSelListByStruct(structure, chainCompSelList.getSelectedValuesList());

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
                    nmaListSelModel.removeAllElements();
                    setNmaListSelWholeRangeAsync();
                    List<NMA> nmaListSelContent = Collections.list(nmaListSelModel.elements());
                    nmaController.setActiveNmaListSelMapByStruct(getSelectedStructure(), nmaListSelContent);
                }
                //}
                //});
                Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
                if (nmaResult.isPresent()) {
                    StringBuilder sb = new StringBuilder();
                    List<String> computedForChainList = nmaResult.get().getNMAs().getComputedForChainList();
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
        Structure selectedStructure = nmaController.getSelectedStructure();
        Boolean currentState = nmaController.getCorrelationStickBooleanStructMap().getOrDefault(selectedStructure, false);
        correlationStrategyButton1.setSelected(currentState);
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
        Structure selectedStructure = getSelectedStructure();

        setModeSelectionGUIEnabled(enabled);

        if (!isTrajectoryExcluded) {
            setTrajectoryGUIEnabled(selectedStructure);
        }

        setModeVisualizationGUIEnabled(enabled);

        if (!isImportExcluded) {
            if (selectedStructure != null) {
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
                    && nmaController.getActiveChainCompSelListByStruct(getSelectedStructure()) != null
                    && !nmaController.getActiveChainCompSelListByStruct(getSelectedStructure()).isEmpty());
        }
    }

    private void setModeVisualizationGUIEnabled(boolean enabled) {
        if (jToggleFluctuation != null && corrButton1 != null && correlationStrategyButton1 != null && correlationsSpinner1 != null && vectorfieldRadioButton != null) {
            Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
            jToggleFluctuation.setEnabled(nmaResult.isPresent());
            jButton1.setEnabled(nmaResult.isPresent()
                    && nmaController.getActiveTunnelByStruct(getSelectedStructure()) != null
            );
            corrButton1.setEnabled(nmaResult.isPresent());
            correlationStrategyButton1.setEnabled(nmaResult.isPresent()
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            correlationsSpinner1.setEnabled(nmaResult.isPresent());
            correlationsSpinnerNeg1.setEnabled(nmaResult.isPresent());
            vectorfieldRadioButton.setEnabled(
                    nmaResult.isPresent()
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

    private void setTrajectoryGUIEnabled(Structure selectedStructure) {
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (computeTrajButton != null && nmaSlider != null && chainList != null && amplitude != null) {
            nmaSlider.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(selectedStructure) != null)
                    && !nmaListSelModel.isEmpty()
            );
            computeTrajButton.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(selectedStructure) != null)
                    && !nmaListSelModel.isEmpty()
                    && nmaController.getActiveChainListByStruct(selectedStructure) != null && !nmaController.getActiveChainListByStruct(selectedStructure).isEmpty()
            );
            trajToAllTunnelsCheckBox.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(selectedStructure) != null)
                    && !nmaListSelModel.isEmpty()
                    && nmaController.getActiveTunnelByStruct(selectedStructure) != null);
            isTrajMinimized.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(selectedStructure) != null)
                    && !nmaListSelModel.isEmpty()
            );
            isTrajMinimized.setEnabled(false);
            chainList.setEnabled(nmaResult != null);
            amplitude.setEnabled((Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(selectedStructure) != null
                    || Lookup.getDefault().lookup(NMAController.class).getActiveModeByStruct(selectedStructure) != null)
                    && !nmaListSelModel.isEmpty()
            );
            jButton1.setEnabled(Lookup.getDefault().lookup(NMAController.class).getActiveTunnelByStruct(selectedStructure) != null);
        }
    }

    private void setModeSelectionGUIEnabled(boolean enabled) {
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (nmaList != null && nmaListSel != null && addModeButton != null && removeModeButton != null) {
            nmaList.setEnabled(nmaResult.isPresent());
            nmaListSel.setEnabled(nmaResult.isPresent());
            addModeButton.setEnabled(nmaResult.isPresent());
            removeModeButton.setEnabled(nmaResult.isPresent());

            modeRangeLowerJLabel.setEnabled(nmaResult.isPresent());
            modeRangeUpperJLabel.setEnabled(nmaResult.isPresent());
            modeRangeSlider.setEnabled(nmaResult.isPresent());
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

        modeTrajectoryTest.setTunnel(nmaController.getActiveTunnelByStruct(getSelectedStructure()));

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

    }

    @Override
    public void structureRemoved(StructureEvent e) {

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

        // Activate CorrelationSticks
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(getSelectedStructure());
        if (correlationStrategyButton1.isSelected() && nmaResult.isPresent()
                && nmaController.getCorrMapByStruct(getSelectedStructure()) != null) {
            nmaController.activateCorrelationStrategy(renderManager)
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false, false));
                    });
        } else {
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
        }
    }

    private void structureSelected(Structure structure) {
        // backup CAVER 3 starting site parameters
        // force site loading since controllers state may change during the load
        // synchronize with global CAVER 3 parameters
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {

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
                actionSetWholeModeListFromSliderAsync();

                refresh(false);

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
        Optional<NMAResult> nmaResult = nmaController.getLatestCompletedNMAResultByStructure(structure);
        if (nmaResult.isPresent()) {
            List<NMA> tempNMAList = nmaResult.get().getNMAs().getNMAList()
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
        SwingUtilities.invokeLater(() -> refreshComboBoxes(true));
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
