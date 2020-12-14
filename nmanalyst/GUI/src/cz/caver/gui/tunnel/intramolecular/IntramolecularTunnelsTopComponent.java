package cz.caver.gui.tunnel.intramolecular;

import com.caversoft.caverapi.caver3.algorithms.NSitesConnection;
import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureActivityListener;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteSource;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.caver2.math.VectorMath;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.structure.StructureHelper;
import cz.caver.controller.devel.DebugSphereManager;
import cz.caver.controller.gizmo.Gizmo;
import cz.caver.controller.gizmo.GizmoController;
import cz.caver.controller.gizmo.GizmoEvent;
import cz.caver.controller.gizmo.GizmoEventListener;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.renderer.strategy.SquaresStrategy;
import cz.caver.renderer.util.SquaresManager;
import cz.caver.renderer.util.SquaresManager.Square;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.JTextComponent;
import javax.swing.text.NumberFormatter;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.util.Task;
import org.openide.util.TaskListener;
import org.openide.util.actions.SystemAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Top component which displays something.
 */
@SuppressWarnings("deprecation")
@ConvertAsProperties(dtd = "-//cz.caver.gui.tunnel//Intramolecular//EN", autostore = false)
//@TopComponent.Description(preferredID = "IntramolecularTunnelsTopComponent", iconBase = "resources/intramolecular.png",
//        persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 210)
//@ActionID(category = "Window", id = "cz.caver.gui.tunnel.intramolecular.IntramolecularTunnelsTopComponent")
//@ActionReference(path = "Menu/Window" /*, position = 333 */)
//@TopComponent.OpenActionRegistration(
//        displayName = "#CTL_IntramolecularTunnelsAction",
//        preferredID = "IntramolecularTunnelsTopComponent")
@Messages({
    "CTL_IntramolecularTunnelsAction=Intramolecular Tunnel Computation",
    "CTL_IntramolecularTunnelsTopComponent=Intramolecular Tunnel Computation",
    "HINT_IntramolecularTunnelsTopComponent=This is a Intramolecular tunnels window"
})
public final class IntramolecularTunnelsTopComponent extends TopComponent implements StructureListener,
        GizmoEventListener, StructureActivityListener {

    private StructureController structureController = null;
    private TunnelController tunnelController = null;
    private Caver3Params params = new Caver3Params();
    private GizmoController gizmoController;
    private SiteController siteController;
    private RenderManager renderManager;
    private Map<String, List<Vector3f>> knownSites;
    private Configuration configuration;
    private Color oldColor;

    public IntramolecularTunnelsTopComponent() {
        initComponents();
        setName(Bundle.CTL_IntramolecularTunnelsTopComponent());
        setToolTipText(Bundle.HINT_IntramolecularTunnelsTopComponent());
        putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);

        structureController = Lookup.getDefault().lookup(StructureController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        gizmoController = Lookup.getDefault().lookup(GizmoController.class);
        siteController = Lookup.getDefault().lookup(SiteController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        configuration = Lookup.getDefault().lookup(Configuration.class);
        
        renderManager.registerRenderingStrategy(StructureRenderingType.STRUCTURE_SQUARES, new SquaresStrategy());
        
        gizmoController.addListener(this);
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);

        setupSpinners();

        this.setUIState(!structureController.getStructures().isEmpty());

        bindingPanel.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getClickCount() > 1 && e.isAltDown() && e.isControlDown()) {
                    adminPanel.setVisible(!adminPanel.isVisible());
                }
            }
        });

        saveConfigurationButton.setVisible(false);
        loadConfigurationButton.setVisible(false);
        loadConfigurationFromTunnelResultButton.setVisible(false);
        dynamicTunnelComputationPanel.setVisible(false);
        dynamicTunnelLabel.setVisible(false);
        channelSettingsSeparator.setVisible(false);
        resetButton.setVisible(false);
        infoLabel.setVisible(false);

        adminPanel.setVisible(false);

        this.setMinimumSize(new Dimension(470, 0));
        this.setPreferredSize(new Dimension(530, 0));
    }

    private void updatePlanes() {
        SquaresManager squaresManager = Lookup.getDefault().lookup(SquaresManager.class);
        squaresManager.removeSquareList(getSelectedStructure());

        List<Square> squares = new ArrayList<>();

        List<Site> sites = getSelectedSites();
        for (int i = 0; i < sites.size() - 1; i++) {
            Site site = sites.get(i);
            Vector3f normal = VectorMath.minus(sites.get(i + 1).getPosition(), sites.get(i).getPosition());
            normal.normalize();

            squares.add(new Square(site.getPosition(), normal, new Vector3f(0f, 0f, 0.9f), 0.5f, 30f));
            site = sites.get(i + 1);
            squares.add(new Square(site.getPosition(), normal, new Vector3f(0f, 0f, 0.9f), 0.5f, 30f));
        }

        squaresManager.addSquareList(getSelectedStructure(), squares);
    }

    private void setInfoLabel(TunnelResult tr) {
        String lbl = "";

        // number of relevenat atoms
        for (Tunnel t : tr.getTunnels()) {
            for (TunnelSnapshot ts : t.getTunnelSnapshots()) {
                if (ts.getSphereCount() > 200) {
                    lbl += ts.getSphereCount() + ", ";
                }
            }
        }

        this.infoLabel.setText(lbl);
    }

    private void setWindowTitle(final String title) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (title == null) {
                    setName(cz.caver.gui.tunnel.intramolecular.Bundle.CTL_IntramolecularTunnelsTopComponent());
                } else {
                    setName(cz.caver.gui.tunnel.intramolecular.Bundle.CTL_IntramolecularTunnelsTopComponent() + " (" + title + ")");
                }
            }
        });
    }

    private void createKnownSites() {

//        // for testing purposes only
//        knownSites = new HashMap<>();
//        knownSites.put("1cqw", new ArrayList<Vector3f>());
//        knownSites.get("1cqw").add(new Vector3f(10, 90, 30));
//        knownSites.get("1cqw").add(new Vector3f(20, 80, 20));
//
//        knownSites.put("1ecc", new ArrayList<Vector3f>());
//        knownSites.get("1ecc").add(new Vector3f(86.7f, 7.5f, 104.7f));
//        knownSites.get("1ecc").add(new Vector3f(92f, 24.6f, 66.4f));
//
//        knownSites.put("1nvm", new ArrayList<Vector3f>());
//        //knownSites.get("1nvm").add(new Vector3f(56.778f, -9.3f, -61.6f));
//        knownSites.get("1nvm").add(new Vector3f(66.306f, 30.994f, 10.506f));
//        knownSites.get("1nvm").add(new Vector3f(57.201f, 15.856f, -7.119f));
//        knownSites.get("1nvm").add(new Vector3f(59.8f, 8.5f, -35.2f));
//
//        knownSites.put("1bks", new ArrayList<Vector3f>());
//        knownSites.get("1bks").add(new Vector3f(50.871f, 16.98f, 5.668f));
//        knownSites.get("1bks").add(new Vector3f(85.509f, 11.981f, 9.595f));
//
//        knownSites.put("1aon", new ArrayList<Vector3f>());
//        knownSites.get("1aon").add(new Vector3f(103.9f, -16.5f, -14.33f));
//        knownSites.get("1aon").add(new Vector3f(66.3f, -4.6f, -10));
//        knownSites.get("1aon").add(new Vector3f(43.2f, -27f, -11));
//        knownSites.get("1aon").add(new Vector3f(35.6f, -75.8f, -9.9f));
//        knownSites.get("1aon").add(new Vector3f(69.7f, -97.2f, -16.97f));
//
//        knownSites.put("1oao", new ArrayList<Vector3f>());
////        knownSites.get("1oao").add(new Vector3f(130.755f, 31.802f, 105.583f));
////        knownSites.get("1oao").add(new Vector3f(143.465f, 46.434f, 89.027f));
////        knownSites.get("1oao").add(new Vector3f(145.989f, 52.288f, 60.073f));
////        knownSites.get("1oao").add(new Vector3f(149.156f, 58.025f, 31.471f));
////        knownSites.get("1oao").add(new Vector3f(149.588f, 70.895f, 8.094f));
//        knownSites.get("1oao").add(new Vector3f(160.576f, 65.288f, 64.273f));
//        knownSites.get("1oao").add(new Vector3f(150.226f, 61.894f, 0.969f));
//
//        knownSites.put("2bg9", new ArrayList<Vector3f>());
//        knownSites.get("2bg9").add(new Vector3f(62f, 61f, 28f));
//        knownSites.get("2bg9").add(new Vector3f(62f, 61f, 152f));
    }

    @Override
    protected void componentOpened() {
        super.componentOpened();
        SystemAction.get(IntramolecularTunnelsToggleAction.class).setBooleanState(true);

        this.createKnownSites();
    }

    private void initNumberSpinner(JSpinner spinner, double min, double max, double value) {
        SpinnerNumberModel numModel = new SpinnerNumberModel(value, min, max, 0.1);
        spinner.setModel(numModel);
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.###########"));
        enableImmediateValidation(spinner);
    }

    private void setupSpinners() {
//        JSpinner.NumberEditor xEditor = new JSpinner.NumberEditor(xCoordSpinner, "0.000");
//        DecimalFormat xFormat = xEditor.getFormat();
//        xFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
//        xCoordSpinner.setEditor(xEditor);
//        ((JSpinner.DefaultEditor) xCoordSpinner.getEditor()).getTextField().setText("0.000");
//        enableImmediateValidation(xCoordSpinner);
//
//        JSpinner.NumberEditor yEditor = new JSpinner.NumberEditor(yCoordSpinner, "0.000");
//        DecimalFormat yFormat = yEditor.getFormat();
//        yFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
//        yCoordSpinner.setEditor(yEditor);
//        ((JSpinner.DefaultEditor) yCoordSpinner.getEditor()).getTextField().setText("0.000");
//        enableImmediateValidation(yCoordSpinner);
//
//        JSpinner.NumberEditor zEditor = new JSpinner.NumberEditor(zCoordSpinner, "0.000");
//        DecimalFormat zFormat = zEditor.getFormat();
//        zFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
//        zCoordSpinner.setEditor(zEditor);
//        ((JSpinner.DefaultEditor) zCoordSpinner.getEditor()).getTextField().setText("0.000");
//        enableImmediateValidation(zCoordSpinner);

        initNumberSpinner(minProbeRadiusSpinner, 0.0, 10.0, 0.7); //);
        initNumberSpinner(clusteringThresholdSpinner, 0.0, 10.0, params.getClusteringThreshold());
        initNumberSpinner(shellDepthSpinner, 0.0, 10.0, 2f); // params.getShellDepth());
        initNumberSpinner(shellRadiusSpinner, 0.0, 10.0, 5f); //params.getShellRadius());
        initNumberSpinner(maxDistanceSpinner, 0.0, 10.0, params.getMaxDistance());
        initNumberSpinner(desiredRadiusSpinner, 0.0, 10.0, params.getDesiredRadius());

        //this.approximationNumberCombo.setSelectedItem(Integer.toString(params.getApproximationNumber()));
        this.approximationNumberCombo.setSelectedItem(Integer.toString(1));

        //enableImmediateValidation(approximationNumberCombo);
//        addFocusListener(xCoordSpinner);
//        addFocusListener(yCoordSpinner);
//        addFocusListener(zCoordSpinner);
        //   addFocusListener(dynamicFromFrameSpinner);
        //   addFocusListener(dynamicToFrameSpinner);
        //addFocusListener(approximationNumberCombo);
        addFocusListener(maxDistanceSpinner);
        addFocusListener(desiredRadiusSpinner);
        addFocusListener(minProbeRadiusSpinner);
        addFocusListener(clusteringThresholdSpinner);
        addFocusListener(shellDepthSpinner);
        addFocusListener(shellRadiusSpinner);
    }

    /**
     * Adds focus listener selecting all text on focus gain to given spinner.
     *
     * @param spinner
     */
    private void addFocusListener(final JSpinner spinner) {
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                // a trick I found on JavaRanch.com, without this, some components don't honor selectAll
                JTextComponent component = (JTextComponent) ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField();
                component.setText(component.getText());
                component.selectAll();
            }
        });
    }

    public void enableImmediateValidation(JSpinner spinner) {
        JSpinner.NumberEditor editor = (JSpinner.NumberEditor) spinner.getEditor();
        NumberFormatter formatter = (NumberFormatter) editor.getTextField().getFormatter();
        formatter.setCommitsOnValidEdit(true);
    }

    @Override
    protected void componentClosed() {
        super.componentClosed();
        SystemAction.get(IntramolecularTunnelsToggleAction.class).setBooleanState(false);
    }

    private Double getPreciseDoubleValue(JSpinner spinner) throws NumberFormatException {
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        BigDecimal bd = new BigDecimal(editor.getTextField().getText());

        if (Math.abs(bd.doubleValue() - (Double) spinner.getValue()) > 1e-3) {
            throw new NumberFormatException("Values doesn't correspond!");
        }
        return bd.doubleValue();
    }

    private boolean updateSettings() {
        try {
            //params.setStartFrame(getStartFrame());
            //params.setEndFrame(getEndFrame());
            params.setApproximationNumber(Integer.valueOf((String) approximationNumberCombo.getSelectedItem()));
            params.setClusteringThreshold(getPreciseDoubleValue(clusteringThresholdSpinner));
            params.setDesiredRadius(getPreciseDoubleValue(desiredRadiusSpinner));
            params.setMaxDistance(getPreciseDoubleValue(maxDistanceSpinner));
            params.setMinProbeRadius(getPreciseDoubleValue(minProbeRadiusSpinner));
            params.setShellDepth(getPreciseDoubleValue(shellDepthSpinner));
            params.setShellRadius(getPreciseDoubleValue(shellRadiusSpinner));
            params.setSparsity((Integer) dynamicSparsityParameterSpinner.getValue());

//            Site bs = siteController.getCurrentSite();
//            if (bs != null) {
//                bs.setPosition(this.getAbsolutePosition());
//                this.params.setBindingSite(bs);
//            }
            params.setIncludedResidueTypes(computationIncludedItemsPanel.getIncludedResidueTypes());
            params.setExcludedResidueTypes(computationIncludedItemsPanel.getExcludedResidueTypes());
            params.setExcludedResidues(computationIncludedItemsPanel.getExcludedResidues());
            params.setExcludedAtoms(computationIncludedItemsPanel.getExcludedAtoms());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(null, "Some computation parameters are invalid!", "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        return true;
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The content of
     * this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        intramolecularTunnelsComputationScrollPane = new javax.swing.JScrollPane();
        intramolecularTunnelsComputationPanel = new javax.swing.JPanel();
        startingPointOptimizationPanel = new javax.swing.JPanel();
        maxDistanceLabel = new javax.swing.JLabel();
        maxDistanceSpinner = new javax.swing.JSpinner();
        desiredRadiusLabel = new javax.swing.JLabel();
        desiredRadiusSpinner = new javax.swing.JSpinner();
        channelSettingsPanel = new javax.swing.JPanel();
        channelSettingsSeparator = new javax.swing.JSeparator();
        dynamicTunnelLabel = new javax.swing.JLabel();
        caverComputationSettings = new javax.swing.JPanel();
        approximationNumberLabel = new javax.swing.JLabel();
        minProbeRadiusLabel = new javax.swing.JLabel();
        minProbeRadiusSpinner = new javax.swing.JSpinner();
        clusteringThresholdSpinner = new javax.swing.JSpinner();
        clusteringThresholdLabel = new javax.swing.JLabel();
        shellDepthLabel = new javax.swing.JLabel();
        shellDepthSpinner = new javax.swing.JSpinner();
        shellRadiusLabel = new javax.swing.JLabel();
        shellRadiusSpinner = new javax.swing.JSpinner();
        approximationNumberCombo = new javax.swing.JComboBox<>();
        dynamicTunnelComputationPanel = new javax.swing.JPanel();
        dynamicFromFrameLabel = new javax.swing.JLabel();
        dynamicFromFrameSpinner = new javax.swing.JSpinner();
        dynamicToFrameLabel = new javax.swing.JLabel();
        dynamicToFrameSpinner = new javax.swing.JSpinner();
        dynamicSparseParameterLabel = new javax.swing.JLabel();
        dynamicSparsityParameterSpinner = new javax.swing.JSpinner();
        connectWithSolventCheckbox = new javax.swing.JCheckBox();
        computationIncludedItemsPanel = new cz.caver.gui.controls.ComputationIncludedItemsPanel();
        loadConfigurationFromTunnelResultButton = new javax.swing.JButton();
        loadConfigurationButton = new javax.swing.JButton();
        saveConfigurationButton = new javax.swing.JButton();
        computeTunnelsButton = new javax.swing.JButton();
        adminPanel = new javax.swing.JPanel();
        generateConstrainedSetCheckbox = new javax.swing.JCheckBox();
        generatePartialTunnelsCheckbox = new javax.swing.JCheckBox();
        jLabel1 = new javax.swing.JLabel();
        jSpinner1 = new javax.swing.JSpinner();
        generateAllTunnelsCheckbox = new javax.swing.JCheckBox();
        computeTunnelsCheckbox = new javax.swing.JCheckBox();
        omitOtherChainsCheckbox = new javax.swing.JCheckBox();
        infoLabel = new javax.swing.JLabel();
        showPlanesCheckbox = new javax.swing.JCheckBox();
        resetButton = new javax.swing.JButton();
        bindingPanel = new javax.swing.JPanel();
        jScrollPane3 = new javax.swing.JScrollPane();
        bindingSitesP = new javax.swing.JPanel();
        addSiteButton = new javax.swing.JButton();
        showSitesCheckbox = new javax.swing.JCheckBox();
        showGizmosCheckbox = new javax.swing.JCheckBox();

        startingPointOptimizationPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.startingPointOptimizationPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(maxDistanceLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.maxDistanceLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(desiredRadiusLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.desiredRadiusLabel.text")); // NOI18N
        desiredRadiusLabel.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.desiredRadiusLabel.toolTipText")); // NOI18N

        javax.swing.GroupLayout startingPointOptimizationPanelLayout = new javax.swing.GroupLayout(startingPointOptimizationPanel);
        startingPointOptimizationPanel.setLayout(startingPointOptimizationPanelLayout);
        startingPointOptimizationPanelLayout.setHorizontalGroup(
            startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointOptimizationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(maxDistanceLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(maxDistanceSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 46, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(desiredRadiusLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 96, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(desiredRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 44, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        startingPointOptimizationPanelLayout.setVerticalGroup(
            startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointOptimizationPanelLayout.createSequentialGroup()
                .addGroup(startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(startingPointOptimizationPanelLayout.createSequentialGroup()
                        .addGroup(startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(desiredRadiusLabel)
                            .addComponent(desiredRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(maxDistanceLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(startingPointOptimizationPanelLayout.createSequentialGroup()
                        .addGap(3, 3, 3)
                        .addComponent(maxDistanceSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)))
                .addGap(1, 1, 1))
        );

        channelSettingsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.channelSettingsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(dynamicTunnelLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.dynamicTunnelLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(approximationNumberLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.approximationNumberLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(minProbeRadiusLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.minProbeRadiusLabel.text")); // NOI18N

        minProbeRadiusSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                minProbeRadiusSpinnerminProbeRadiusChanged(evt);
            }
        });

        clusteringThresholdSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                clusteringThresholdSpinnerclusteringThresholdChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(clusteringThresholdLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.clusteringThresholdLabel.text_1")); // NOI18N
        clusteringThresholdLabel.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.clusteringThresholdLabel.toolTipText_1")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(shellDepthLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.shellDepthLabel.text_1")); // NOI18N

        shellDepthSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                shellDepthSpinnershellDepthChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(shellRadiusLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.shellRadiusLabel.text_1")); // NOI18N
        shellRadiusLabel.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.shellRadiusLabel.toolTipText")); // NOI18N

        shellRadiusSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                shellRadiusSpinnershellRadiusChanged(evt);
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
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addGroup(caverComputationSettingsLayout.createSequentialGroup()
                        .addComponent(approximationNumberLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(approximationNumberCombo, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(caverComputationSettingsLayout.createSequentialGroup()
                        .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(minProbeRadiusLabel)
                            .addComponent(shellDepthLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 86, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(2, 2, 2)
                        .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(shellDepthSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(minProbeRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 47, javax.swing.GroupLayout.PREFERRED_SIZE))))
                .addGap(18, 18, 18)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(clusteringThresholdLabel)
                    .addComponent(shellRadiusLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(shellRadiusSpinner)
                    .addComponent(clusteringThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 53, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        caverComputationSettingsLayout.setVerticalGroup(
            caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(caverComputationSettingsLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(approximationNumberLabel)
                    .addComponent(approximationNumberCombo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(clusteringThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(clusteringThresholdLabel)
                    .addComponent(minProbeRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(minProbeRadiusLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(shellDepthLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 20, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(shellDepthSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(shellRadiusLabel)
                    .addComponent(shellRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addContainerGap())
        );

        org.openide.awt.Mnemonics.setLocalizedText(dynamicFromFrameLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.dynamicFromFrameLabel.text_1")); // NOI18N

        dynamicFromFrameSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));

        org.openide.awt.Mnemonics.setLocalizedText(dynamicToFrameLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.dynamicToFrameLabel.text_1")); // NOI18N

        dynamicToFrameSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));

        org.openide.awt.Mnemonics.setLocalizedText(dynamicSparseParameterLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.dynamicSparseParameterLabel.text")); // NOI18N
        dynamicSparseParameterLabel.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        dynamicSparseParameterLabel.setVerticalTextPosition(javax.swing.SwingConstants.TOP);

        dynamicSparsityParameterSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));

        javax.swing.GroupLayout dynamicTunnelComputationPanelLayout = new javax.swing.GroupLayout(dynamicTunnelComputationPanel);
        dynamicTunnelComputationPanel.setLayout(dynamicTunnelComputationPanelLayout);
        dynamicTunnelComputationPanelLayout.setHorizontalGroup(
            dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(dynamicTunnelComputationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(dynamicSparseParameterLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(dynamicFromFrameLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(dynamicSparsityParameterSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 63, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(dynamicFromFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 63, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(dynamicToFrameLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(dynamicToFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 61, javax.swing.GroupLayout.PREFERRED_SIZE))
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

        org.openide.awt.Mnemonics.setLocalizedText(connectWithSolventCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.connectWithSolventCheckbox.text")); // NOI18N
        connectWithSolventCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.connectWithSolventCheckbox.toolTipText")); // NOI18N
        connectWithSolventCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                connectWithSolventCheckboxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout channelSettingsPanelLayout = new javax.swing.GroupLayout(channelSettingsPanel);
        channelSettingsPanel.setLayout(channelSettingsPanelLayout);
        channelSettingsPanelLayout.setHorizontalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, channelSettingsPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(computationIncludedItemsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(caverComputationSettings, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(channelSettingsSeparator, javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(javax.swing.GroupLayout.Alignment.LEADING, channelSettingsPanelLayout.createSequentialGroup()
                        .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(dynamicTunnelComputationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(dynamicTunnelLabel)
                            .addComponent(connectWithSolventCheckbox))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addGap(9, 9, 9))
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
                .addComponent(caverComputationSettings, javax.swing.GroupLayout.PREFERRED_SIZE, 79, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(connectWithSolventCheckbox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addComponent(computationIncludedItemsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );

        loadConfigurationFromTunnelResultButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/copy.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(loadConfigurationFromTunnelResultButton, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.loadConfigurationFromTunnelResultButton.text")); // NOI18N
        loadConfigurationFromTunnelResultButton.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.loadConfigurationFromTunnelResultButton.toolTipText")); // NOI18N
        loadConfigurationFromTunnelResultButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                loadConfigurationFromTunnelResultButtonActionPerformed(evt);
            }
        });

        loadConfigurationButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/structure_open.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(loadConfigurationButton, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.loadConfigurationButton.text")); // NOI18N
        loadConfigurationButton.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.loadConfigurationButton.toolTipText")); // NOI18N
        loadConfigurationButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                loadConfigurationButtonActionPerformed(evt);
            }
        });

        saveConfigurationButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/save.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(saveConfigurationButton, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.saveConfigurationButton.text")); // NOI18N
        saveConfigurationButton.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.saveConfigurationButton.toolTipText")); // NOI18N
        saveConfigurationButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveConfigurationButtonActionPerformed(evt);
            }
        });

        computeTunnelsButton.setBackground(Color.CAVER_ORANGE);
        computeTunnelsButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(computeTunnelsButton, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.computeTunnelsButton.text_1")); // NOI18N
        computeTunnelsButton.setFocusable(false);
        computeTunnelsButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                computeTunnelsButtonMouseEntered(evt);
            }
        });
        computeTunnelsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTunnelsButtonActionPerformed(evt);
            }
        });

        adminPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.adminPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(generateConstrainedSetCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.generateConstrainedSetCheckbox.text")); // NOI18N
        generateConstrainedSetCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.generateConstrainedSetCheckbox.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(generatePartialTunnelsCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.generatePartialTunnelsCheckbox.text")); // NOI18N
        generatePartialTunnelsCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.generatePartialTunnelsCheckbox.toolTipText")); // NOI18N
        generatePartialTunnelsCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                generatePartialTunnelsCheckboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.jLabel1.text")); // NOI18N

        jSpinner1.setModel(new javax.swing.SpinnerNumberModel(1, 1, 50, 1));

        org.openide.awt.Mnemonics.setLocalizedText(generateAllTunnelsCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.generateAllTunnelsCheckbox.text")); // NOI18N
        generateAllTunnelsCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.generateAllTunnelsCheckbox.toolTipText")); // NOI18N
        generateAllTunnelsCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                generateAllTunnelsCheckboxActionPerformed(evt);
            }
        });

        computeTunnelsCheckbox.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(computeTunnelsCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.computeTunnelsCheckbox.text")); // NOI18N
        computeTunnelsCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.computeTunnelsCheckbox.toolTipText")); // NOI18N
        computeTunnelsCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeTunnelsCheckboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(omitOtherChainsCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.omitOtherChainsCheckbox.text")); // NOI18N
        omitOtherChainsCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.omitOtherChainsCheckbox.toolTipText")); // NOI18N
        omitOtherChainsCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                omitOtherChainsCheckboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(infoLabel, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.infoLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(showPlanesCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.showPlanesCheckbox.text")); // NOI18N
        showPlanesCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.showPlanesCheckbox.toolTipText")); // NOI18N
        showPlanesCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showPlanesCheckboxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout adminPanelLayout = new javax.swing.GroupLayout(adminPanel);
        adminPanel.setLayout(adminPanelLayout);
        adminPanelLayout.setHorizontalGroup(
            adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(adminPanelLayout.createSequentialGroup()
                .addGap(3, 3, 3)
                .addGroup(adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(infoLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(adminPanelLayout.createSequentialGroup()
                        .addGroup(adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(adminPanelLayout.createSequentialGroup()
                                .addGroup(adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(generateConstrainedSetCheckbox)
                                    .addComponent(computeTunnelsCheckbox)
                                    .addComponent(generatePartialTunnelsCheckbox))
                                .addGap(0, 0, 0)
                                .addGroup(adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, adminPanelLayout.createSequentialGroup()
                                        .addComponent(jLabel1)
                                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                        .addComponent(jSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, 60, javax.swing.GroupLayout.PREFERRED_SIZE))
                                    .addComponent(showPlanesCheckbox, javax.swing.GroupLayout.Alignment.TRAILING)))
                            .addComponent(generateAllTunnelsCheckbox)
                            .addComponent(omitOtherChainsCheckbox))
                        .addContainerGap())))
        );
        adminPanelLayout.setVerticalGroup(
            adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(adminPanelLayout.createSequentialGroup()
                .addGroup(adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(adminPanelLayout.createSequentialGroup()
                        .addComponent(computeTunnelsCheckbox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(generateConstrainedSetCheckbox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(generatePartialTunnelsCheckbox)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(generateAllTunnelsCheckbox))
                    .addGroup(adminPanelLayout.createSequentialGroup()
                        .addGroup(adminPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                            .addComponent(jLabel1)
                            .addComponent(jSpinner1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(showPlanesCheckbox)
                        .addGap(46, 46, 46)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(omitOtherChainsCheckbox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(infoLabel)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        org.openide.awt.Mnemonics.setLocalizedText(resetButton, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.resetButton.text")); // NOI18N
        resetButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetButtonActionPerformed(evt);
            }
        });

        bindingPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(null, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.bindingPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11))); // NOI18N

        bindingSitesP.setLayout(new javax.swing.BoxLayout(bindingSitesP, javax.swing.BoxLayout.PAGE_AXIS));
        jScrollPane3.setViewportView(bindingSitesP);

        org.openide.awt.Mnemonics.setLocalizedText(addSiteButton, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.addSiteButton.text")); // NOI18N
        addSiteButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addSiteButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(showSitesCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.showSitesCheckbox.text")); // NOI18N
        showSitesCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.showSitesCheckbox.toolTipText")); // NOI18N
        showSitesCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showSitesCheckboxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(showGizmosCheckbox, org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.showGizmosCheckbox.text")); // NOI18N
        showGizmosCheckbox.setToolTipText(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.showGizmosCheckbox.toolTipText")); // NOI18N
        showGizmosCheckbox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showGizmosCheckboxActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout bindingPanelLayout = new javax.swing.GroupLayout(bindingPanel);
        bindingPanel.setLayout(bindingPanelLayout);
        bindingPanelLayout.setHorizontalGroup(
            bindingPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane3)
            .addGroup(bindingPanelLayout.createSequentialGroup()
                .addComponent(addSiteButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(showSitesCheckbox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(showGizmosCheckbox)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        bindingPanelLayout.setVerticalGroup(
            bindingPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, bindingPanelLayout.createSequentialGroup()
                .addComponent(jScrollPane3, javax.swing.GroupLayout.DEFAULT_SIZE, 97, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(bindingPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(addSiteButton)
                    .addComponent(showSitesCheckbox)
                    .addComponent(showGizmosCheckbox)))
        );

        javax.swing.GroupLayout intramolecularTunnelsComputationPanelLayout = new javax.swing.GroupLayout(intramolecularTunnelsComputationPanel);
        intramolecularTunnelsComputationPanel.setLayout(intramolecularTunnelsComputationPanelLayout);
        intramolecularTunnelsComputationPanelLayout.setHorizontalGroup(
            intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                        .addComponent(computeTunnelsButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(saveConfigurationButton, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(2, 2, 2)
                        .addComponent(loadConfigurationButton, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(2, 2, 2)
                        .addComponent(loadConfigurationFromTunnelResultButton, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(resetButton)
                        .addContainerGap())
                    .addGroup(intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                        .addGroup(intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(channelSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(startingPointOptimizationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(bindingPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(adminPanel, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addGap(5, 5, 5))))
        );
        intramolecularTunnelsComputationPanelLayout.setVerticalGroup(
            intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addComponent(bindingPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(startingPointOptimizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(channelSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(adminPanel, javax.swing.GroupLayout.PREFERRED_SIZE, 160, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGroup(intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                            .addGroup(intramolecularTunnelsComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                .addComponent(saveConfigurationButton, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(loadConfigurationFromTunnelResultButton, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addComponent(loadConfigurationButton, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE))
                            .addGap(8, 8, 8))
                        .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                            .addComponent(computeTunnelsButton)
                            .addContainerGap()))
                    .addGroup(intramolecularTunnelsComputationPanelLayout.createSequentialGroup()
                        .addComponent(resetButton)
                        .addGap(13, 13, 13))))
        );

        bindingPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(IntramolecularTunnelsTopComponent.class, "IntramolecularTunnelsTopComponent.bindingPanel.AccessibleContext.accessibleName")); // NOI18N

        intramolecularTunnelsComputationScrollPane.setViewportView(intramolecularTunnelsComputationPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(intramolecularTunnelsComputationScrollPane)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(intramolecularTunnelsComputationScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 857, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void computeTunnelsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeTunnelsButtonActionPerformed
        // checks if any residues are included into channel computation
        if (tunnelController.getIncludedResidueTypes().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Could not perform tunnel detection! No residues included into the computation.");
            return;
        }

        if (!updateSettings()) {
            return;
        }

        final NSitesConnection conn = new NSitesConnection(this.getSelectedStructure());
        conn.setGenerateConstrainedSet(this.generateConstrainedSetCheckbox.isSelected());
        conn.setGeneratePartialTunnels(this.generatePartialTunnelsCheckbox.isSelected());
        conn.setGenerateAllTunnels(this.generateAllTunnelsCheckbox.isSelected());
        conn.setComputeTunnels(this.computeTunnelsCheckbox.isSelected());
        conn.setLeaveNTunnels((int) this.jSpinner1.getValue());
        conn.setOmitOtherChains(this.omitOtherChainsCheckbox.isSelected());
        conn.setConnectWithSolvent(this.connectWithSolventCheckbox.isSelected());

        // progress handle for the file opening task is created
        final ProgressHandle ph = ProgressHandleFactory.createHandle("");

        Set<String> includedResidueTypes = computationIncludedItemsPanel.getIncludedResidueTypes();
        final TunnelResult tr = new TunnelResult(tunnelController.generateTunnelResultId(), this.getSelectedSites().get(0), includedResidueTypes);

        params.setIncludedResidueTypes(new HashSet<String>());
        params.getIncludedResidueTypes().addAll(includedResidueTypes);
        params.setStartFrame(1);
        params.setEndFrame(1);
        params.setReloadResults(false);

        final List<Site> pois = this.getSelectedSites();
        final List<Color> colors = this.getSelectedColors();

        RequestProcessor rp = new RequestProcessor("interruptible tasks", 1, true);
        RequestProcessor.Task task;

        setUIState(false);

        // runnable class representing the task is created
        Runnable r = new Runnable() {
            @Override
            public void run() {
                ph.start();
                ph.setDisplayName("Computing intramolecular tunnels ...");
                try {
                    conn.computeConnection(pois, colors, params, tr);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        };

        task = rp.create(r);
        task.addTaskListener(new TaskListener() {
            @Override
            public void taskFinished(Task task) {
                WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
                    @Override
                    public void run() {
                        setInfoLabel(tr);
                        if (tr.getTunnelCount() > 0) {
                            tunnelController.addTunnelResult(getSelectedStructure(), tr, params);
                        } else {
                            NotifyDescriptor d = new NotifyDescriptor.Message("No tunnel was found! Try different settings.", NotifyDescriptor.INFORMATION_MESSAGE);
                            DialogDisplayer.getDefault().notify(d);
                        }
                        setUIState(true);
                    }
                });
                //StatusDisplayer.getDefault().setStatusText("Structure file loading finished.");
                ph.finish();
            }
        });

        // start the task
        task.schedule(0);
    }//GEN-LAST:event_computeTunnelsButtonActionPerformed

    /**
     *
     */
    public void updateSitesVisualization() {
        this.showSites(this.showSitesCheckbox.isSelected());
    }

    /**
     *
     */
    public void refresh() {
        Structure structure = getSelectedStructure();

        if (structure != null) {
            this.showSites(this.showSitesCheckbox.isSelected());

            for (Component c : this.bindingSitesP.getComponents()) {
                if (c instanceof SelectedSitePanel) {
                    Gizmo gizmo = ((SelectedSitePanel) c).getGizmo();
                    gizmo.setActive(this.showGizmosCheckbox.isSelected());
                    gizmo.setVisible(this.showGizmosCheckbox.isSelected());
                }
            }

            setWindowTitle(getSelectedStructure() != null ? getSelectedStructure().toString() : null);

            this.renderManager.invalidateAll();
            setUIState(true);
            setWindowTitle(structure.toString());
        } else {
            setUIState(false);
            setWindowTitle(null);
        }

        RenderingRefresher.requestRefresh();
    }

    /**
     *
     * @param state
     */
    private void showSites(boolean state) {
        DebugSphereManager dsm = Lookup.getDefault().lookup(DebugSphereManager.class);
        
        Structure structure = this.getSelectedStructure();
        if (structure == null) {
            return;
        }

        if (state) {
            List<Vector4f> positions = new ArrayList<>();
            List<Color> colors = new ArrayList<>();

            for (int i = 0; i < this.getSelectedSites().size(); i++) {
                Site site = this.getSelectedSites().get(i);

                positions.add(VectorMath.toVector4f(site.getPosition(), 1.0f));
                colors.add(this.getSelectedSitesColors().get(i));
            }

            dsm.setSpheres(structure, positions);
            dsm.setSphereColors(structure, colors);
        } else {
            dsm.clearSpheres(structure);
            dsm.clearSphereColors(structure);
        }

        RenderingRefresher.requestRefresh();
    }

    private void computeTunnelsButtonMouseEntered(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_computeTunnelsButtonMouseEntered
    }//GEN-LAST:event_computeTunnelsButtonMouseEntered

    private void saveConfigurationButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveConfigurationButtonActionPerformed
        if (this.updateSettings()) {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
            fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("Text files (.txt)", "txt"));
            int result = fileChooser.showDialog(null, "Select File");
            if (result == JFileChooser.APPROVE_OPTION) {
                try {
                    File selectedFile = fileChooser.getSelectedFile();
                    if (!selectedFile.getName().contains(".txt")) {
                        selectedFile = new File(selectedFile.getAbsolutePath() + ".txt");
                    }

                    if (FileUtilities.rewriteFileConfirm(selectedFile)) {
                        Caver3CalculationSettingsBuilder.write(selectedFile, this.params);
                    }
                } catch (FileNotFoundException ex) {
                    Exceptions.printStackTrace(ex);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }//GEN-LAST:event_saveConfigurationButtonActionPerformed

    private void removeKnownSites(Structure struct) {
        //siteController.removeSites(struct);

        for (int i = this.bindingSitesP.getComponentCount() - 1; i >= 0; i--) {
            Component c = this.bindingSitesP.getComponent(i);
            if (!(c instanceof SelectedSitePanel)) {
                continue;
            }

            this.bindingSitesP.remove(c);
        }

        gizmoController.removeAllGizmos(struct);
        bindingPanel.repaint();
    }

    private void addKnownSites(Structure struct) {
        if (struct == null || knownSites == null) {
            return;
        }

        if (knownSites.containsKey(struct.getName().toLowerCase())) {
            for (Vector3f p : knownSites.get(struct.getName().toLowerCase())) {
                Site site = new Site(/*siteController.generateSiteId(struct), */struct, SiteSource.CUSTOM);
                site.setPosition(new Vector3f(p));
                siteController.addSite(struct, site);
                this.addBindingSitePanel(struct, site);
            }
        }
    }

    private void loadConfigurationButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_loadConfigurationButtonActionPerformed
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        int result = fileChooser.showDialog(null, "Select File");
        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFile = fileChooser.getSelectedFile();

            //makes sure files can be processed before proceeding
            if (selectedFile.exists() && selectedFile.canRead()) {
                try {
                    Caver3.loadConfig(selectedFile);
                } catch (FileNotFoundException ex) {
                    Exceptions.printStackTrace(ex);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }//GEN-LAST:event_loadConfigurationButtonActionPerformed

    private void loadConfigurationFromTunnelResultButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_loadConfigurationFromTunnelResultButtonActionPerformed

        StructureTopComponent tc = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);

        if (tc == null) {
            return;
        }

        Collection<StructurePanel> panels = tc.getStructurePanels();
        List<TunnelResult> availableResults = new ArrayList<>();

        for (StructurePanel panel : panels) {
            availableResults.addAll(panel.getTunnelResults());
        }

        if (availableResults.isEmpty()) {
            NotifyDescriptor d = new NotifyDescriptor.Message("No results from a previous computation available! Please, run the tunnel computation first.", NotifyDescriptor.INFORMATION_MESSAGE);
            DialogDisplayer.getDefault().notify(d);
            return;
        }

        JList<TunnelResult> resultsL = new JList<>(availableResults.toArray(new TunnelResult[0]));
        resultsL.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        if (JOptionPane.showConfirmDialog(null, resultsL, "Select a previously computed settings", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            TunnelResult selectedResult = resultsL.getSelectedValue();

            if (selectedResult != null && !selectedResult.getCaver3SettingsData().isEmpty()) {
                Caver3.saveConfig(selectedResult.getCaver3SettingsData());
            }
        }
    }//GEN-LAST:event_loadConfigurationFromTunnelResultButtonActionPerformed

    private void approximationNumberComboActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_approximationNumberComboActionPerformed
        // nothing
    }//GEN-LAST:event_approximationNumberComboActionPerformed

    private void shellRadiusSpinnershellRadiusChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_shellRadiusSpinnershellRadiusChanged
        // nothing
    }//GEN-LAST:event_shellRadiusSpinnershellRadiusChanged

    private void shellDepthSpinnershellDepthChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_shellDepthSpinnershellDepthChanged
        // nothing
    }//GEN-LAST:event_shellDepthSpinnershellDepthChanged

    private void clusteringThresholdSpinnerclusteringThresholdChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_clusteringThresholdSpinnerclusteringThresholdChanged
        // nothing
    }//GEN-LAST:event_clusteringThresholdSpinnerclusteringThresholdChanged

    private void minProbeRadiusSpinnerminProbeRadiusChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_minProbeRadiusSpinnerminProbeRadiusChanged
        // nothing
    }//GEN-LAST:event_minProbeRadiusSpinnerminProbeRadiusChanged

    private void addSiteButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addSiteButtonActionPerformed
        if (getSelectedStructure() != null) {
            Structure struct = getSelectedStructure();
            Site site = new Site(/*siteController.generateSiteId(struct), */struct, SiteSource.CUSTOM);
            site.setPosition(StructureHelper.getCenter(Arrays.asList(getSelectedStructure())));
            siteController.addSite(struct, site);
            this.addBindingSitePanel(getSelectedStructure(), site);
            this.refresh();
        }
    }//GEN-LAST:event_addSiteButtonActionPerformed

    private void showSitesCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showSitesCheckboxActionPerformed
        this.showSites(this.showSitesCheckbox.isSelected());

        RenderingRefresher.requestRefresh();
    }//GEN-LAST:event_showSitesCheckboxActionPerformed

    private void showGizmosCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showGizmosCheckboxActionPerformed
        gizmoController.setVisibleGizmosOfType(Gizmo.Type.INTRAMOLECULAR, this.showGizmosCheckbox.isSelected());
        this.refresh();
    }//GEN-LAST:event_showGizmosCheckboxActionPerformed

    private void generateAllTunnelsCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_generateAllTunnelsCheckboxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_generateAllTunnelsCheckboxActionPerformed

    private void generatePartialTunnelsCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_generatePartialTunnelsCheckboxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_generatePartialTunnelsCheckboxActionPerformed

    private void computeTunnelsCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeTunnelsCheckboxActionPerformed
//        if (!this.computeTunnelsCheckbox.isSelected()) {
//            this.generatePartialTunnelsCheckbox.setSelected(false);
//            this.generateAllTunnelsCheckbox.setSelected(false);
//        }
    }//GEN-LAST:event_computeTunnelsCheckboxActionPerformed

    private void resetButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetButtonActionPerformed
        if (getSelectedStructure() != null) {
            removeKnownSites(getSelectedStructure());
            addKnownSites(getSelectedStructure());

            this.refresh();
        }
    }//GEN-LAST:event_resetButtonActionPerformed

    private void omitOtherChainsCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_omitOtherChainsCheckboxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_omitOtherChainsCheckboxActionPerformed

    private void showPlanesCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showPlanesCheckboxActionPerformed

        this.updatePlanes();

        if (this.showPlanesCheckbox.isSelected()) {
            this.renderManager.activateStructureRenderingType(StructureRenderingType.STRUCTURE_SQUARES,true);
        } else {
            this.renderManager.deactivateStructureRenderingType(StructureRenderingType.STRUCTURE_SQUARES,true);
        }

        this.refresh();
    }//GEN-LAST:event_showPlanesCheckboxActionPerformed

    private void connectWithSolventCheckboxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_connectWithSolventCheckboxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_connectWithSolventCheckboxActionPerformed

    public void setUIState(boolean state) {
        this.startingPointOptimizationPanel.setEnabled(state);
        this.channelSettingsPanel.setEnabled(state);
        this.bindingSitesP.setEnabled(state);
        this.addSiteButton.setEnabled(state);

        for (Component c : this.bindingSitesP.getComponents()) {
            c.setEnabled(state);

            if (c instanceof SelectedSitePanel) {
                ((SelectedSitePanel) c).setUIState(state);
            }
        }

        this.computeTunnelsButton.setEnabled(state && this.bindingSitesP.getComponentCount() >= 2);
        this.maxDistanceLabel.setEnabled(state);
        this.maxDistanceSpinner.setEnabled(state);
        this.desiredRadiusLabel.setEnabled(state);
        this.desiredRadiusSpinner.setEnabled(state);
        this.dynamicFromFrameLabel.setEnabled(state);
        this.dynamicFromFrameSpinner.setEnabled(state);
        this.dynamicSparseParameterLabel.setEnabled(state);
        this.dynamicSparsityParameterSpinner.setEnabled(state);
        this.dynamicToFrameLabel.setEnabled(state);
        this.dynamicToFrameSpinner.setEnabled(state);
        this.dynamicTunnelComputationPanel.setEnabled(state);
        this.dynamicTunnelLabel.setEnabled(state);
        this.approximationNumberCombo.setEnabled(state);
        this.approximationNumberLabel.setEnabled(state);
        this.minProbeRadiusLabel.setEnabled(state);
        this.minProbeRadiusSpinner.setEnabled(state);
        this.clusteringThresholdLabel.setEnabled(state);
        this.clusteringThresholdSpinner.setEnabled(state);
        this.shellDepthLabel.setEnabled(state);
        this.shellDepthSpinner.setEnabled(state);
        this.shellRadiusLabel.setEnabled(state);
        this.shellRadiusSpinner.setEnabled(state);
        this.showSitesCheckbox.setEnabled(state);
        this.showGizmosCheckbox.setEnabled(state);
        this.connectWithSolventCheckbox.setEnabled(state);
        this.computationIncludedItemsPanel.setGUIEnabled(state);
    }

    private void addBindingSitePanel(Structure struct, Site bs) {
        SelectedSitePanel panel = new SelectedSitePanel(this, new Color(), bs);

        this.bindingSitesP.add(panel, this.bindingSitesP.getComponentCount() - 1);
        this.bindingSitesP.revalidate();
        this.bindingSitesP.repaint();

        this.gizmoController.addGizmoToStructure(struct, panel.getGizmo());
        panel.getGizmo().setVisible(showGizmosCheckbox.isSelected());
    }

    private List<Site> getSelectedSites() {
        List<Site> sites = new ArrayList<>();
        for (Component c : this.bindingSitesP.getComponents()) {
            if (c instanceof SelectedSitePanel) {
                Site bs = ((SelectedSitePanel) c).getSelectedSite();

                if (bs != null) {
                    sites.add(bs);
                }
            }
        }
        return sites;
    }

    private List<Color> getSelectedColors() {
        List<Color> colors = new ArrayList<>();

        for (Component c : this.bindingSitesP.getComponents()) {
            if (c instanceof SelectedSitePanel) {
                colors.add(new Color(c.getBackground()));
            }
        }

        return colors;
    }

    private List<Color> getSelectedSitesColors() {
        List<Color> colors = new ArrayList<>();
        for (Component c : this.bindingSitesP.getComponents()) {
            if (c instanceof SelectedSitePanel) {
                colors.add(new Color(((SelectedSitePanel) c).getColor()));
            }
        }
        return colors;
    }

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
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton addSiteButton;
    private javax.swing.JPanel adminPanel;
    private javax.swing.JComboBox<String> approximationNumberCombo;
    private javax.swing.JLabel approximationNumberLabel;
    private javax.swing.JPanel bindingPanel;
    private javax.swing.JPanel bindingSitesP;
    private javax.swing.JPanel caverComputationSettings;
    private javax.swing.JPanel channelSettingsPanel;
    private javax.swing.JSeparator channelSettingsSeparator;
    private javax.swing.JLabel clusteringThresholdLabel;
    private javax.swing.JSpinner clusteringThresholdSpinner;
    private cz.caver.gui.controls.ComputationIncludedItemsPanel computationIncludedItemsPanel;
    private javax.swing.JButton computeTunnelsButton;
    private javax.swing.JCheckBox computeTunnelsCheckbox;
    private javax.swing.JCheckBox connectWithSolventCheckbox;
    private javax.swing.JLabel desiredRadiusLabel;
    private javax.swing.JSpinner desiredRadiusSpinner;
    private javax.swing.JLabel dynamicFromFrameLabel;
    private javax.swing.JSpinner dynamicFromFrameSpinner;
    private javax.swing.JLabel dynamicSparseParameterLabel;
    private javax.swing.JSpinner dynamicSparsityParameterSpinner;
    private javax.swing.JLabel dynamicToFrameLabel;
    private javax.swing.JSpinner dynamicToFrameSpinner;
    private javax.swing.JPanel dynamicTunnelComputationPanel;
    private javax.swing.JLabel dynamicTunnelLabel;
    private javax.swing.JCheckBox generateAllTunnelsCheckbox;
    private javax.swing.JCheckBox generateConstrainedSetCheckbox;
    private javax.swing.JCheckBox generatePartialTunnelsCheckbox;
    private javax.swing.JLabel infoLabel;
    private javax.swing.JPanel intramolecularTunnelsComputationPanel;
    private javax.swing.JScrollPane intramolecularTunnelsComputationScrollPane;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JScrollPane jScrollPane3;
    private javax.swing.JSpinner jSpinner1;
    private javax.swing.JButton loadConfigurationButton;
    private javax.swing.JButton loadConfigurationFromTunnelResultButton;
    private javax.swing.JLabel maxDistanceLabel;
    private javax.swing.JSpinner maxDistanceSpinner;
    private javax.swing.JLabel minProbeRadiusLabel;
    private javax.swing.JSpinner minProbeRadiusSpinner;
    private javax.swing.JCheckBox omitOtherChainsCheckbox;
    private javax.swing.JButton resetButton;
    private javax.swing.JButton saveConfigurationButton;
    private javax.swing.JLabel shellDepthLabel;
    private javax.swing.JSpinner shellDepthSpinner;
    private javax.swing.JLabel shellRadiusLabel;
    private javax.swing.JSpinner shellRadiusSpinner;
    private javax.swing.JCheckBox showGizmosCheckbox;
    private javax.swing.JCheckBox showPlanesCheckbox;
    private javax.swing.JCheckBox showSitesCheckbox;
    private javax.swing.JPanel startingPointOptimizationPanel;
    // End of variables declaration//GEN-END:variables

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

    @Override
    public void structureAdded(StructureEvent e) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                if (IntramolecularTunnelsTopComponent.this.isVisible() && IntramolecularTunnelsTopComponent.this.isOpened()) {
                    computationIncludedItemsPanel.refreshResidueTypeItems();

                    IntramolecularTunnelsTopComponent.this.setUIState(!structureController.getStructures().isEmpty()); //.size() > 0);            
                }

                removeKnownSites(getSelectedStructure());
                addKnownSites(getSelectedStructure());
            }
        });

        refresh();
    }

    @Override
    public void structureRemoved(final StructureEvent e) {
        WindowManager.getDefault().invokeWhenUIReady(new Runnable() {
            @Override
            public void run() {
                IntramolecularTunnelsTopComponent.this.setUIState(!structureController.getStructures().isEmpty());
                removeKnownSites(e.getStructure());
            }
        });

        refresh();
    }

    @Override
    public void structureChanged(final StructureEvent e) {
        // FIXME: Temporary. Events can be fired by on any thread?
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (isVisible() && isOpened()) {
                    computationIncludedItemsPanel.refreshResidueTypeItems();

                    setUIState(!structureController.getStructures().isEmpty());

                    gizmoController.removeAllGizmos();
                    for (Component c : bindingSitesP.getComponents()) {
                        if (c instanceof SelectedSitePanel) {
                            gizmoController.addGizmoToStructure(e.getStructure(), ((SelectedSitePanel) c).getGizmo());
                        }
                    }
                }
            }
        });
    }

    @Override
    public void gizmoChanged(GizmoEvent e) {
        for (Component c : this.bindingSitesP.getComponents()) {
            if (c instanceof SelectedSitePanel) {
                SelectedSitePanel p = (SelectedSitePanel) c;
                if (p.getGizmo().equals(e.getGizmo())) {
                    if (!p.getSelectedSite().isEmpty()) {
                        p.getSelectedSite().removeItems();
                    }

                    p.getSelectedSite().setPosition(e.getGizmo().getCenter());
                    p.actualizeLabel();
                }
            }
        }

        this.showSites(this.showSitesCheckbox.isSelected());
    }

    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        refresh();

        computationIncludedItemsPanel.refreshResidueTypeItems();

        //removeKnownSites(structures.get(0));
        //addKnownSites(structures.get(0));
    }

    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        //this.setUIState(!structureController.getStructures().isEmpty());
        refresh();
    }

}
