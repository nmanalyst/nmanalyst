package cz.caver.nma.gui;

import com.caversoft.color.ColorScheme;
import com.caversoft.color.ColorSchemeManager;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.LoaderController;
import com.caversoft.loader.exception.UnknownStructureFormatException;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StructureActivityListener;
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
import cz.caver.gui.structure.StructureTopComponent;
import cz.caver.nma.NMACombinationEvent;
import cz.caver.nma.NMACombinationListener;
import cz.caver.nma.NMAController;
import cz.caver.nma.NMAEvent;
import cz.caver.nma.NMAListener;
import cz.caver.nma.NMADataType;
import cz.caver.nma.loader.ModeFileFormat;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.renderer.NMARenderingType;
import cz.caver.nma.renderer.WaterArrowsRenderingType;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingEvent;
import cz.caver.renderer.StructureRenderingListener;
import cz.caver.visualization.IDataType;
import cz.caver.visualization.dataitem.interfaces.IDataItem_OLD;
import cz.caver.visualization.dataset.IDataset;
import cz.caver.visualization.properties.GenericProperty;
import java.awt.Component;
import java.awt.Container;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JFileChooser;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;
import cz.caver.workspace.WorkspaceStateListener;
import cz.caver.workspace.WorkspaceController;
import java.awt.Dialog;
import java.io.File;
import java.math.BigDecimal;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.NumberFormatter;
import org.openide.DialogDisplayer;
import org.openide.WizardDescriptor;
import org.openide.util.Exceptions;

/**
 * The normal mode analysis example top component.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@TopComponent.Description(preferredID = NMATopComponent.UNIQUE_NAME, iconBase = "resources/residue_graph.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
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
//public final class NMATopComponent extends AbstractTopComponent<NMAController> implements NMAListener, StructureListener {
public class NMATopComponent extends TopComponent implements NMAListener, NMACombinationListener, StructureListener, StructureActivityListener, StructureModificationListener,
        WorkspaceStateListener, StructureRenderingListener, TunnelListener, SelectionListener {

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
    protected final DefaultListModel<NMA> nmaListModel = new DefaultListModel<>();
    protected final DefaultListModel<NMA> nmaListSelModel = new DefaultListModel<>();

    /**
     * The default model for selection combo box *
     */
    public final DefaultComboBoxModel<GlobalSelection> selectionComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for structure combo box.
     */
