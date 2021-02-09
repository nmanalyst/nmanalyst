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
import cz.caver.nma.model.ModeExploration;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.properties.NMAPropertyID;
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
import cz.caver.visualization.properties.PropertyController_OLD;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.DefaultListModel;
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
     * The default model for tunnel combo box.
     */
    protected final DefaultComboBoxModel<Tunnel> tunnelComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for Chart combo box.
     */
    public final DefaultComboBoxModel<GenericProperty> chartComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for Combined Chart combo box.
     */
    public final DefaultComboBoxModel<GenericProperty> combinedChartComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for selection combo box *
     */
    public final DefaultComboBoxModel<GlobalSelection> selectionComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * The default model for structure combo box.
     */
//    protected final DefaultComboBoxModel<Structure> structureComboBoxModel = new DefaultComboBoxModel<>();
    /**
     * Last active structure.
     */
    private Structure previousStructure;
    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;
    /**
     * Constructs and initializes this top component with default settings.
     */
    private ModeTrajectory modeTrajectoryTest = null;
    private ModeExploration modeExplorationTest = null;

    private HashMap<Structure, GenericProperty> selPropChartMapByStruct = new HashMap<>();
    private HashMap<Structure, GenericProperty> selPropChartCombinedMapByStruct = new HashMap<>();
    private HashMap<Structure, List<Integer>> nmaListSelMapByStruct = new HashMap<>();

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
        nmaSelectionPanel = new javax.swing.JPanel();
        jScrollPane3 = new javax.swing.JScrollPane();
        nmaListSel = new javax.swing.JList<>();
        addModeButton = new javax.swing.JButton();
        removeModeButton = new javax.swing.JButton();
        jScrollPane2 = new javax.swing.JScrollPane();
        nmaList = new javax.swing.JList<>();
        nmaSelectedLabel = new javax.swing.JLabel();
        nmaAvailableLabel = new javax.swing.JLabel();
        nmaTrajectoryPanel = new javax.swing.JPanel();
        computeTrajButton = new javax.swing.JButton();
        amplitudeLabel = new javax.swing.JLabel();
        amplitude = new javax.swing.JLabel();
        nmaChainSelectionLabel = new javax.swing.JLabel();
        nmaSlider = new javax.swing.JSlider();
        jScrollPane1 = new javax.swing.JScrollPane();
        chainList = new javax.swing.JList<>();
        nmaNMAPanel = new javax.swing.JPanel();
        nmaVisualizationPanel = new javax.swing.JPanel();
        fluctButton = new javax.swing.JButton();
        vectorfieldRadioButton = new javax.swing.JRadioButton();
        corrButton = new javax.swing.JButton();
        correlationStrategyButton = new javax.swing.JToggleButton();
        correlationsSpinner = new javax.swing.JSpinner();
        jLabel3 = new javax.swing.JLabel();
        restoreColoringButton = new javax.swing.JButton();
        nmaTunnelPanel = new javax.swing.JPanel();
        amplitudeSlider2 = new javax.swing.JSlider();
        amplitudeLabel2 = new javax.swing.JLabel();
        nmaSlider2 = new javax.swing.JSlider();
        modeLabel = new javax.swing.JLabel();
        tunnelComboBox = new javax.swing.JComboBox<>();
        spheresButton = new javax.swing.JButton();
        chartComboBox = new javax.swing.JComboBox<>();
        combinedChartComboBox = new javax.swing.JComboBox<>();
        compositionButton = new javax.swing.JButton();
        tunnelSelectionLabel = new javax.swing.JLabel();
        tunnelPropertySinglePanel = new javax.swing.JLabel();
        tunnelPropertyCombinedLabel = new javax.swing.JLabel();
        tunnelAmplitudeLabel = new javax.swing.JLabel();
        tunnelModeLabel = new javax.swing.JLabel();
        nmaSingleChartPanel = new javax.swing.JPanel();
        computeSuggestButton = new javax.swing.JButton();
        computeSuggestEnhanceButton = new javax.swing.JButton();
        sortCheckBox3 = new javax.swing.JCheckBox();
        sortByAverageOverlapCheckBox4 = new javax.swing.JCheckBox();
        colorByAverageOverlapCheckBox2 = new javax.swing.JCheckBox();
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

        javax.swing.GroupLayout nmaGetPanelLayout = new javax.swing.GroupLayout(nmaGetPanel);
        nmaGetPanel.setLayout(nmaGetPanelLayout);
        nmaGetPanelLayout.setHorizontalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createSequentialGroup()
                .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(modeWizardButton)
                .addGap(18, 18, 18)
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        nmaGetPanelLayout.setVerticalGroup(
            nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaGetPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                .addComponent(importButton, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addComponent(modeWizardButton)
                .addComponent(jLabel1)
                .addComponent(computedForChainsjLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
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
        jScrollPane1.setViewportView(chainList);

        javax.swing.GroupLayout nmaTrajectoryPanelLayout = new javax.swing.GroupLayout(nmaTrajectoryPanel);
        nmaTrajectoryPanel.setLayout(nmaTrajectoryPanelLayout);
        nmaTrajectoryPanelLayout.setHorizontalGroup(
            nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                .addGroup(nmaTrajectoryPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(nmaChainSelectionLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 258, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(computeTrajButton)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addComponent(amplitudeLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(amplitude))
                    .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(nmaTrajectoryPanelLayout.createSequentialGroup()
                        .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addGap(158, 158, 158)))
                .addGap(85, 85, 85))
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
                .addComponent(nmaSlider, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(18, 18, 18)
                .addComponent(nmaChainSelectionLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                .addContainerGap())
        );

        nmaSlider.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider.AccessibleContext.accessibleName")); // NOI18N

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

        javax.swing.GroupLayout nmaVisualizationPanelLayout = new javax.swing.GroupLayout(nmaVisualizationPanel);
        nmaVisualizationPanel.setLayout(nmaVisualizationPanelLayout);
        nmaVisualizationPanelLayout.setHorizontalGroup(
            nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaVisualizationPanelLayout.createSequentialGroup()
                        .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(vectorfieldRadioButton)
                            .addComponent(fluctButton))
                        .addGap(42, 42, 42)
                        .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(corrButton)
                            .addComponent(jLabel3))
                        .addGap(10, 10, 10)
                        .addGroup(nmaVisualizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(correlationStrategyButton)
                            .addComponent(correlationsSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 40, javax.swing.GroupLayout.PREFERRED_SIZE)))
                    .addComponent(restoreColoringButton))
                .addContainerGap(183, Short.MAX_VALUE))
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
                    .addComponent(jLabel3))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(restoreColoringButton))
        );

        nmaVisualizationPanelLayout.linkSize(javax.swing.SwingConstants.VERTICAL, new java.awt.Component[] {corrButton, correlationStrategyButton});

        nmaTunnelPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaTunnelPanel.border.title"))); // NOI18N

        amplitudeSlider2.setMaximum(10);
        amplitudeSlider2.setMinimum(-10);
        amplitudeSlider2.setPaintTicks(true);
        amplitudeSlider2.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.Modes.toolTipText")); // NOI18N
        amplitudeSlider2.setValue(5);
        amplitudeSlider2.setName("Modes"); // NOI18N
        amplitudeSlider2.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                amplitudeSlider2StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(amplitudeLabel2, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitudeLabel2.text")); // NOI18N
        amplitudeLabel2.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitudeLabel2.toolTipText")); // NOI18N

        nmaSlider2.setPaintTicks(true);
        nmaSlider2.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider2.toolTipText")); // NOI18N
        nmaSlider2.setValue(100);
        nmaSlider2.setName("Modes"); // NOI18N
        nmaSlider2.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                nmaSlider2StateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(modeLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeLabel.text")); // NOI18N

        tunnelComboBox.setModel(tunnelComboBoxModel);
        tunnelComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tunnelComboBoxActionPerformed(evt);
            }
        });

        spheresButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(spheresButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.spheresButton.text")); // NOI18N
        spheresButton.setToolTipText(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.spheresButton.toolTipText")); // NOI18N
        spheresButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                spheresButtonActionPerformed(evt);
            }
        });

        chartComboBox.setModel(chartComboBoxModel);
        chartComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chartComboBoxActionPerformed(evt);
            }
        });

        combinedChartComboBox.setModel(combinedChartComboBoxModel);
        combinedChartComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                combinedChartComboBoxActionPerformed(evt);
            }
        });

        compositionButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(compositionButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.compositionButton.text")); // NOI18N
        compositionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                compositionButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(tunnelSelectionLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.tunnelSelectionLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(tunnelPropertySinglePanel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.tunnelPropertySinglePanel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(tunnelPropertyCombinedLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.tunnelPropertyCombinedLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(tunnelAmplitudeLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.tunnelAmplitudeLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(tunnelModeLabel, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.tunnelModeLabel.text")); // NOI18N

        javax.swing.GroupLayout nmaTunnelPanelLayout = new javax.swing.GroupLayout(nmaTunnelPanel);
        nmaTunnelPanel.setLayout(nmaTunnelPanelLayout);
        nmaTunnelPanelLayout.setHorizontalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                        .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                            .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(tunnelPropertyCombinedLabel)
                                .addComponent(tunnelPropertySinglePanel))
                            .addGap(10, 10, 10)
                            .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 106, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(chartComboBox, 0, 107, Short.MAX_VALUE)))
                        .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                            .addComponent(tunnelSelectionLabel)
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                            .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                                    .addComponent(tunnelAmplitudeLabel)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                    .addComponent(amplitudeLabel2))
                                .addComponent(amplitudeSlider2, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                                    .addComponent(tunnelModeLabel)
                                    .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                    .addComponent(modeLabel))
                                .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                                    .addGap(10, 10, 10)
                                    .addComponent(nmaSlider2, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE))))
                        .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                            .addComponent(spheresButton)
                            .addGap(18, 18, 18)
                            .addComponent(compositionButton)))
                    .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                        .addGap(42, 42, 42)
                        .addComponent(tunnelComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 107, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        nmaTunnelPanelLayout.linkSize(javax.swing.SwingConstants.HORIZONTAL, new java.awt.Component[] {chartComboBox, combinedChartComboBox});

        nmaTunnelPanelLayout.setVerticalGroup(
            nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaTunnelPanelLayout.createSequentialGroup()
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(tunnelComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tunnelSelectionLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(amplitudeLabel2)
                    .addComponent(tunnelAmplitudeLabel)
                    .addComponent(modeLabel)
                    .addComponent(tunnelModeLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(amplitudeSlider2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(nmaSlider2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tunnelPropertySinglePanel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(combinedChartComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(tunnelPropertyCombinedLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaTunnelPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(spheresButton)
                    .addComponent(compositionButton)))
        );

        nmaTunnelPanelLayout.linkSize(javax.swing.SwingConstants.VERTICAL, new java.awt.Component[] {chartComboBox, combinedChartComboBox});

        amplitudeSlider2.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.amplitudeSlider2.AccessibleContext.accessibleName")); // NOI18N
        nmaSlider2.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider2.AccessibleContext.accessibleName")); // NOI18N
        nmaSlider2.getAccessibleContext().setAccessibleDescription(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSlider2.AccessibleContext.accessibleDescription")); // NOI18N
        modeLabel.getAccessibleContext().setAccessibleDescription(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.modeLabel.AccessibleContext.accessibleDescription")); // NOI18N

        nmaSingleChartPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.nmaSingleChartPanel.border.title"))); // NOI18N
        nmaSingleChartPanel.setPreferredSize(new java.awt.Dimension(440, 76));

        org.openide.awt.Mnemonics.setLocalizedText(computeSuggestButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeSuggestButton.text")); // NOI18N
        computeSuggestButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeSuggestButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(computeSuggestEnhanceButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.computeSuggestEnhanceButton.text")); // NOI18N
        computeSuggestEnhanceButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeSuggestEnhanceButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(sortCheckBox3, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.sortCheckBox3.text")); // NOI18N
        sortCheckBox3.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                sortCheckBox3ActionPerformed(evt);
            }
        });

        sortByAverageOverlapCheckBox4.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(sortByAverageOverlapCheckBox4, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.sortByAverageOverlapCheckBox4.text")); // NOI18N
        sortByAverageOverlapCheckBox4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                sortByAverageOverlapCheckBox4ActionPerformed(evt);
            }
        });

        colorByAverageOverlapCheckBox2.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(colorByAverageOverlapCheckBox2, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.colorByAverageOverlapCheckBox2.text")); // NOI18N
        colorByAverageOverlapCheckBox2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                colorByAverageOverlapCheckBox2ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout nmaSingleChartPanelLayout = new javax.swing.GroupLayout(nmaSingleChartPanel);
        nmaSingleChartPanel.setLayout(nmaSingleChartPanelLayout);
        nmaSingleChartPanelLayout.setHorizontalGroup(
            nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(colorByAverageOverlapCheckBox2)
                    .addComponent(computeSuggestButton))
                .addGap(45, 45, 45)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                        .addComponent(computeSuggestEnhanceButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(sortCheckBox3))
                    .addComponent(sortByAverageOverlapCheckBox4))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        nmaSingleChartPanelLayout.setVerticalGroup(
            nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaSingleChartPanelLayout.createSequentialGroup()
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(computeSuggestButton)
                    .addComponent(sortCheckBox3)
                    .addComponent(computeSuggestEnhanceButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(nmaSingleChartPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(colorByAverageOverlapCheckBox2)
                    .addComponent(sortByAverageOverlapCheckBox4)))
        );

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

        org.openide.awt.Mnemonics.setLocalizedText(isMassWeightedRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isMassWeightedRadioButton.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(isRawModesRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isRawModesRadioButton.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(isOnlyCalphasRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isOnlyCalphasRadioButton.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(isNmVecNormalizedRadioButton, org.openide.util.NbBundle.getMessage(NMATopComponent.class, "NMATopComponent.isNmVecNormalizedRadioButton.text")); // NOI18N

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
                            .addGroup(jPanel1Layout.createSequentialGroup()
                                .addComponent(VoronoiButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(isMassWeightedRadioButton))))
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
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addComponent(isAChainFilterRadioButton)
                                        .addGap(0, 0, Short.MAX_VALUE))
                                    .addGroup(jPanel1Layout.createSequentialGroup()
                                        .addComponent(isNmVecNormalizedRadioButton)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                        .addComponent(isRawModesRadioButton)))))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(isOnlyCalphasRadioButton)
                            .addComponent(isWholeSetRadioButton))))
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
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(chartButton)
                    .addComponent(VoronoiButton)
                    .addComponent(isMassWeightedRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(snapshotChoiceJLabel)
                    .addComponent(ClearVoronoiButton)
                    .addComponent(jLabel2)
                    .addComponent(isWholeSetRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(isOnlyCalphasRadioButton)
                    .addComponent(isRawModesRadioButton)
                    .addComponent(motionButton)
                    .addComponent(isNmVecNormalizedRadioButton))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(isAChainFilterRadioButton)
                .addGap(10, 10, 10))
        );

        javax.swing.GroupLayout nmaNMAPanelLayout = new javax.swing.GroupLayout(nmaNMAPanel);
        nmaNMAPanel.setLayout(nmaNMAPanelLayout);
        nmaNMAPanelLayout.setHorizontalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addGroup(nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(nmaSingleChartPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 624, Short.MAX_VALUE)
                    .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                        .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 622, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 2, Short.MAX_VALUE))
                    .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addComponent(jPanel1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, 625, Short.MAX_VALUE)
        );
        nmaNMAPanelLayout.setVerticalGroup(
            nmaNMAPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaNMAPanelLayout.createSequentialGroup()
                .addComponent(nmaVisualizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 101, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaTunnelPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaSingleChartPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 176, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout nmaComputationPanelLayout = new javax.swing.GroupLayout(nmaComputationPanel);
        nmaComputationPanel.setLayout(nmaComputationPanelLayout);
        nmaComputationPanelLayout.setHorizontalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(nmaComputationPanelLayout.createSequentialGroup()
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(nmaGetPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, 637, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, nmaComputationPanelLayout.createSequentialGroup()
                        .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 355, Short.MAX_VALUE))
                    .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 637, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(210, 210, 210))
        );
        nmaComputationPanelLayout.setVerticalGroup(
            nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, nmaComputationPanelLayout.createSequentialGroup()
                .addComponent(nmaGetPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(nmaComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(nmaSelectionPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(nmaTrajectoryPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 215, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(nmaNMAPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 591, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(78, 78, 78))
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

        // stops the animation playback if played?
        if (structureController.getFirstActiveStructure().isDynamic()) {
            DynamicsController.getDefault().stop();
        }

        // Gather modeTrajectory object state
        this.testModeTrajectory();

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
            nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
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

        if (nmaList.getSelectedValuesList().size() > 1) {
            nmaController.addModeInActiveCombination(nmaController.getSelectedStructure(), nmaList.getSelectedValuesList());
        } else if (!nmaList.getSelectedValuesList().isEmpty()) {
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
            NMA value = (NMA) nmaListSel.getModel().getElementAt(nmaListSel.locationToIndex(evt.getPoint()));
            List<Integer> listSel = Arrays.stream(nmaListSel.getSelectedIndices()).boxed().collect(Collectors.toList());
            if (!nmaListSelMapByStruct.get(nmaController.getSelectedStructure()).containsAll(listSel)) {
                nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), listSel);
                if (nmaListSel.getSelectedValuesList().size() == 1) {
                    if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                        nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                    }
                } else {
                    NMA firstMode = (NMA) nmaListSel.getModel().getElementAt(Collections.min(listSel));
                    if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), firstMode)) {
                        nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), firstMode);
                    }
                }
            } else {
                // deselect mode (in nmaListSel) on click
                if (nmaListSelMapByStruct.get(nmaController.getSelectedStructure()) != null) {
                    nmaListSelMapByStruct.get(nmaController.getSelectedStructure()).removeAll(listSel);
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
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                        stp.getStructurePanel(structure).setCloseEnabled(true);
                        refreshComboBoxes(true);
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
        Tunnel tunnel = (Tunnel) tunnelComboBox.getSelectedItem();
        nmaController.clearVoronoiBuffers();
        GlobalSelection sel = (GlobalSelection) selectionComboBox.getSelectedItem();
        nmaController.computeVoronoiDiagram(getSelectedStructure(), new ArrayList<>(sel.getAtoms()));
        nmaController.visualizeVoronoiDiagram(getSelectedStructure(), getSelectedStructure().getCurrentKeyframe()/*, tunnel.getTunnelSnapshotById(0).getSpheres()*/);
    }//GEN-LAST:event_VoronoiButtonActionPerformed

    private void chartButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartButtonActionPerformed
        // disable all GUI components
        setGUIEnabled(false, false);
        nmaController.setBoolSR(false);
        this.testModeExploration(false);
        nmaController.computeChart((NMAResult) nmaController.getFirstActiveNMAResultByStruct(previousStructure), (List<String>) chainList.getSelectedValuesList(),
                (Tunnel) tunnelComboBoxModel.getSelectedItem())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                });
        refresh();
    }//GEN-LAST:event_chartButtonActionPerformed

    private void colorByAverageOverlapCheckBox2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_colorByAverageOverlapCheckBox2ActionPerformed
        nmaController.setColoringByAverageOverlap(colorByAverageOverlapCheckBox2.isSelected());
    }//GEN-LAST:event_colorByAverageOverlapCheckBox2ActionPerformed

    private void sortByAverageOverlapCheckBox4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_sortByAverageOverlapCheckBox4ActionPerformed
        nmaController.setSortingByAverageOverlap(sortByAverageOverlapCheckBox4.isSelected());
    }//GEN-LAST:event_sortByAverageOverlapCheckBox4ActionPerformed

    private void sortCheckBox3ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_sortCheckBox3ActionPerformed
        nmaController.setSorting(sortCheckBox3.isSelected());
    }//GEN-LAST:event_sortCheckBox3ActionPerformed

    private void computeSuggestEnhanceButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeSuggestEnhanceButtonActionPerformed
        // Gather modeTrajectory object state
        this.testModeExploration(false);

        nmaController.suggestEnhanceChartTunnel((NMAResult) nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()), (List<String>) chainList.getSelectedValuesList(),
                (Tunnel) tunnelComboBoxModel.getSelectedItem())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                });
    }//GEN-LAST:event_computeSuggestEnhanceButtonActionPerformed

    private void computeSuggestButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeSuggestButtonActionPerformed
        // Gather modeTrajectory object state
        this.testModeExploration(false);

        nmaController.suggestCompositionChartTunnel((NMAResult) nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()), (List<String>) chainList.getSelectedValuesList(),
                (Tunnel) tunnelComboBoxModel.getSelectedItem())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                });

        //        nmaController.suggestCompositionChart((NMAResult) nmaController.getNMAResults(getSelectedStructure()).get(0), (List<String>) chainList.getSelectedValuesList(),
        //                (List<NMA>) nmaList.getSelectedValuesList(),
        //                (Tunnel) tunnelComboBoxModel.getSelectedItem())
        //                .whenComplete((r, t) -> {
        //                    // either fnished or failed, re-enable all GUI components
        //                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true));
        //                });
    }//GEN-LAST:event_computeSuggestButtonActionPerformed

    private void compositionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_compositionButtonActionPerformed
        this.testModeExploration(true);
        List<NMA> stockList = new ArrayList<>();
        for (Object o : ((DefaultListModel<NMA>) nmaListSel.getModel()).toArray()) {
            stockList.add((NMA) o);
        }
        nmaController.computeCompositionChart_2((NMAResult) nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()),
                stockList,
                (Tunnel) tunnelComboBoxModel.getSelectedItem())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                });
    }//GEN-LAST:event_compositionButtonActionPerformed

    private void combinedChartComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_combinedChartComboBoxActionPerformed
        if (combinedChartComboBoxModel.getSelectedItem() != null) {
            GenericProperty pro = (GenericProperty) combinedChartComboBoxModel.getSelectedItem();
            nmaController.setActiveCombinationChart(pro);
        }

        //        testUpdateLegendandChart();
        if (nmaController.getDataset(NMADataType.COMBINE) != null) {
            nmaController.getDataset(NMADataType.COMBINE).repaintJFreeChart();
        }
    }//GEN-LAST:event_combinedChartComboBoxActionPerformed

    private void chartComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chartComboBoxActionPerformed
        if (chartComboBoxModel.getSelectedItem() != null) {
            GenericProperty pro = (GenericProperty) chartComboBoxModel.getSelectedItem();
            nmaController.setActiveChart(pro);
        }

        //        testUpdateLegendandChart();
        if (nmaController.getDataset(NMADataType.NMA) != null) {
            nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
        }
    }//GEN-LAST:event_chartComboBoxActionPerformed

    private void spheresButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_spheresButtonActionPerformed
        this.testModeExploration(false);
        nmaController.setBoolSR(true);
        nmaController.computeLocalSpheresChart((NMAResult) nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()),
                (Tunnel) tunnelComboBoxModel.getSelectedItem(), isWholeSetRadioButton.isSelected(), isMassWeightedRadioButton.isSelected(),
                isRawModesRadioButton.isSelected(), isOnlyCalphasRadioButton.isSelected(), isNmVecNormalizedRadioButton.isSelected())
                .whenComplete((r, t) -> {
                    // either fnished or failed, re-enable all GUI components
                    if (nmaController.getDataset(NMADataType.NMA) != null) {
                        nmaController.getDataset(NMADataType.NMA).repaintJFreeChart();
                    }
                    WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                });
        refresh();
    }//GEN-LAST:event_spheresButtonActionPerformed

    private void tunnelComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tunnelComboBoxActionPerformed
        if (tunnelComboBoxModel.getSelectedItem() != null) {
            Tunnel tunnel = (Tunnel) tunnelComboBoxModel.getSelectedItem();
            if (nmaController.getActiveInitialTunnelSnapshotIdMapByTunnel().get(tunnel) == null) {
                nmaController.setActiveInitialTunnelSnapshotId(tunnel);
            }
            nmaController.setActiveTunnel(tunnel);
        }
    }//GEN-LAST:event_tunnelComboBoxActionPerformed

    private void nmaSlider2StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_nmaSlider2StateChanged
        this.modeLabel.setText(String.format("%d", this.getModeSliderValue()));
    }//GEN-LAST:event_nmaSlider2StateChanged

//    private void testUpdateLegendandChart() {
//        if (nmaController.getDataset(NMADataType.NMA) != null) {
//            XYPlot myPlot = (XYPlot) nMAPanel1.getChart().getPlot();
//            XYBlockRenderer rend = (XYBlockRenderer) myPlot.getRenderer();
//            Title t = (Title) nMAPanel1.getChart().getSubtitles().get(0);
//            String activeChart = nmaController.getActiveChart().toString();
//            ((PaintScaleLegend) t).getAxis().setLabel(activeChart);
//            double min = nmaController.getDataset(NMADataType.NMA).getPropertyValuesRange((QuantitativeProperty<IDataItem_OLD>) nmaController.getActiveChart(), false).getLowerBound();
//            double max = nmaController.getDataset(NMADataType.NMA).getPropertyValuesRange((QuantitativeProperty<IDataItem_OLD>) nmaController.getActiveChart(), false).getUpperBound();
//            ((PaintScaleLegend) t).getAxis().setRange(min, max);
//            if (nmaController.getBoolSR() && activeChart.contains("SPHERE")) {
//                myPlot.getRangeAxis().setLabel("Sphere Id#");
//            } else {
//                myPlot.getRangeAxis().setLabel("Amplitude");
//            }
//        }
//    }

    private void amplitudeSlider2StateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_amplitudeSlider2StateChanged
        this.amplitudeLabel2.setText(String.format("%.2f", this.getAmplitudeSlider2Value()));
    }//GEN-LAST:event_amplitudeSlider2StateChanged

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
        nmaController.computeCorrelations((NMAResult) nmaController.getFirstActiveNMAResultByStruct(previousStructure), (List<String>) chainList.getSelectedValuesList())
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
                            structureColorController.setColoringStrategy(nmaColoringStrategy, previousStructure);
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
                        WindowManager.getDefault().invokeWhenUIReady(() -> setGUIEnabled(true, false));
                        stp.getStructurePanel(entry.getValue()).setCloseEnabled(true);
                        refreshComboBoxes(true);
                    });
                }
            }
        }
        this.refreshGUI();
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
    private javax.swing.JLabel amplitude;
    private javax.swing.JLabel amplitudeLabel;
    private javax.swing.JLabel amplitudeLabel2;
    private javax.swing.JSlider amplitudeSlider2;
    private javax.swing.JList<String> chainList;
    private javax.swing.JButton chartButton;
    private javax.swing.JComboBox<GenericProperty> chartComboBox;
    private javax.swing.JCheckBox colorByAverageOverlapCheckBox2;
    private javax.swing.JComboBox<GenericProperty> combinedChartComboBox;
    private javax.swing.JButton compositionButton;
    private javax.swing.JButton computeSuggestButton;
    private javax.swing.JButton computeSuggestEnhanceButton;
    private javax.swing.JButton computeTrajButton;
    private javax.swing.JLabel computedForChainsjLabel;
    private javax.swing.JButton corrButton;
    private javax.swing.JToggleButton correlationStrategyButton;
    private javax.swing.JSpinner correlationsSpinner;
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
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JScrollPane jScrollPane4;
    private javax.swing.JLabel modeLabel;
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
    private javax.swing.JPanel nmaSingleChartPanel;
    private javax.swing.JSlider nmaSlider;
    private javax.swing.JSlider nmaSlider2;
    private javax.swing.JPanel nmaTrajectoryPanel;
    private javax.swing.JPanel nmaTunnelPanel;
    private javax.swing.JPanel nmaVisualizationPanel;
    private javax.swing.JButton removeModeButton;
    private javax.swing.JButton restoreColoringButton;
    private javax.swing.JSpinner secondSnapshotJSpinner;
    private javax.swing.JComboBox<GlobalSelection> selectionComboBox;
    private javax.swing.JLabel snapshotChoiceJLabel;
    private javax.swing.JComboBox<String> solutionComboBox;
    private javax.swing.JCheckBox sortByAverageOverlapCheckBox4;
    private javax.swing.JCheckBox sortCheckBox3;
    private javax.swing.JButton spheresButton;
    private javax.swing.JLabel tunnelAmplitudeLabel;
    private javax.swing.JComboBox<Tunnel> tunnelComboBox;
    private javax.swing.JLabel tunnelModeLabel;
    private javax.swing.JLabel tunnelPropertyCombinedLabel;
    private javax.swing.JLabel tunnelPropertySinglePanel;
    private javax.swing.JLabel tunnelSelectionLabel;
    private javax.swing.JRadioButton vectorfieldRadioButton;
    private javax.swing.JSpinner vertexThresholdSpinner;
    // End of variables declaration//GEN-END:variables

    private double getPreciseDoubleValue(JSpinner spinner) throws NumberFormatException {
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        BigDecimal bd = new BigDecimal(editor.getTextField().getText());

        if (Math.abs(bd.doubleValue() - (Double) spinner.getValue()) > 1e-3) {
            throw new NumberFormatException("Values doesn't correspond!");
        }

        return bd.doubleValue();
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
        if (refreshNma) {
            // get selected genericproperty
            selPropChartMapByStruct.put(getSelectedStructure(), (GenericProperty) chartComboBoxModel.getSelectedItem());
            selPropChartCombinedMapByStruct.put(getSelectedStructure(), (GenericProperty) combinedChartComboBoxModel.getSelectedItem());
            chartComboBoxModel.removeAllElements();
            combinedChartComboBoxModel.removeAllElements();
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.BOTTLENECK));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.STRUCTURE_RMSD));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.TUNNEL_RMSD));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.TUNNEL_RADIUS_SUM));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE));
            chartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.BOTTLENECK));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.STRUCTURE_RMSD));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.TUNNEL_RMSD));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.TUNNEL_RADIUS_SUM));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_OVERLAP));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_RADIUS_CHANGE));
            combinedChartComboBoxModel.addElement((GenericProperty) PropertyController_OLD.getDefault().getProperty(NMAPropertyID.SPHERE_FLUCTUATION));
            if (selPropChartMapByStruct.get(structure) != null) {
                chartComboBoxModel.setSelectedItem(selPropChartMapByStruct.get(structure));
            }
            if (selPropChartCombinedMapByStruct.get(structure) != null) {
                combinedChartComboBoxModel.setSelectedItem(selPropChartCombinedMapByStruct.get(structure));
            }
        }
        if (structure != null) {
            if (tunnelComboBoxModel.getSize() > 0) {
                if (nmaController.getActiveTunnel() != null) {
                    if (nmaController.getSelTunnelChartMapByStruct().containsKey(previousStructure)) {
                        nmaController.getSelTunnelChartMapByStruct().replace(previousStructure, (Tunnel) tunnelComboBox.getSelectedItem());
                    } else {
                        nmaController.getSelTunnelChartMapByStruct().put(previousStructure, (Tunnel) tunnelComboBox.getSelectedItem());
                    }
                }
                tunnelComboBoxModel.removeAllElements();
            }
            if (selectionComboBoxModel.getSize() > 0) {
                selectionComboBoxModel.removeAllElements();
            }
            selectionController.getActiveSelections().forEach((globalSelection) -> selectionComboBoxModel.addElement(globalSelection));

            tunnelController.getTunnelResults(structure).stream().forEach((tunnelResult) -> {
                tunnelResult.getTunnels().stream().forEach((tunnel) -> {
                    tunnelComboBoxModel.addElement(tunnel);
                });
            });
            if (nmaController.getSelTunnelChartMapByStruct().get(structure) != null) {
                ArrayList tunnelBoxItems = new ArrayList<>();
                for (int i = 0; i < tunnelComboBoxModel.getSize(); i++) {
                    tunnelBoxItems.add(tunnelComboBoxModel.getElementAt(i));
                }
                if (tunnelBoxItems.contains(nmaController.getSelTunnelChartMapByStruct().get(structure))) {
                    tunnelComboBoxModel.setSelectedItem(nmaController.getSelTunnelChartMapByStruct().get(structure));
                }
            }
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
                if (nmaListSelMapByStruct.get(nmaController.getSelectedStructure()) != null) {
                    List<Integer> alreadySelectedIndex = nmaListSelMapByStruct.get(nmaController.getSelectedStructure());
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
                            nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                            NMA value = nmaListSel.getModel().getElementAt(0);
                            if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                                nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                            }
                        } else {
                            nmaListSel.setSelectedIndex(0);
                            ArrayList<Integer> tempNmaListSel = new ArrayList();
                            tempNmaListSel.add(0);
                            nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                        }
                    }
                    setGUIEnabled(true, true);
                } else {
                    // nmaListSel.setSelectedIndex(0);
                    ArrayList<Integer> tempNmaListSel = new ArrayList();
                    tempNmaListSel.add(0);
                    nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                    nmaListSelModel.removeAllElements();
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
        previousStructure = structure;
        // currently active structure is set
        setWindowTitle(structure.getName());
        setComputationEnabled(true);

        nmaController.setVertexThreshold(getPreciseDoubleValue(vertexThresholdSpinner));
    }

    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController.getActiveStructureCount() != 1) {
            return null;
        }
        return structureController.getFirstActiveStructure();
    }

    private int getAmplitudeSliderValue() {
        return ((int) this.nmaSlider.getValue());
    }

    public int getModeSliderValue() {
        return ((int) this.nmaSlider2.getValue());
    }

    public float getAmplitudeSlider2Value() {
        return ((float) this.amplitudeSlider2.getValue());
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
        setTunnelAnalysisGUIEnabled(enabled);
        setSingleModeChartGUIEnabled(enabled);

        if (!excludeImport) {
            setComputationEnabled(enabled);
        }

        nmaComputationPanel.repaint();
    }

    public void setComputationEnabled(boolean enabled) {
        importButton.setEnabled(enabled);
        modeWizardButton.setEnabled(enabled);
    }

    private void setSingleModeChartGUIEnabled(boolean enabled) {
        computeSuggestEnhanceButton.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getActiveModeByStruct(getSelectedStructure()) != null
                && !nmaListSel.isSelectionEmpty() && nmaController.getDataset(NMADataType.NMA) != null);
        computeSuggestButton.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getDataset(NMADataType.NMA) != null);
        sortCheckBox3.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && nmaController.getDataset(NMADataType.NMA) != null);
        sortByAverageOverlapCheckBox4.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && nmaController.getDataset(NMADataType.NMA) != null);
        colorByAverageOverlapCheckBox2.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && nmaController.getDataset(NMADataType.NMA) != null);
    }

    private void setTunnelAnalysisGUIEnabled(boolean enabled) {
        tunnelComboBox.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()) != null);
        chartComboBox.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()) != null);
        combinedChartComboBox.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getFirstActiveNMAResultByStruct(getSelectedStructure()) != null);
        spheresButton.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        compositionButton.setEnabled(nmaController.getActiveTunnel() != null
                && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                && nmaController.getActiveCombinationNMACountByStruct(getSelectedStructure()) >= 2);

        amplitudeSlider2.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        nmaSlider2.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        modeLabel.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        amplitudeSlider2.setEnabled(nmaController.getActiveTunnel() != null && nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
    }

    private void setModeVisualizationGUIEnabled(boolean enabled) {
        fluctButton.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        corrButton.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        correlationStrategyButton.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null
                && nmaController.getCorrMapByStruct(getSelectedStructure()) != null);
        correlationsSpinner.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        vectorfieldRadioButton.setEnabled(nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && !nmaListSelModel.isEmpty());
    }

    private void setTrajectoryGUIEnabled(boolean enabled) {
        computeTrajButton.setEnabled(nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && !nmaListSelModel.isEmpty());
        nmaSlider.setEnabled(nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && !nmaListSelModel.isEmpty());
        chainList.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        amplitude.setEnabled(nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null
                && !nmaListSelModel.isEmpty());
    }

    private void setModeSelectionGUIEnabled(boolean enabled) {
        nmaList.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        nmaListSel.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        addModeButton.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
        removeModeButton.setEnabled(nmaController.getLatestActiveNMAResultByStruct(getSelectedStructure()) != null);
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
        modeTrajectoryTest.setTunnel((Tunnel) tunnelComboBoxModel.getSelectedItem());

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

    public ModeExploration testModeExploration(boolean isCombined) {
//        if (this.modeTrajectoryTest == null) {
        this.modeExplorationTest = new ModeExploration(isCombined);
//        }
        modeExplorationTest.setAmplitude(((float) this.getAmplitudeSlider2Value()));
        modeExplorationTest.setModeRange(this.getModeSliderValue());
        modeExplorationTest.setStructure(getSelectedStructure());
        modeExplorationTest.setTunnel((Tunnel) tunnelComboBoxModel.getSelectedItem());
        modeExplorationTest.setChains((List<String>) chainList.getSelectedValuesList());

        if (this.nmaController.getActiveModeExplorationStructSetMap().get(getSelectedStructure()) != null) {
            if (!this.nmaController.getActiveModeExplorationStructSetMap().get(getSelectedStructure()).contains(modeExplorationTest)) {
                this.nmaController.addActiveModeExplorationSet(getSelectedStructure(), modeExplorationTest);
                return modeExplorationTest;
            } else {
                return modeExplorationTest;
            }
        } else if (!modeExplorationTest.getChains().isEmpty()) {
            this.nmaController.addActiveModeExplorationSet(getSelectedStructure(), modeExplorationTest);
            return modeExplorationTest;
        }
        return null;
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
            previousStructure = e.getStructure();
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // clear last structure if needed
        if (e.getStructure() == previousStructure) {
            previousStructure = null;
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
        } else if (previousStructure != null) {
            structureDeselected(previousStructure);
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
        if (previousStructure != null) {
            // sites may not be loaded yet
            structureDeselected(previousStructure);
        }
        // Keep track of previously selected structure
        if (structures.size() == 1) {
            previousStructure = structures.get(0);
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
        for (Object o : ((DefaultListModel<NMA>) nmaListSel.getModel()).toArray()) {
            stockList.add((NMA) o);
        }
        if (nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null /*&& nmaController.getActiveCombination().getNmalist().size() > 1*/) {
            nmaListSel.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

            for (NMA nm : nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist()) {
                if (!stockList.contains(nm)) {
                    ((DefaultListModel<NMA>) nmaListSel.getModel()).addElement(nm);
                    if (!nm.isSelected()) {
                        nm.setSelected(true, true);
                    }
                }
            }
            for (NMA nm : stockList) {
                if (!nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist().contains(nm)) {
                    ((DefaultListModel<NMA>) nmaListSel.getModel()).removeElement(nm);
                    if (nm.isSelected()) {
                        nm.setSelected(false, true);
                    }
                    // Handle vectorFieldRadioButton
                    if (vectorfieldRadioButton.isSelected()) {
                        vectorfieldRadioButton.setSelected(false);
                    }
                }
            }
            nmaController.setActiveCombinationChart((GenericProperty) combinedChartComboBoxModel.getSelectedItem());
            if (nmaListSelMapByStruct.get(nmaController.getSelectedStructure()) != null) {
                List<Integer> alreadySelectedIndex = nmaListSelMapByStruct.get(nmaController.getSelectedStructure());
                nmaListSelModel.removeAllElements();
                if (nmaController.getActiveCombinationByStruct(getSelectedStructure()) != null) {
                    Set<NMA> activeModes = nmaController.getActiveCombinationByStruct(getSelectedStructure()).getNmalist();
                    for (NMA mode : activeModes) {
                        if (!nmaListSelModel.contains(mode)) {
                            nmaListSelModel.addElement(mode);
                        }
                    }
                    if (alreadySelectedIndex.size() > 0 && alreadySelectedIndex.get(0) <= nmaListSel.getModel().getSize() - 1) {
                        NMA alreadyValue = nmaListSel.getModel().getElementAt(alreadySelectedIndex.get(0));
                        NMA activeModeByStruct = nmaController.getActiveModeByStruct(nmaController.getSelectedStructure());
                        if (activeModeByStruct != null && activeModeByStruct.equals(alreadyValue)) {
                            nmaListSel.setSelectedIndices(alreadySelectedIndex.stream().mapToInt(Integer::intValue).toArray());
                            if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), alreadyValue)) {
                                nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), alreadyValue);
                            }
                        } else if (e.getNMA().getNmalist().contains(nmaController.getActiveModeByStruct(nmaController.getSelectedStructure()))) {
                            // removed mode is before activeMode
                            int newIndex = nmaListSelModel.indexOf(nmaController.getActiveModeByStruct(nmaController.getSelectedStructure()));
                            nmaListSel.setSelectedIndex(newIndex);
                            ArrayList<Integer> tempNmaListSel = new ArrayList();
                            tempNmaListSel.add(newIndex);
                            nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                        } else if (activeModeByStruct != null && !e.getNMA().getNmalist().contains(activeModeByStruct)) {
                            nmaListSel.setSelectedIndex(0);
                            ArrayList<Integer> tempNmaListSel = new ArrayList();
                            tempNmaListSel.add(0);
                            nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                        } else if (alreadyValue != null) {
                            // the mode combination is selected for the first time
                            nmaListSel.setSelectedIndices(alreadySelectedIndex.stream().mapToInt(Integer::intValue).toArray());
                            if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), alreadyValue)) {
                                nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), alreadyValue);
                            }
                        }
                    } else if (nmaListSel.getModel().getSize() > 0) {
                        nmaListSel.setSelectedIndex(0);
                        ArrayList<Integer> tempNmaListSel = new ArrayList();
                        tempNmaListSel.add(0);
                        nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                        NMA value = nmaListSel.getModel().getElementAt(0);
                        if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                            nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
                        }
                    } else {
                        nmaListSel.setSelectedIndex(0);
                        ArrayList<Integer> tempNmaListSel = new ArrayList();
                        tempNmaListSel.add(0);
                        nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                    }
                }
            } else {
                nmaListSel.setSelectedIndex(0);
                ArrayList<Integer> tempNmaListSel = new ArrayList();
                tempNmaListSel.add(0);
                nmaListSelMapByStruct.put(nmaController.getSelectedStructure(), tempNmaListSel);
                if (nmaListSel.getModel().getSize() > 0) {
                    NMA value = nmaListSel.getModel().getElementAt(0);
                    if (!nmaController.isActiveByStruct(nmaController.getSelectedStructure(), value)) {
                        nmaController.setActiveModeByStruct(nmaController.getSelectedStructure(), value);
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
            nmaController.setActiveCombinationChart((GenericProperty) combinedChartComboBoxModel.getSelectedItem());
        }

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