//    protected final DefaultComboBoxModel<Structure> structureComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;
    /**
     * Constructs and initializes this top component with default settings.
     */
    private ModeTrajectory modeTrajectoryTest = null;

    private HashMap<Structure, List<Integer>> nmaListSelIndexMapByStruct = new HashMap<>();

    private boolean advancedSettings = false;

    public NMATopComponent() {
        // The super constructors registers automatically this as a listener.
//        super(NMAController.class, Bundle.CTL_NMATopComponent(), "", true);

        // Registers the WorkspaceStateListener.
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        wc.addWorkspaceStateListener(this);

        // Initialize all components.
        initComponents();
//        chartComboBox.setRenderer(new TextableRenderer());

        setName(Bundle.CTL_NMATopComponent());
        setToolTipText(Bundle.HINT_NMATopComponent());
//        putClientProperty(TopComponent.PROP_DRAGGING_DISABLED, Boolean.TRUE);
//        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
//        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
//        putClientProperty(TopComponent.PROP_UNDOCKING_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        nmaController = Lookup.getDefault().lookup(NMAController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

        // Sets color from controller.
//        colorPanel.setBackground(nmaController.getColor());
        init();
        refreshGUI();
        refresh();
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
//        nmaController.addNMAEventListener(this);
        nmaController.registerListener(this);
        renderManager.addStructureRenderingListener(this);
        tunnelController.addTunnelEventListener(this);
        workspaceController.addWorkspaceStateListener(this);

        initNumberSpinner(vertexThresholdSpinner, 0.0, 100.0, 0.4);
        initNumberSpinner(correlationsSpinner, 95.0, 100.0, 95.0);
        initNumberSpinner(correlationsSpinnerNeg, 95.0, 100.0, 95.0);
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
        advancedSettingsCheckBox = new javax.swing.JCheckBox();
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
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        modeRangeLowerJLabel = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        modeRangeSlider = new cz.caver.gui.rangeslider.RangeSlider();
        modeRangeUpperJLabel = new javax.swing.JLabel();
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
        fluctButton = new javax.swing.JButton();
        vectorfieldRadioButton = new javax.swing.JRadioButton();
        corrButton = new javax.swing.JButton();
        correlationStrategyButton = new javax.swing.JToggleButton();
        correlationsSpinner = new javax.swing.JSpinner();
        jLabel3 = new javax.swing.JLabel();
        restoreColoringButton = new javax.swing.JButton();
        jLabel4 = new javax.swing.JLabel();
        jLabel9 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        correlationsSpinnerNeg = new javax.swing.JSpinner();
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

        setMinimumSize(new java.awt.Dimension(450, 0));
        setPreferredSize(new java.awt.Dimension(470, 846));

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

        org.openide.awt.Mnemonics.setLocalizedText(advancedSettingsCheckBox, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.advancedSettingsCheckBox.text")); // NOI18N
        advancedSettingsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedSettingsCheckBoxActionPerformed(evt);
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

        nmaSlider.setMaximum(10);
        nmaSlider.setPaintTicks(true);
        nmaSlider.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.Amplitude.toolTipText")); // NOI18N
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

        javax.swing.GroupLayout nmaTrajectoryPanelLayout = new javax.swing.GroupLayout(nmaTrajectoryPanel);
        nmaTrajectoryPanel.setLayout(nmaTrajectoryPanelLayout);
        nmaTrajectoryPanelLayout.setHorizontalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(computeTrajButton)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addComponent(amplitudeLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(amplitude))
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addComponent(jLabel5, javax.swing.GroupLayout.PREFERRED_SIZE, 8, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jLabel6)))
                .addGap(61, 61, 61)
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGap(150, 150, 150))
                    .addComponent(nmaChainSelectionLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 258, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );
        nmaTrajectoryPanelLayout.setVerticalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addComponent(computeTrajButton)
                .addGap(18, 18, 18)
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(amplitudeLabel)
                    .addComponent(amplitude))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel5)
                    .addComponent(jLabel6)))
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addComponent(nmaChainSelectionLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
        );

        nmaSlider.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider.AccessibleContext.accessibleName")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel7, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel7.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel8, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel8.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(modeRangeLowerJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeRangeLowerJLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel10, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel10.text")); // NOI18N

        modeRangeSlider.setMinimum(6);
        modeRangeSlider.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                modeRangeSliderStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(modeRangeUpperJLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeRangeUpperJLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaGetPanelLayout = new javax.swing.GroupLayout(nmaGetPanel);
        nmaGetPanel.setLayout(nmaGetPanelLayout);
        nmaGetPanelLayout.setHorizontalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(advancedSettingsCheckBox)
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, 125, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(modeWizardButton))
                            .addComponent(computeModes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addGap(18, 18, 18)
                                .addComponent(jLabel1))
                            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                                .addGap(50, 50, 50)
                                .addComponent(modeRangeLowerJLabel)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(modeRangeUpperJLabel)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(jLabel7)
                        .addGap(25, 25, 25)
                        .addComponent(jLabel8, javax.swing.GroupLayout.PREFERRED_SIZE, 19, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(jLabel10))
                    .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 448, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(216, Short.MAX_VALUE))
        );
        nmaGetPanelLayout.setVerticalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(modeWizardButton)
                    .addComponent(jLabel1)
                    .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(nmaGetPanelLayout.createSequentialGroup()
                            .addComponent(computeModes)
                            .addGap(9, 9, 9))
                        .addComponent(modeRangeLowerJLabel, javax.swing.GroupLayout.Alignment.TRAILING))
                    .addComponent(modeRangeUpperJLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addGap(0, 12, Short.MAX_VALUE)
                        .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaGetPanelLayout.createSequentialGroup()
                                .addComponent(jLabel7)
                                .addGap(12, 12, 12))
                            .addComponent(jLabel8, javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(jLabel10, javax.swing.GroupLayout.Alignment.TRAILING)))
                    .addGroup(nmaGetPanelLayout.createSequentialGroup()
                        .addComponent(modeRangeSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addGap(18, 18, 18)
                .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 109, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(advancedSettingsCheckBox))
        );

        nmaSelectionPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSelectionPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        nmaListSel.setModel(nmaListSelModel);
        nmaListSel.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                nmaListSelMouseClicked(evt);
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

        nmaSelectionPanelLayout.linkSize(javax.swing.SwingConstants.HORIZONTAL, new java.awt.Component[] {jScrollPane2, jScrollPane3});

        nmaSelectionPanelLayout.linkSize(javax.swing.SwingConstants.HORIZONTAL, new java.awt.Component[] {addModeButton, removeModeButton});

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

        nmaSelectionPanelLayout.linkSize(javax.swing.SwingConstants.VERTICAL, new java.awt.Component[] {addModeButton, removeModeButton});

        nmaSelectionPanelLayout.linkSize(javax.swing.SwingConstants.VERTICAL, new java.awt.Component[] {jScrollPane2, jScrollPane3});

        nmaNMAPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaNMAPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N
        nmaNMAPanel.setPreferredSize(new java.awt.Dimension(452, 515));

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

        org.openide.awt.Mnemonics.setLocalizedText(corrButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.corrButton.text")); // NOI18N
        corrButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                corrButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(correlationStrategyButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.correlationStrategyButton.text")); // NOI18N
        correlationStrategyButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                correlationStrategyButtonActionPerformed(evt);
            }
        });

        correlationsSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel3, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel3.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(restoreColoringButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.restoreColoringButton.text")); // NOI18N
        restoreColoringButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreColoringButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel4, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel4.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel9, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel9.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(jLabel11, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jLabel11.text")); // NOI18N

        correlationsSpinnerNeg.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                correlationsSpinnerNegStateChanged(evt);
            }
        });

        javax.swing.GroupLayout nmaVisualizationPanelLayout = new javax.swing.GroupLayout(nmaVisualizationPanel);
        nmaVisualizationPanel.setLayout(nmaVisualizationPanelLayout);
        nmaVisualizationPanelLayout.setHorizontalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(vectorfieldRadioButton)
                    .addComponent(fluctButton)
                    .addComponent(restoreColoringButton))
                .addGap(22, 22, 22)
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                        .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(corrButton)
                            .addComponent(jLabel3))
                        .addGap(10, 10, 10)
                        .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(correlationStrategyButton)
                            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(correlationsSpinner, javax.swing.GroupLayout.DEFAULT_SIZE, 40, Short.MAX_VALUE)
                                    .addComponent(correlationsSpinnerNeg))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(jLabel11)
                                    .addComponent(jLabel4)))))
                    .addComponent(jLabel9))
                .addContainerGap(168, Short.MAX_VALUE))
        );

        nmaVisualizationPanelLayout.linkSize(javax.swing.SwingConstants.HORIZONTAL, new java.awt.Component[] {corrButton, correlationStrategyButton});

        nmaVisualizationPanelLayout.setVerticalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(fluctButton)
                    .addComponent(corrButton)
                    .addComponent(correlationStrategyButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(vectorfieldRadioButton)
                    .addComponent(correlationsSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel3)
                    .addComponent(jLabel4))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(restoreColoringButton)
                    .addComponent(jLabel9)
                    .addComponent(jLabel11)
                    .addComponent(correlationsSpinnerNeg, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
        );

        nmaVisualizationPanelLayout.linkSize(javax.swing.SwingConstants.VERTICAL, new java.awt.Component[] {corrButton, correlationStrategyButton});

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
                .addContainerGap(180, Short.MAX_VALUE))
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
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 615, Short.MAX_VALUE)
                    .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 615, Short.MAX_VALUE))
                .addContainerGap())
        );
        nmaNMAPanelLayout.setVerticalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaNMAPanelLayout.createSequentialGroup()
                .addGap(0, 0, Short.MAX_VALUE)
                .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 176, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        javax.swing.GroupLayout nmaComputationPanelLayout = new javax.swing.GroupLayout(nmaComputationPanel);
        nmaComputationPanel.setLayout(nmaComputationPanelLayout);
        nmaComputationPanelLayout.setHorizontalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 676, Short.MAX_VALUE)
                .addGap(210, 210, 210))
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 637, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        nmaComputationPanelLayout.setVerticalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 280, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 306, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(112, 112, 112))
        );

        jScrollPane4.setViewportView(nmaComputationPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.DEFAULT_SIZE, 470, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane4, javax.swing.GroupLayout.PREFERRED_SIZE, 887, javax.swing.GroupLayout.PREFERRED_SIZE)
        );

        jScrollPane4.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.jScrollPane4.AccessibleContext.accessibleName")); // NOI18N
    }// </editor-fold>//GEN-END:initComponents

    private void nmaSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_nmaSliderStateChanged
        this.amplitude.setText(String.format("%d", this.getAmplitudeSliderValue()));
        //        JSlider source = (JSlider) evt.getSource();
        //        if (!source.getValueIsAdjusting()) {
        ////            int amplitude = (int)source.getValue();
        ////            List<ModeTrajectory> listMt = Arrays.asList( nmaController.getActiveModeTrajectories().toArray(new ModeTrajectory[ nmaController.getActiveModeTrajectories().size()]));
        ////            ModeTrajectory mt = listMt.get(0);
        ////            mt.setAmplitude(amplitude);
        ////           this.testModeTrajectory();
        //        }
    }//GEN-LAST:event_nmaSliderStateChanged

    private void computeTrajButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeTrajButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);
        Structure struct = nmaController.getSelectedStructure();
        // stops the animation playback if played?
        if (struct.isDynamic()) {
            DynamicsController.getDefault().stop();
        }

        // Gather modeTrajectory object state
        this.testModeTrajectory();

        if (nmaListSelModel.isEmpty() && nmaController.getActiveNMAResultStructSetMap().get(struct) != null) {
            List<NMA> wholeNMAList = new ArrayList<>(nmaController.getActiveNMAResultStructSetMap().get(struct).iterator().next()
                    .getNMAs().getNMAList().subList(this.getModeRangeSliderValueLower(), this.getModeRangeSliderValueUpper()));
            nmaController.addModeInActiveCombination(struct, wholeNMAList);
        }

        try {
            nmaController.computeTraj(getSelectedStructure())
                    .whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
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

            // re-enable structure removing
            StructureTopComponent stc = (StructureTopComponent) WindowManager.getDefault()
                    .findTopComponent(StructureTopComponent.ID);
            if (stc != null) {
                stc.getStructurePanel(getSelectedStructure()).setCloseEnabled(true);
            }
        }
    }//GEN-LAST:event_computeTrajButtonActionPerformed

    private void removeModeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_removeModeButtonActionPerformed
        if (!nmaListSel.getSelectedValuesList().isEmpty()) {
            List<Integer> tempNmaListSel = new ArrayList();
            if (nmaListSel.getSelectedValuesList().size() > 1) {
                nmaController.removeModeInActiveCombination(nmaController.getSelectedStructure(), nmaListSel.getSelectedValuesList());
            } else {
                List<NMA> tempList = new ArrayList<>();
                NMA value = nmaListSel.getModel().getElementAt(nmaListSel.getSelectedIndex());
                tempList.add(value);
                nmaController.removeModeInActiveCombination(nmaController.getSelectedStructure(), tempList);
            }
            nmaListSel.setSelectedIndex(0);
            tempNmaListSel.add(0);
            nmaListSelIndexMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
            if (nmaListSel.getModel().getSize() > 0) {
                NMA value = nmaListSel.getModel().getElementAt(0);
                if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                    nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                }
            }
        }
        setGUIEnabled(true, true);
    }//GEN-LAST:event_removeModeButtonActionPerformed

    private void addModeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addModeButtonActionPerformed
        //List<Integer> list = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toList());
        Structure struct = nmaController.getSelectedStructure();
        if (nmaList.getSelectedValuesList().size() > 1) {
            nmaController.addModeInActiveCombination(struct, nmaList.getSelectedValuesList());
        } else if (!nmaList.getSelectedValuesList().isEmpty()) {
            // TODO set single mode added to active Struct Mode? => NO, just added not selected!
            NMA value = nmaList.getModel().getElementAt(nmaList.getSelectedIndex());
            //        ((DefaultListModel<NMA>) nmaListSel.getModel()).addElement(value);
            List<NMA> tempList = new ArrayList<>();
            tempList.add(value);
            nmaController.addModeInActiveCombination(nmaController.getSelectedStructure(), tempList);
        }
        setGUIEnabled(true, true);
        //        if (nmaListSel.getModel().getSize() == 1) {
        //            if (nmaController.getActiveModeByStruct() != null) {
        //                if (!nmaController.isCombinationActiveByStruct(value)) {
        //                    nmaController.setActiveModeByStruct(value);
        //                }
        //            } else {
        //                nmaController.setActiveModeByStruct(value);
        //            }
        //        } else if (nmaListSel.getModel().getSize() > 1) {
        //            NMA valueDefault = nmaListSel.getModel().getElementAt(0);
        //            if (nmaController.getActiveModeByStruct() != null) {
        //                if (!nmaController.isCombinationActiveByStruct(valueDefault)) {
        //                    nmaController.setActiveModeByStruct(valueDefault);
        //                }
        //            } else {
        //                nmaController.setActiveModeByStruct(valueDefault);
        //            }
        //        }
    }//GEN-LAST:event_addModeButtonActionPerformed

    private void nmaListSelMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_nmaListSelMouseClicked
        if (nmaListSel.locationToIndex(evt.getPoint()) != -1) {
            Structure struct = nmaController.getSelectedStructure();
            NMA value = (NMA) nmaListSel.getModel().getElementAt(nmaListSel.locationToIndex(evt.getPoint()));
            List<Integer> listSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toList());
            List<NMA> stockList = new ArrayList<>();
            for (Object o : ((DefaultListModel<NMA>) nmaListSelModel).toArray()) {
                stockList.add((NMA) o);
            }
            nmaController.setActiveNmaListSel(stockList);
            if (nmaListSelIndexMapByStruct.get(struct) == null || !nmaListSelIndexMapByStruct.get(struct).containsAll(listSel)) {
                // TODO first selection of Mode(s) in nmaListSel
                nmaListSelIndexMapByStruct.put(struct, listSel);
                if (nmaListSel.getSelectedValuesList().size() == 1) {
                    if (!nmaController.isActiveByStruct(struct, value)) {
                        nmaListSelIndexMapByStruct.put(struct, listSel);
                        nmaController.setActiveModeByStruct(struct, value);
                    }
                } else {
                    // TODO forcing first mode selection when more than 1 mode is selected: should be changed 
                    /*NMA firstMode = (NMA) nmaListSel.getModel().getElementAt(Collections.min(listSel));
                    if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), firstMode)) {
                        nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), firstMode);
                    }*/
                    // TODO instead replace to modeCombination. And remove activeModeStruct to only consider modeCombination
                    nmaController.replaceModeListInActiveCombination(struct, nmaListSel.getSelectedValuesList());
                    nmaListSelIndexMapByStruct.put(struct, listSel);
                    if (nmaController.getActiveModeByStruct(struct) != null) {
                        nmaController.removeModeInActiveModeStructMap(struct);
                    }
                }
            } else {
                // TODO deselect mode (in nmaListSel) on click
                if (nmaListSelIndexMapByStruct.get(nmaController.getSelectedStructure()) != null) {
                    nmaListSelIndexMapByStruct.get(nmaController.getSelectedStructure()).removeAll(listSel);
                    if (nmaListSel.getSelectedValuesList().size() == 1) {
                        //if (nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                        nmaController.removeModeInActiveModeStructMap(nmaController.getSelectedStructure());
                        //}
                        nmaListSel.removeSelectionInterval(listSel.get(0), listSel.get(0));
                    }
                }
            }
            refreshGUI();
        }
    }//GEN-LAST:event_nmaListSelMouseClicked

    private void modeWizardButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modeWizardButtonActionPerformed
        showOpenWizard(null);
    }//GEN-LAST:event_modeWizardButtonActionPerformed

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
                        // either fnished or failed, re-enable all GUI components
                        //WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                        stp.getStructurePanel(structure).setCloseEnabled(true);
                        //refreshComboBoxes(true);
                    });

        }
    }//GEN-LAST:event_importButtonActionPerformed

    private void isAChainFilterRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isAChainFilterRadioButtonActionPerformed
        nmaController.setIsAChainFilter(isAChainFilterRadioButton.isSelected());
    }//GEN-LAST:event_isAChainFilterRadioButtonActionPerformed

    private void motionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_motionButtonActionPerformed
        if (!nmaController.getVoronoiSpheresSnapMap().isEmpty()) {
            nmaController.setEmptyVoronoiSpheresSnapMap();
        }
        //        nmaController.motionModelling();
        renderManager.activateStructureRenderingType(WaterArrowsRenderingType.WATER_ARROW_3D);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI_VERTICES);
        renderManager.activateStructureRenderingType(NMARenderingType.NMA_VORONOI);
        renderManager.refresh();
        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_motionButtonActionPerformed

    private void secondSnapshotJSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_secondSnapshotJSpinnerStateChanged
        nmaController.setSecondSnapshotForComparison((Integer) secondSnapshotJSpinner.getValue());
    }//GEN-LAST:event_secondSnapshotJSpinnerStateChanged

    private void firstSnapshotJSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_firstSnapshotJSpinnerStateChanged
        nmaController.setFirstSnapshotForComparison((Integer) firstSnapshotJSpinner.getValue());
    }//GEN-LAST:event_firstSnapshotJSpinnerStateChanged

    private void vertexThresholdSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_vertexThresholdSpinnerStateChanged
        nmaController.setVertexThreshold(getPreciseDoubleValue(vertexThresholdSpinner));
    }//GEN-LAST:event_vertexThresholdSpinnerStateChanged

    private void solutionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_solutionComboBoxActionPerformed
        nmaController.setActiveTunnelSolution(solutionComboBox.getSelectedItem());
    }//GEN-LAST:event_solutionComboBoxActionPerformed

    private void ClearVoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_ClearVoronoiButtonActionPerformed
        nmaController.clearVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe());
    }//GEN-LAST:event_ClearVoronoiButtonActionPerformed

    private void selectionComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectionComboBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_selectionComboBoxActionPerformed

    private void VoronoiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_VoronoiButtonActionPerformed

        Tunnel tunnel = nmaController.getActiveTunnel();

        nmaController.clearVoronoiBuffers();
        GlobalSelection sel = (GlobalSelection) selectionComboBox.getSelectedItem();
        nmaController.computeVoronoiDiagram(getSelectedStructure(), new ArrayList<>(sel.getAtoms()));
        nmaController.visualizeVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe()/*, tunnel.getTunnelSnapshotById(0).getSpheres()*/);
    }//GEN-LAST:event_VoronoiButtonActionPerformed

    private void chartButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);
        nmaController.setBoolSR(false);
        nmaController.testModeExploration(false);
        Tunnel tunnelFromComp = null;

        tunnelFromComp = nmaController.getActiveTunnel();

        nmaController.computeChart((NMAResult) nmaController.getFirstActiveNMAResultByStruct(nmaController.getPreviousStructure()), (List<String>) chainList.getSelectedValuesList(),
                tunnelFromComp)
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                });
        refresh();
    }//GEN-LAST:event_chartButtonActionPerformed

    private void correlationsSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinnerStateChanged
        NMAController.getDefault().setCorrelationThreshold((float) getPreciseDoubleValue(correlationsSpinner) / 100f);
    }//GEN-LAST:event_correlationsSpinnerStateChanged

    private void correlationStrategyButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_correlationStrategyButtonActionPerformed
        if (correlationStrategyButton.isSelected()) {
            renderManager.activateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
        } else {
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
        }
    }//GEN-LAST:event_correlationStrategyButtonActionPerformed

    private void corrButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_corrButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);
        nmaController.computeCorrelations((NMAResult) nmaController.getFirstActiveNMAResultByStruct(nmaController.getPreviousStructure()), (List<String>) chainList.getSelectedValuesList())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                    renderManager.activateStructureRenderingType(NMARenderingType.NMA_CORRELATION);
                });
    }//GEN-LAST:event_corrButtonActionPerformed

    private void vectorfieldRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_vectorfieldRadioButtonActionPerformed
        if (vectorfieldRadioButton.isSelected()) {
            //renderManager.activateStructureRenderingType(NMARenderingType.NMA_VECTORFIELD);
            renderManager.activateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
        } else {
            //renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_VECTORFIELD);
            renderManager.deactivateStructureRenderingType(NMARenderingType.NMA_ARROW_VECTORFIELD);
        }
        nmaController.setIsVectorField(vectorfieldRadioButton.isSelected());
    }//GEN-LAST:event_vectorfieldRadioButtonActionPerformed

    private void fluctButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_fluctButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);
        nmaController.computeFluctuations((NMAResult) nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()), (List<String>) chainList.getSelectedValuesList())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        setGUIEnabled(true, false);
                        // Color change for FLuctuations
                        ColoringStrategy nmaColoringStrategy = structureColorController
                                .getColoringStrategy(structureColorController.RESIDUE_COLORING_TYPE, "NormalModeColoringStrategy");
                        try {
                            structureColorController.applyColoringStrategy(nmaColoringStrategy);
                        } catch (NullPointerException ex) {
                            ColorSchemeManager cSM = Lookup.getDefault().lookup(ColorSchemeManager.class);
                            cSM.addColorScheme(new ColorScheme.Builder("TEST").build());
                            //structureColorController.applyColoringStrategy(nmaColoringStrategy);
                            structureColorController.setColoringStrategy(nmaColoringStrategy, nmaController.getPreviousStructure());
                        }
                        nmaController.setIsColorStrategyFluctWanted(true);
                        structureColorController.fireColoringChanged();
                    });
                });
    }//GEN-LAST:event_fluctButtonActionPerformed

    private void restoreColoringButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreColoringButtonActionPerformed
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
    }//GEN-LAST:event_restoreColoringButtonActionPerformed

    private void chainListMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_chainListMouseClicked
        nmaController.setActiveChainList(chainList.getSelectedValuesList());
    }//GEN-LAST:event_chainListMouseClicked

    private void isNmVecNormalizedRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isNmVecNormalizedRadioButtonActionPerformed
        nmaController.setIsNmVecNormalized(isNmVecNormalizedRadioButton.isSelected());
    }//GEN-LAST:event_isNmVecNormalizedRadioButtonActionPerformed

    private void isWholeSetRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isWholeSetRadioButtonActionPerformed
        nmaController.setIsWholeSet(isWholeSetRadioButton.isSelected());
    }//GEN-LAST:event_isWholeSetRadioButtonActionPerformed

    private void isRawModesRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isRawModesRadioButtonActionPerformed
        nmaController.setIsRawModes(isRawModesRadioButton.isSelected());
    }//GEN-LAST:event_isRawModesRadioButtonActionPerformed

    private void isOnlyCalphasRadioButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_isOnlyCalphasRadioButtonActionPerformed
        nmaController.setIsOnlyCalphas(isOnlyCalphasRadioButton.isSelected());
    }//GEN-LAST:event_isOnlyCalphasRadioButtonActionPerformed

    private void computeModesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeModesActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);
        nmaController.computeNormalModes()
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> {
                        setGUIEnabled(true, false);
                    });
                });
    }//GEN-LAST:event_computeModesActionPerformed

    private void advancedSettingsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_advancedSettingsCheckBoxActionPerformed
        advancedSettings = advancedSettingsCheckBox.isSelected();
        refresh();
    }//GEN-LAST:event_advancedSettingsCheckBoxActionPerformed

    private void correlationsSpinnerNegStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_correlationsSpinnerNegStateChanged
        NMAController.getDefault().setCorrelationThresholdNeg((float) getPreciseDoubleValue(correlationsSpinnerNeg) / 100f);
    }//GEN-LAST:event_correlationsSpinnerNegStateChanged

    private void modeRangeSliderStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_modeRangeSliderStateChanged
        this.modeRangeLowerJLabel.setText(String.format("%d", this.getModeRangeSliderValueLower()));
        this.modeRangeUpperJLabel.setText(String.format("%d", this.getModeRangeSliderValueUpper()));
    }//GEN-LAST:event_modeRangeSliderStateChanged

    public void showOpenWizard(File[] pdbFiles) {
        OpenModeWizardIterator wizardIterator = new OpenModeWizardIterator();

        @SuppressWarnings("unchecked")
        WizardDescriptor wizardDescriptor = new WizardDescriptor(wizardIterator);
        // {0} will be replaced by WizardDescriptor.Panel.getComponent().getName()
        // {1} will be replaced by WizardDescriptor.Iterator.name()
        wizardDescriptor.setTitleFormat(new MessageFormat("{0} ({1})"));
        wizardDescriptor.setTitle("Open Normal Mode File(s)");
        //wizardDescriptor.setOptions(options);
        //wizardDescriptor.putProperty(WizardDescriptor., Boolean.FALSE);
        wizardDescriptor.putProperty(OpenModeWizardPanel.SELECTED_FILES, pdbFiles);

        Dialog dialog = DialogDisplayer.getDefault().createDialog(wizardDescriptor);
        dialog.setVisible(true);
        dialog.toFront();

        boolean cancelled = wizardDescriptor.getValue() != WizardDescriptor.FINISH_OPTION;
        if (!cancelled) {
            //File[] files = (File[]) wizardDescriptor.getProperty(OpenModeWizardPanel.SELECTED_FILES);
            Map<Map.Entry<Integer, File>, Structure> filesStructMap = (Map<Map.Entry<Integer, File>, Structure>) wizardDescriptor.getProperty(OpenModeWizardPanel.SELECTED_FILE_STRUCT_MAP);
            ModeFileFormat format = (ModeFileFormat) wizardDescriptor.getProperty(OpenModeWizardPanel.FORMAT);
            nmaController.setActiveModeFileStructMap(filesStructMap);
            StructureTopComponent stp = (StructureTopComponent) WindowManager.getDefault().findTopComponent("StructureTopComponent");

            if (format == ModeFileFormat.WEBNMA) {
                for (Entry<Map.Entry<Integer, File>, Structure> entry : filesStructMap.entrySet()) {
                    if (stp != null) {
                        stp.getStructurePanel(entry.getValue()).setCloseEnabled(false);
                    }
                    nmaController.loadFile(entry.getValue(), entry.getKey().getValue()).whenComplete((r, t) -> {
                        // either fnished or failed, re-enable all GUI components
                        //WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                        stp.getStructurePanel(entry.getValue()).setCloseEnabled(true);
                        //refreshComboBoxes(true);
                    });
                }
            }
        }
        //this.refreshGUI();
    }

    private void openFiles(File[] files) {
        LoaderController lc = Lookup.getDefault().lookup(LoaderController.class);

        List<File> unknown = new ArrayList<>();
        for (File f : files) {
            try {
                lc.loadStructure(f);
            } catch (UnknownStructureFormatException ex) {
                unknown.add(f);
            }
        }

        // report files with unknown structure file formats
        if (!unknown.isEmpty()) {
            StringBuilder sb = new StringBuilder();

            sb.append("Unable to open structure(s) due to unknown file format:\n");
            sb.append("\n");
            for (File f : unknown) {
                sb.append(f.getAbsolutePath()).append("\n");
            }

            Dialogs.showErrorMessageDialog(sb.toString(), "Open Structure(s)");
        }
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton ClearVoronoiButton;
    private javax.swing.JButton VoronoiButton;
    private javax.swing.JButton addModeButton;
    private javax.swing.JCheckBox advancedSettingsCheckBox;
    private javax.swing.JLabel amplitude;
    private javax.swing.JLabel amplitudeLabel;
    private javax.swing.JList<String> chainList;
    private javax.swing.JButton chartButton;
    private javax.swing.JButton computeModes;
    private javax.swing.JButton computeTrajButton;
    private javax.swing.JLabel computedForChainsjLabel;
    private javax.swing.JButton corrButton;
    private javax.swing.JToggleButton correlationStrategyButton;
    private javax.swing.JSpinner correlationsSpinner;
    private javax.swing.JSpinner correlationsSpinnerNeg;
    private javax.swing.JSpinner firstSnapshotJSpinner;
    private javax.swing.JButton fluctButton;
    private javax.swing.JButton importButton;
    private javax.swing.JRadioButton isAChainFilterRadioButton;
    private javax.swing.JRadioButton isMassWeightedRadioButton;
    private javax.swing.JRadioButton isNmVecNormalizedRadioButton;
    private javax.swing.JRadioButton isOnlyCalphasRadioButton;
    private javax.swing.JRadioButton isRawModesRadioButton;
    private javax.swing.JRadioButton isWholeSetRadioButton;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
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
    private javax.swing.JButton removeModeButton;
    private javax.swing.JButton restoreColoringButton;
    private javax.swing.JSpinner secondSnapshotJSpinner;
    private javax.swing.JComboBox<GlobalSelection> selectionComboBox;
    private javax.swing.JLabel snapshotChoiceJLabel;
    private javax.swing.JComboBox<String> solutionComboBox;
    private javax.swing.JRadioButton vectorfieldRadioButton;
    private javax.swing.JSpinner vertexThresholdSpinner;
    // End of variables declaration//GEN-END:variables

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
    public void refreshComboBoxes(boolean refreshNma) {
        Structure structure = getSelectedStructure();
        if (structure != null) {
            if (selectionComboBoxModel.getSize() > 0) {
                selectionComboBoxModel.removeAllElements();
            }
            selectionController.getActiveSelections().forEach((globalSelection) -> selectionComboBoxModel.addElement(globalSelection));

            // Chain list data
            List<String> selectedChains = chainList.getSelectedValuesList();
            if (refreshNma) {
                chainListModel.removeAllElements();
                nmaListModel.removeAllElements();
                for (int i = 6; i < 50; i++) {
                    if (nmaController.getFirstActiveNMAResultByStruct(structure) != null) {
                        NMA nma = nmaController.getFirstActiveNMAResultByStruct(structure).getNMAs().getNMAList().get(i);
                        nmaListModel.addElement(nma);
                    }
                }
                for (Chain ch : structure.getChains()) {
                    chainListModel.addElement(ch.getIdentifier());
                }
                List<Integer> ind = new ArrayList<>();
                List<String> structListString = structure.getChains().stream().map(Chain::getIdentifier).collect(Collectors.toList());
                for (String st : selectedChains) {
                    ind.add(structListString.indexOf(st));
                }
                Integer[] indices = new Integer[ind.size()];
                ind.toArray(indices);
                chainList.setSelectedIndices(Arrays.stream(indices).mapToInt(Integer::intValue).toArray());
                if (ind.isEmpty()) {
                    chainList.setSelectedIndex(0);
                }
                nmaController.setActiveChainList(chainList.getSelectedValuesList());
                if (nmaListSelIndexMapByStruct.get(nmaController.getSelectedStructure()) != null) {
                    List<Integer> alreadySelectedIndex = nmaListSelIndexMapByStruct.get(nmaController.getSelectedStructure());
                    nmaListSelModel.removeAllElements();
                    if (nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null) {
                        Set<NMA> activeModes = nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist();
                        for (NMA mode : activeModes) {
                            if (!nmaListSelModel.contains(mode)) {
                                nmaListSelModel.addElement(mode);
                            }
                        }
                        if (alreadySelectedIndex.size() > 0 && alreadySelectedIndex.get(0) <= nmaListSel.getModel().getSize() - 1) {
                            nmaListSel.setSelectedIndices(alreadySelectedIndex.stream()
                                    .mapToInt(Integer::intValue)
                                    .toArray());
                            NMA value = nmaListSel.getModel().getElementAt(alreadySelectedIndex.get(0));
                            if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                                nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                            }
                        } else if (nmaListSel.getModel().getSize() > 0) {
                            nmaListSel.setSelectedIndex(0);
                            ArrayList<Integer> tempNmaListSel = new ArrayList();
                            tempNmaListSel.add(0);
                            nmaListSelIndexMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                            NMA value = nmaListSel.getModel().getElementAt(0);
                            if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                                nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                            }
                        } else {
                            nmaListSel.setSelectedIndex(0);
                            ArrayList<Integer> tempNmaListSel = new ArrayList();
                            tempNmaListSel.add(0);
                            nmaListSelIndexMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                        }
                    }
                    setGUIEnabled(true, true);
                } else {
                    // TODO First refresh after adding The structure. Also from computed modes?

                    // nmaListSel.setSelectedIndex(0);
                    //ArrayList<Integer> tempNmaListSel = new ArrayList();
                    //tempNmaListSel.add(0);
                    //nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                    //nmaListSelModel.removeAllElements();
                    /*if (nmaListSel.getModel().getSize() > 0) {
                        NMA value = nmaListSel.getModel().getElementAt(0);
                        if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                            nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                        }
                    }*/
                }
                if (nmaController.getFirstActiveNMAResultByStruct(structure) != null) {
                    StringBuilder sb = new StringBuilder();
                    if (!nmaController.getFirstActiveNMAResultByStruct(structure).getComputedForChainList().isEmpty()) {
                        nmaController.getFirstActiveNMAResultByStruct(structure).getComputedForChainList().forEach(s -> sb.append(s).append(", "));
                        sb.setLength(sb.length() - 2);
                        computedForChainsjLabel.setText(sb.toString());
                    } else {
                        computedForChainsjLabel.setText("");
                    }
                } else {
                    computedForChainsjLabel.setText("");
                }
            } else {
                /* List<String> where = new ArrayList<>();
                List<Integer> ind = new ArrayList<>();
                selectedChains.forEach((st) -> {
                    ind.add(selectedChains.indexOf(st));
                });
                structure.getChains().forEach((ch) -> {
                    where.add(ch.getIdentifier());
                });
                String[] simpleArray = new String[where.size()];
                Integer[] indices = new Integer[ind.size()];
                where.toArray(simpleArray);
                ind.toArray(indices);
                chainList.setListData(simpleArray);
                chainList.setSelectedIndices(Arrays.stream(indices).mapToInt(Integer::intValue).toArray());*/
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
            setGUIEnabled(true, true);
        } else {
            setGUIEnabled(false, true);
        }
    }

    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(cz.caver.nma.gui.Bundle.CTL_NMATopComponent());
        } else {
            setName(cz.caver.nma.gui.Bundle.CTL_NMATopComponent() + " (" + title + ")");
        }
    }

    public void refresh() {
        if (loading) {
            return;
        }
        refreshGUI();

        Structure structure = getSelectedStructure();
        if (structure == null) {
            setGUIEnabled(false, true);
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

    private int getModeRangeSliderValueLower() {
        return ((int) this.modeRangeSlider.getLowerValue());
    }

    private int getModeRangeSliderValueUpper() {
        return ((int) this.modeRangeSlider.getUpperValue());
    }

    public List<String> getSelectedListChains() {
        return (List<String>) chainList.getSelectedValuesList();
    }

    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);

        // advanced settings
        nmaSelectionPanel.setVisible(advancedSettings);
        nmaNMAPanel.setVisible(advancedSettings);

        revalidate();
        setGUIEnabled(false, false);
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    public void setGUIEnabled(boolean enabled, boolean excludeImport) {
        setModeSelectionGUIEnabled(enabled);
        setTrajectoryGUIEnabled(enabled);
        setModeVisualizationGUIEnabled(enabled);

        if (!excludeImport) {
            setComputationEnabled(enabled);
        }

        if (nmaComputationPanel != null) {
            nmaComputationPanel.repaint();
        }
    }

    public void setComputationEnabled(boolean enabled) {
        if (importButton != null && modeWizardButton != null && computeModes != null) {
            importButton.setEnabled(enabled);
            modeWizardButton.setEnabled(enabled);
            computeModes.setEnabled(enabled);
        }
    }

    private void setModeVisualizationGUIEnabled(boolean enabled) {
        if (fluctButton != null && corrButton != null && correlationStrategyButton != null && correlationsSpinner != null && vectorfieldRadioButton != null) {
            fluctButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            restoreColoringButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            corrButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            correlationStrategyButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                    && Lookup.getDefault().lookup(NMAController.class).getCorrMapByStruct(getSelectedStructure()) != null);
            correlationsSpinner.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            vectorfieldRadioButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    && !nmaListSelModel.isEmpty());
            if (!vectorfieldRadioButton.isEnabled() && vectorfieldRadioButton.isSelected()) {
                vectorfieldRadioButton.setSelected(false);
            } else if (vectorfieldRadioButton.isEnabled() && renderManager.isStructureRenderingTypePresent(NMARenderingType.NMA_ARROW_VECTORFIELD)) {
                vectorfieldRadioButton.setSelected(true);
            }
        }
    }

    private void setTrajectoryGUIEnabled(boolean enabled) {
        if (computeTrajButton != null && nmaSlider != null && chainList != null && amplitude != null) {
            //computeTrajButton.setEnabled(Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
            //        && !nmaListSelModel.isEmpty());
            nmaSlider.setEnabled(Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    && !nmaListSelModel.isEmpty());
            chainList.setEnabled(Lookup.getDefault().lookup(NMAController.class).getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
            amplitude.setEnabled(Lookup.getDefault().lookup(NMAController.class).getActiveCombinationByStruct(getSelectedStructure()) != null
                    && !nmaListSelModel.isEmpty());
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
//        if (this.modeTrajectoryTest == null) {
        this.modeTrajectoryTest = new ModeTrajectory();
//        }
        modeTrajectoryTest.setAmplitude(this.getAmplitudeSliderValue());
        modeTrajectoryTest.setStructure(getSelectedStructure());

        modeTrajectoryTest.setTunnel(nmaController.getActiveTunnel());

        modeTrajectoryTest.setChains((List<String>) chainList.getSelectedValuesList());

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

    /**
     * Stores all values from GUI to settings.
     */
//    private void updateSettings() {
//        Site bs = siteController.getCurrentSite();
//        if (bs != null) {
//            bs.setPosition(getAbsolutePosition());
//            caverParams.setSite(bs);
//        }
//    }
//    public File getPreferredDir() {
//        return new File(outputDirectoriesTextPane.getText());
//    }
    /**
     * {@inheritDoc }
     * <p>
     * When invoked the color of the panel will be updated.
     */
    @Override
    public void onExampleColorChangedEvent(java.awt.Color color) {
//        colorPanel.setBackground(color);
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
        refreshComboBoxes(true);
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        refresh();
        refreshComboBoxes(false);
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

        refresh();
        refreshComboBoxes(true);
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

        refresh();
        refreshComboBoxes(true);
        //if (nmaController.getDataset(NMADataType.NMA) != null) {
        //    nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
        //}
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
        if (!structureController.getActiveStructures().isEmpty()) {
            setGUIEnabled(true, false);
        }

        refresh();
        refreshComboBoxes(true);
        repaint();
    }

    @Override
    public void nmaResultRemoved(NMAEvent e) {
        refresh();
        refreshComboBoxes(true);
    }

    @Override
    public void nmaRemoved(NMAEvent e) {
        refreshComboBoxes(true);
    }

    @Override
    public void activeNMAsChanged(NMAEvent e) {
//        if (nmaController.getActiveCombination() != null) {
        nmaListSel.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
//            List<Integer> ids = new ArrayList<>();
//            for (NMA nm : nmaController.getActiveCombination().getNmalist()) {
//                ids.add(nm.getNumber());
//            }
//            Integer[] stockArr = new Integer[ids.size()];
//            stockArr = ids.toArray(stockArr);
//            nmaList.setSelectedIndices(Arrays.stream(stockArr).mapToInt(Integer::intValue).toArray());
//        }
        if (nmaController.getActiveModeByStruct(getSelectedStructure()) != null) {
            // Single active mode
//            nmaList.clearSelection();
//            nmaList.setSelectedIndex(nmaController.getActiveModeByStruct().getNumber());
//            NMA[] stockArr = new NMA[nmaListSel.getModel().getSize()];
            List<NMA> stockList = new ArrayList<>();
            for (Object o : ((DefaultListModel<NMA>) nmaListSel.getModel()).toArray()) {
                stockList.add((NMA) o);
            }
            if (!stockList.contains(nmaController.getActiveModeByStruct(getSelectedStructure()))) {
                ((DefaultListModel<NMA>) nmaListSel.getModel()).addElement(nmaController.getActiveModeByStruct(getSelectedStructure()));
            }
        } else {
            nmaListSel.clearSelection();
            if (((DefaultListModel<NMA>) nmaListSel.getModel()).toArray().length > 0) {
                nmaListSel.setSelectedIndex(0);
            }
        }
    }

    @Override
    public void activeNMASetsChanged() {
        refresh();
    }

    @Override
    public void refreshNMAResultEvent(NMAEvent e) {
        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void activeNMACombinationsChanged(NMACombinationEvent e) {
        List<NMA> stockList = new ArrayList<>();
        Structure struct = nmaController.getSelectedStructure();
        for (Object o : ((DefaultListModel<NMA>) nmaListSel.getModel()).toArray()) {
            stockList.add((NMA) o);
        }
        if (nmaController.getActiveCombinationByStruct(struct) != null /*&& nmaController.getActiveCombination().getNmalist().size() > 1*/) {
            nmaListSel.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

            for (NMA nm : nmaController.getActiveCombinationByStruct(struct).getNmalist()) {
                if (!stockList.contains(nm)) {
                    ((DefaultListModel<NMA>) nmaListSel.getModel()).addElement(nm);
                    if (!nm.isSelected()) {
                        nm.setSelected(true, true);
                    }
                }
            }
            for (NMA nm : stockList) {
                if (!nmaController.getActiveCombinationByStruct(struct).getNmalist().contains(nm)) {
                    // TODO removed the unselected modes from the activeCombinvation but not from nmaListSel
                    /*((DefaultListModel<NMA>) nmaListSel.getModel()).removeElement(nm);                  
                    if (nm.isSelected()) {
                        nm.setSelected(false, true);
                    }*/
                    // Handle vectorFieldRadioButton
                    if (vectorfieldRadioButton.isSelected()) {
                        vectorfieldRadioButton.setSelected(false);
                    }
                }
            }

            nmaController.setActiveCombinationChart((GenericProperty) nmaController.getActiveCombinedChart());
            if (nmaListSelIndexMapByStruct.get(struct) != null) {
                List<Integer> alreadySelectedIndex = nmaListSelIndexMapByStruct.get(struct);
                // TODO Remove and add activeModeCombination: should be changed
                //nmaListSelModel.removeAllElements();
                if (nmaController.getActiveCombinationByStruct(struct) != null) {
                    /*Set<NMA> activeModes = nmaController.getActiveCombinationByStruct(struct).getNmalist();
                    for (NMA mode : activeModes) {
                        if (!nmaListSelModel.contains(mode)) {
                            nmaListSelModel.addElement(mode);
                        }
                    }*/
                    if (alreadySelectedIndex.size() > 0 && alreadySelectedIndex.get(0) <= nmaListSel.getModel().getSize() - 1) {
                        NMA alreadyValue = nmaListSel.getModel().getElementAt(alreadySelectedIndex.get(0));
                        NMA activeModeByStruct = nmaController.getActiveModeByStruct(struct);
                        if (activeModeByStruct != null && activeModeByStruct.equals(alreadyValue)) {
                            //nmaListSel.setSelectedIndices(alreadySelectedIndex.stream().mapToInt(Integer::intValue).toArray());
                            if (!nmaController.isActiveByStruct(struct, alreadyValue)) {
                                nmaController.setActiveModeByStruct(struct, alreadyValue);
                            }
                            // TODO the already selected (tried with 7 as first sel) is NOT deselected upon combination 
                            nmaListSel.setSelectedIndex(alreadySelectedIndex.get(0));
                        } else if (e.getNMA().getNmalist().contains(nmaController.getActiveModeByStruct(struct))) {
                            // removed mode is before activeMode
                            //int newIndex = nmaListSelModel.indexOf(nmaController.getActiveModeByStruct(struct));
                            //nmaListSel.setSelectedIndex(newIndex);                            
                            //ArrayList<Integer> tempNmaListSel = new ArrayList();
                            //tempNmaListSel.add(newIndex);
                            //TODO When selecting multiple modes directly in nmaListSel??
                            nmaListSelIndexMapByStruct.put(struct, alreadySelectedIndex);
                        } else if (activeModeByStruct != null && !e.getNMA().getNmalist().contains(activeModeByStruct)) {
                            //nmaListSel.setSelectedIndex(0);
                            ArrayList<Integer> tempNmaListSel = new ArrayList();
                            tempNmaListSel.add(0);
                            nmaListSelIndexMapByStruct.put(struct, tempNmaListSel);
                        } else if (alreadyValue != null) {
                            // TODO the mode combination is selected for the first time??
                            nmaListSel.setSelectedIndices(alreadySelectedIndex.stream().mapToInt(Integer::intValue).toArray());
                            if (!nmaController.isActiveByStruct(struct, alreadyValue)) {
                                nmaController.setActiveModeByStruct(struct, alreadyValue);
                            }
                        }
                    } else if (nmaListSel.getModel().getSize() > 0) {
                        // TODO here we dont want to force the selection of the first mode of the list upon multiple adding
                        /*nmaListSel.setSelectedIndex(0);
                        ArrayList<Integer> tempNmaListSel = new ArrayList();
                        tempNmaListSel.add(0);
                        nmaListSelIndexMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                        NMA value = nmaListSel.getModel().getElementAt(0);
                        if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                            nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                        }*/
                    } else {
                        //nmaListSel.setSelectedIndex(0);
                        ArrayList<Integer> tempNmaListSel = new ArrayList();
                        tempNmaListSel.add(0);
                        nmaListSelIndexMapByStruct.put(struct, tempNmaListSel);
                    }
                }
            } else {
                // TODO first iteration of adding from the normal list one or several selected mode(s)
                nmaListSel.setSelectedIndex(0);
                ArrayList<Integer> tempNmaListSel = new ArrayList();
                tempNmaListSel.add(0);
                nmaListSelIndexMapByStruct.put(struct, tempNmaListSel);
                if (nmaListSel.getModel().getSize() > 0) {
                    NMA value = nmaListSel.getModel().getElementAt(0);
                    if (!nmaController.isActiveByStruct(struct, value)) {
                        nmaController.setActiveModeByStruct(struct, value);
                    }
                }
            }
        } else {
            // active nmaCombination for selected structure is null
            for (NMA nm : stockList) {
                //if (!nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist().contains(nm)) {
                ((DefaultListModel<NMA>) nmaListSel.getModel()).removeElement(nm);
                if (nm.isSelected()) {
                    nm.setSelected(false, true);
                }
                // Handle vectorFieldRadioButton
                if (vectorfieldRadioButton.isSelected()) {
                    vectorfieldRadioButton.setSelected(false);
                }
                //}
            }

            nmaController.setActiveCombinationChart((GenericProperty) nmaController.getActiveCombinedChart());
        }
        //nmaController.setActiveNmaListSel(nmaListSel.getSelectedValuesList());
        // Color change for FLuctuations
        nmaController.colorChangedFluctuations(nmaController.getSelectedStructure());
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
        SwingUtilities.invokeLater(this::refresh);
    }

    @Override
    public void structureRenderingStarted() {
//        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureRenderingFinished() {
//        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureRenderingTypeActivated(StructureRenderingEvent e) {
//        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureRenderingTypeDeactivated(StructureRenderingEvent e) {
//        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureRenderingTypesChanged() {
//        throw new UnsupportedOperationException("Not supported yet."); //To change body of generated methods, choose Tools | Templates.
    }

    @Override
    public void structureVisibilityChanged(StructureRenderingEvent e) {
    }

    @Override
    public void structureStateChanged(StructureRenderingEvent e) {
    }

    @Override
    public void onDatasetReplaced(IDataType dataType, IDataset<? extends IDataItem_OLD> dataset) {
//        nMAPanel1.getChart().fireChartChanged();
        if (((DefaultListModel<NMA>) nmaListSel.getModel()).toArray().length > 0
                && nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null) {
            for (NMA nm : nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist()) {
                if (nm.isSelected() == false) {
                    nm.toggleSelect();
                }
            }
        }
    }

    @Override
    public IDataType getDataType() {
        return NMADataType.NMA;
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void activeTunnelSetsChanged() {
        refreshComboBoxes(false);
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        refreshComboBoxes(false);
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
    }

}
