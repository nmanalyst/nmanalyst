package cz.caver.gui.tunnel;

import caver.CalculationSettings;
import caver.ui.SettingsException;
import chemistry.ResidueStringRange;
import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.caverapi.caver3.api.Caver3CalculationSettingsBuilder;
import com.caversoft.caverapi.caver3.api.Caver3Params;
import com.caversoft.caverapi.caver3.api.parsers.StatisticsParser;
import com.caversoft.color.Color;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.math.utilities.MathUtilities;
import com.caversoft.core.utilities.directory.DirectoryController;
import com.caversoft.core.utilities.directory.DirectoryWatcherEvent;
import com.caversoft.core.utilities.directory.DirectoryWatcherListener;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.log.Log;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteController;
import com.caversoft.sites.SiteListener;
import com.caversoft.sites.SiteSource;
import com.caversoft.sites.gui.SiteFunctions;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.dynamics.DynamicsListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.controller.TunnelEvent;
import com.caversoft.tunnel.controller.TunnelListener;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.controller.selection.GlobalSelection;
import cz.caver.controller.selection.SelectionController;
import cz.caver.controller.selection.SelectionListener;
import cz.caver.controller.settings.SettingsController;
import cz.caver.gui.controls.ComputationIncludedItemsPanel;
import cz.caver.gui.functions.Functions;
import cz.caver.gui.selection.SelectionToActiveSiteDialog;
import cz.caver.gui.site.ConvertSiteDialog;
import cz.visitlab.gui.molecule.structure.StructurePanel;
import cz.visitlab.gui.molecule.structure.StructureTopComponent;
import cz.caver.renderer.RenderManager;
import cz.caver.renderer.RenderingRefresher;
import cz.caver.renderer.StructureRenderingType;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceStateListener;
import geometry.primitives.Point;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.beans.PropertyChangeEvent;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.*;
import java.util.stream.Collectors;
import javax.swing.Action;
import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JSpinner;
import javax.swing.JSpinner.NumberEditor;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.JTextComponent;
import javax.swing.text.NumberFormatter;
import javax.vecmath.Vector3f;
import org.apache.commons.collections4.CollectionUtils;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.Actions;
import org.openide.util.ContextAwareAction;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.SystemAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;
import cz.visitlab.structure.controller.IStructureActivityListener;

/**
 * Tunnel computation window.
 */
//@ConvertAsProperties(dtd = "-//cz.caver.gui.tunnel//TunnelTopComponent//EN", autostore = false)
//@TopComponent.Description(preferredID = TunnelTopComponent.ID, iconBase = "resources/channel_subdivision.png", persistenceType = TopComponent.PERSISTENCE_ALWAYS)
//@TopComponent.Registration(mode = "settings", openAtStartup = false, position = 10)
//@ActionID(category = "Window", id = "cz.caver.gui.tunnel.TunnelTopComponent")
@Messages({
    "CTL_TunnelTopComponent=Tunnel Computation",
    "HINT_TunnelTopComponent=Controls tunnel computation"
})
public final class TunnelTopComponent extends TopComponent implements StructureListener,
        IStructureActivityListener, StructureModificationListener, DynamicsListener, TunnelListener,
        SiteListener, DirectoryWatcherListener, SelectionListener, WorkspaceStateListener {

    /**
     * Tunnel top component ID.
     */
    public static final String ID = "TunnelTopComponent";
    
    private Log log = new Log(TunnelTopComponent.class);
    
    private final Configuration configuration;
    private final StructureController structureController;
    private final SiteController siteController;
    private final SelectionController selectionController;
    private final TunnelController tunnelController;
    private final SettingsController settingsController;
    private final RenderManager renderManager;
    private final WorkspaceController workspaceController;
    
    /**
     * Global computation parameters.
     */
    private final Caver3Params caverParams;
    /**
     * Last active structure.
     */
    private Structure lastStructure;
    /**
     * Programmatic change of chosen binding site.
     */
    private boolean programmaticBindingSiteChange = false;
    /**
     * Programmatic change of absolute position spinners.
     */
    private boolean programmaticPositionChange = false;
    /**
     * Forces using binding site GUI for empty sites.
     */
    private boolean forceUseBindingSiteItemsGUI = false;
    /**
     * Indicates the user changes a parameter after that it is not necessary to run the whole computation again.
     */
    private boolean haveToRecompute = false;
    /**
     * Flag indicating workspace is loading.
     */
    private boolean loading = false;
    /**
     * Flag indicating whether the advancer or basic version of the panel should be displayed to the user.
     */
    private boolean advancedSettings = false;

    public TunnelTopComponent() {
        initComponents();

        //TODO implement output directory
        //outputDirButton.setVisible(false);
        //outputDirectoriesLabel.setVisible(false);
        //outputDirectoriesTextPane.setVisible(false);
        //jScrollPane2.setVisible(false);

        setName(Bundle.CTL_TunnelTopComponent());
        setToolTipText(Bundle.HINT_TunnelTopComponent());
        putClientProperty(TopComponent.PROP_MAXIMIZATION_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_SLIDING_DISABLED, Boolean.TRUE);
        //putClientProperty(TopComponent.PROP_KEEP_PREFERRED_SIZE_WHEN_SLIDED_IN, Boolean.TRUE);

        configuration = Lookup.getDefault().lookup(Configuration.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        siteController = Lookup.getDefault().lookup(SiteController.class);
        selectionController = Lookup.getDefault().lookup(SelectionController.class);
        tunnelController = Lookup.getDefault().lookup(TunnelController.class);
        settingsController = Lookup.getDefault().lookup(SettingsController.class);
        renderManager = Lookup.getDefault().lookup(RenderManager.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);

        caverParams = tunnelController.getParams();
        
        programmaticPositionChange = false;

        init();
        initGUI();
        refreshGUI();
        refresh();

        File caver3Dir = new File((String) configuration.getParameter("CAVER_HOME_DIR"), Caver3.CAVER_3_DIR);
        outputDirectoriesTextPane.setText(caver3Dir.getAbsolutePath());
        
        createFromCavityButton.setVisible(false);

        setMinimumSize(new Dimension(470, 0));
        setPreferredSize(new Dimension(530, 0));
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureActivityListener(this);
        structureController.addStructureModificationListener(this);
        selectionController.addSelectionListener(this);
        tunnelController.addTunnelEventListener(this);
        siteController.addSiteListener(this);
        workspaceController.addWorkspaceStateListener(this);

        DynamicsController dynamicsController = Lookup.getDefault().lookup(DynamicsController.class);
        dynamicsController.registerListener(this);
        
        // TODO move watcher to tunnel controller
        // watching for changes of settings.txt
        DirectoryController dc = Lookup.getDefault().lookup(DirectoryController.class);
        File caver3Dir = new File((String) configuration.getParameter("CAVER_HOME_DIR"), Caver3.CAVER_3_DIR);
        try {
            dc.addWatch(this, caver3Dir);
        } catch (IOException ex) {
            log.error("Failed to watch folder " + caver3Dir.getAbsolutePath(), ex);
        }
        
        // CAVER 3 parameters
        caverParams.addPropertyChangeListener(this::caverParamsPropertyChanged);
    }
    
    private void setWindowTitle(final String title) {
        if (title == null) {
            setName(Bundle.CTL_TunnelTopComponent());
        } else {
            setName(Bundle.CTL_TunnelTopComponent() + " (" + title + ")");
        }
    }

    public void refresh() {
        if (loading) {
            return;
        }
        
        refreshGUI();
        
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setGUIEnabled(false);
            return;
        }
        
        // single structure is selected
        lastStructure = structure;
        // currently active structure is set
        setWindowTitle(structure.getName());
        // radio buttons are enabled and absolute position is enabled
        setStartingPointGUIEnabled(true);
        setConfigurationGUIEnabled(true);
        // residue items included into channel computation are determined            
        computationIncludedItemsPanel.refreshResidueTypeItems();
        refreshChannelComputationSettings();

        Site lastSite = siteController.getLastUsedSite(structure);
        // known binding sites are determined and starting point definition method is decided
        // if any binding sites were found for the structure (CSA, source file...), they will be added to the binding sites combo box
        List<Site> sites = siteController.getSites(structure); // sites should be preloaded in activeStructuresAdded
        if (!sites.isEmpty()) {
            programmaticBindingSiteChange = true;
            for (Site site : sites) {
                siteComboBox.addItem(site);
            }
            programmaticBindingSiteChange = false;

            if (lastSite != null) {
                programmaticBindingSiteChange = true;
                siteComboBox.setSelectedItem(lastSite);
                programmaticBindingSiteChange = false;
                // update site items and position
                siteController.setCurrentSite(lastSite);
            } else {
                // site is selected for the first time
                Site site = getSelectedBindingSite().clone();
                siteController.setCurrentSite(site);
                siteController.setLastUsedSite(structure, site);
            }
        } else {
            // no binding sites were found in the CSA database, absolute position must be filled manually
            restoreItemsButton.setEnabled(false);
            // new binding site is created and coordinates set to zeroes
            if (lastSite == null) {
                siteController.setCurrentSite(new Site(structure, SiteSource.CUSTOM));
            } else {
                siteController.setCurrentSite(lastSite);
            }
        }

        setChannelComputationGUIEnabled(true);
        if (structure.isDynamic()) {
            setDynamicsSettingsGUIEnabled(true);
        }
    }
    
    /**
     * Returns currently selected structure for channel computation.
     *
     * @return
     */
    private Structure getSelectedStructure() {
        if (structureController.getActiveDataItemsCount() != 1) {
            return null;
        }
        return structureController.getFirstActiveDataItem();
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
     * Returns items (atoms and residues) for all present items defining current binding site.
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

    /**
     * Returns currently set binding site's absolute position.
     *
     * @return absolute position coordinates
     */
    private Vector3f getAbsolutePosition() {
        return new Vector3f(
                (float) xCoordSpinner.getValue(),
                (float) yCoordSpinner.getValue(),
                (float) zCoordSpinner.getValue());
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

    /**
     * Resets starting point's absolute position.
     */
    private void resetAbsolutePosition() {
        setAbsolutePosition(new Vector3f());
    }

    /**
     * Gets the starting computation frame of the dynamics.
     *
     * @return
     */
    private int getStartFrame() {
        return (Integer) dynamicFromFrameSpinner.getValue();
    }

    /**
     * Gets the ending computation frame of the dynamics.
     *
     * @return
     */
    private int getEndFrame() {
        return (Integer) dynamicToFrameSpinner.getValue();
    }

    private int getApproximation() {
        return (Integer) approximationNumberCombo.getSelectedItem();
    }
    
    private int getSparsity() {
        return (Integer) dynamicSparsitySpinner.getValue();
    }
    
    /**
     * Resets all container panels and disables all GUI components.
     */
    private void refreshGUI() {
        // window title with current structure is cleared
        setWindowTitle(null);
        // all previous visible binding sites are disabled
        siteController.setCurrentSiteVisible(false);
        for (Structure structure : structureController.getStructures()) {
            renderManager.deactivateStructureRenderingType(structure, StructureRenderingType.STRUCTURE_BINDING_SITE);
        }
        // all binding sites for previously loaded structure are removed
        siteComboBox.removeAllItems();
        // all previous binding site residue items are removed
        bindingSiteItemsPanel.removeAll();
        resetAbsolutePosition();
        showStartingPointButton.setText("Show Starting Point");
        // all previous residue type items are removed
        computationIncludedItemsPanel.clear();

        // advanced settings
        startingPointOptimizationPanel.setVisible(advancedSettings);
        dynamicTunnelLabel.setVisible(advancedSettings);
        dynamicFromFrameLabel.setVisible(advancedSettings);
        dynamicSparsityLabel.setVisible(advancedSettings);
        dynamicToFrameLabel.setVisible(advancedSettings);
        dynamicFromFrameSpinner.setVisible(advancedSettings);
        dynamicSparsitySpinner.setVisible(advancedSettings);
        dynamicToFrameSpinner.setVisible(advancedSettings);
        saveVisualizationCheckBox.setVisible(advancedSettings);
        channelSettingsSeparator.setVisible(advancedSettings);
        // AJ: moved included items from Advanced to Basic since it caused HIS problems
        //computationIncludedItemsPanel.setVisible(advancedSettings);

        revalidate();
        setGUIEnabled(false);
    }

    public ComputationIncludedItemsPanel getIncludedItemsPanel() {
        return computationIncludedItemsPanel;
    }

    /**
     * Stores binding site values from GUI to settings.
     */
    private void updateBindingSiteSettings() {
        Site bs = siteController.getCurrentSite();
        if (bs != null) {
            bs.setPosition(getAbsolutePosition());
            caverParams.setSite(bs);
        }
    }

    public File getPreferredDir() {
        return new File(outputDirectoriesTextPane.getText());
    }

    private void refreshChannelComputationSettings() {
        Structure structure = getSelectedStructure();
        if (structure != null && structure.isDynamic()) {
            Integer startFrame = MathUtilities.clamp(caverParams.getStartFrame(), 1, structure.getSnapshotCount());
            Integer endFrame = MathUtilities.clamp(caverParams.getEndFrame(), 1, structure.getSnapshotCount());
            dynamicFromFrameSpinner.setModel(new SpinnerNumberModel(startFrame, Integer.valueOf(1), Integer.valueOf(structure.getSnapshotCount()), Integer.valueOf(1)));
            dynamicToFrameSpinner.setModel(new SpinnerNumberModel(endFrame, Integer.valueOf(1), Integer.valueOf(structure.getSnapshotCount()), Integer.valueOf(1)));
            enableImmediateValidation(dynamicFromFrameSpinner);
            enableImmediateValidation(dynamicToFrameSpinner);
        } else {
            Integer one = 1;
            dynamicFromFrameSpinner.setModel(new SpinnerNumberModel(one, one, one, one));
            dynamicToFrameSpinner.setModel(new SpinnerNumberModel(one, one, one, one));
        }
    }

    /**
     * Sets the channel computation's window GUI enabled/disabled.
     *
     * @param enabled
     */
    public void setGUIEnabled(boolean enabled) {
        setStartingPointGUIEnabled(enabled);
        setChannelComputationGUIEnabled(enabled);
        setCaverComputationSettingsEnabled(enabled);
        setOutputDirectoryEnabled(enabled);
        setStartingPointOptimizationEnabled(enabled);
        setConfigurationGUIEnabled(enabled);

        if (enabled) {
            haveToRecompute = false;
//            caverParams.setReloadResults(false);
        }

        channelComputationPanel.repaint();
    }

    private void setConfigurationGUIEnabled(boolean enabled) {
        saveConfigurationButton.setEnabled(enabled);
        loadConfigurationButton.setEnabled(enabled);
        loadConfigurationFromTunnelResultButton.setEnabled(enabled);
    }

    /**
     * Enables/disables GUI for binding sites.
     *
     * @param enabled
     */
    private void setStartingPointGUIEnabled(boolean enabled) {
        //startingPointPanel.setEnabled(enabled);
        bindingSiteLabel.setEnabled(enabled);
        siteComboBox.setEnabled(enabled);
        setBindingSiteSettingsGUIEnabled(enabled);
    }

    /**
     * Enables/disables GUI for custom binding site settings.
     *
     * @param enabled
     */
    private void setBindingSiteSettingsGUIEnabled(boolean enabled) {
        itemsRadioButton.setEnabled(enabled);
        setBindingSiteItemsGUIEnabled(itemsRadioButton.isSelected() && enabled);
        absoluteRadioButton.setEnabled(enabled);
        if (selectionController.getSelections().isEmpty()) {
            createFromSelectionButton.setEnabled(false);
        } else {
            createFromSelectionButton.setEnabled(enabled);
        }
        createFromCavityButton.setEnabled(enabled);
        setBindingSiteAbsolutePositionGUIEnabled(absoluteRadioButton.isSelected() && enabled);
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
            selectItemsButton.setEnabled(enabled && !siteController.getCurrentSite().isEmpty());
        }
        addItemButton.setEnabled(enabled);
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
     * Enables/disables channel computation GUI.
     *
     * @param enabled
     */
    private void setChannelComputationGUIEnabled(boolean enabled) {
        showStartingPointButton.setEnabled(enabled);
        if ((!enabled) || (structureController.getStructures().size() > 1)) {
            convertStartingPointButton.setEnabled(enabled);
        }
        if (enabled) {
            if (siteController.isCurrentSiteVisible()) {
                showStartingPointButton.setText("Hide Starting Point");
            } else {
                showStartingPointButton.setText("Show Starting Point");
            }
        }
        setChannelSettingsGUIEnabled(enabled);
        setComputationEnabled(enabled);

        computationIncludedItemsPanel.setGUIEnabled(enabled);
    }

    public void setComputationEnabled(boolean enabled) {
        computeChannelsButton.setEnabled(enabled);
        importButton.setEnabled(enabled);
    }

    /**
     * Enables/disables GUI for channel computation settings.
     *
     * @param enabled
     */
    private void setChannelSettingsGUIEnabled(boolean enabled) {
        Structure structure = getSelectedStructure();
        
        //channelSettingsPanel.setEnabled(enabled);
        setDynamicsSettingsGUIEnabled(enabled && structure != null && structure.isDynamic());
        saveVisualizationCheckBox.setEnabled(enabled);
        channelSettingsSeparator.setEnabled(enabled);
        approximationNumberLabel.setEnabled(enabled);
        approximationNumberCombo.setEnabled(enabled);

        minProbeRadiusLabel.setEnabled(enabled);
        minProbeRadiusSpinner.setEnabled(enabled);
        clusteringThresholdLabel.setEnabled(enabled);
        clusteringThresholdSpinner.setEnabled(enabled);
        shellDepthLabel.setEnabled(enabled);
        shellDepthSpinner.setEnabled(enabled);
        shellRadiusLabel.setEnabled(enabled);
        shellRadiusSpinner.setEnabled(enabled);

        setStartingPointOptimizationEnabled(enabled);

        setOutputDirectoryEnabled(enabled);

        setCaverComputationSettingsEnabled(enabled);
    }

    /**
     * Enables/disables GUI for channel algorithm setup.
     *
     * @param enabled
     */
    private void setDynamicsSettingsGUIEnabled(boolean enabled) {
        dynamicTunnelLabel.setEnabled(enabled);
        dynamicFromFrameLabel.setEnabled(enabled);
        dynamicFromFrameSpinner.setEnabled(enabled);
        dynamicSparsitySpinner.setEnabled(enabled);
        dynamicSparsityLabel.setEnabled(enabled);
        dynamicToFrameLabel.setEnabled(enabled);
        dynamicToFrameSpinner.setEnabled(enabled);
    }

    /**
     * Enables/disables GUI for starting point optimization panel.
     *
     * @param enabled
     */
    private void setOutputDirectoryEnabled(boolean enabled) {
        outputDirectoriesLabel.setEnabled(enabled);
        outputDirectoriesTextPane.setEnabled(enabled);
        outputDirButton.setEnabled(enabled);
        jScrollPane2.setEnabled(enabled);
    }

    /**
     * Enables/disables GUI for starting point optimization panel.
     *
     * @param enabled
     */
    private void setStartingPointOptimizationEnabled(boolean enabled) {
        setContainerEnabled(startingPointOptimizationPanel, enabled);
    }

    /**
     * Enables/disables GUI for starting point optimization panel.
     *
     * @param enabled
     */
    private void setCaverComputationSettingsEnabled(boolean enabled) {
        setContainerEnabled(caverComputationSettings, enabled);
    }

    private void useBindingSiteItemsGUI() {
        itemsRadioButton.setSelected(true);
        setBindingSiteItemsGUIEnabled(true);
        setBindingSiteAbsolutePositionGUIEnabled(false);
    }
    
    private void useBindingSiteAbsolutePositionGUI() {
        absoluteRadioButton.setSelected(true);
        setBindingSiteItemsGUIEnabled(false);
        setBindingSiteAbsolutePositionGUIEnabled(true);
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

    private void initGUI() {
        NumberEditor xEditor = new JSpinner.NumberEditor(xCoordSpinner, "0.000");
        DecimalFormat xFormat = xEditor.getFormat();
        xFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
        xCoordSpinner.setEditor(xEditor);
        ((JSpinner.DefaultEditor) xCoordSpinner.getEditor()).getTextField().setText("0.000");
        enableImmediateValidation(xCoordSpinner);

        NumberEditor yEditor = new JSpinner.NumberEditor(yCoordSpinner, "0.000");
        DecimalFormat yFormat = yEditor.getFormat();
        yFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
        yCoordSpinner.setEditor(yEditor);
        ((JSpinner.DefaultEditor) yCoordSpinner.getEditor()).getTextField().setText("0.000");
        enableImmediateValidation(yCoordSpinner);

        NumberEditor zEditor = new JSpinner.NumberEditor(zCoordSpinner, "0.000");
        DecimalFormat zFormat = zEditor.getFormat();
        zFormat.setDecimalFormatSymbols(new DecimalFormatSymbols(settingsController.getLocale()));
        zCoordSpinner.setEditor(zEditor);
        ((JSpinner.DefaultEditor) zCoordSpinner.getEditor()).getTextField().setText("0.000");
        enableImmediateValidation(zCoordSpinner);

        initNumberSpinner(minProbeRadiusSpinner, 0.0, 100.0, caverParams.getMinProbeRadius());
        initNumberSpinner(clusteringThresholdSpinner, 0.0, 100.0, caverParams.getClusteringThreshold());
        initNumberSpinner(shellDepthSpinner, 0.0, 1000.0, caverParams.getShellDepth());
        initNumberSpinner(shellRadiusSpinner, 0.0, 1000.0, caverParams.getShellRadius());
        initNumberSpinner(maxDistanceSpinner, 0.0, 100.0, caverParams.getMaxDistance());
        initNumberSpinner(desiredRadiusSpinner, 0.0, 100.0, caverParams.getDesiredRadius());
        approximationNumberCombo.setSelectedItem(caverParams.getApproximationNumber());
        //enableImmediateValidation(approximationNumberCombo);

        outputDirectoriesTextPane.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    caverParams.setPreferredTargetDir(new File(outputDirectoriesTextPane.getText()));
                });
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    caverParams.setPreferredTargetDir(new File(outputDirectoriesTextPane.getText()));
                });
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // nothing - fired only by StyledDocument
            }
        });
        
        addFocusListener(xCoordSpinner);
        addFocusListener(yCoordSpinner);
        addFocusListener(zCoordSpinner);
        addFocusListener(dynamicFromFrameSpinner);
        addFocusListener(dynamicToFrameSpinner);
        //addFocusListener(approximationNumberCombo);
        addFocusListener(maxDistanceSpinner);
        addFocusListener(desiredRadiusSpinner);
        addFocusListener(minProbeRadiusSpinner);
        addFocusListener(clusteringThresholdSpinner);
        addFocusListener(shellDepthSpinner);
        addFocusListener(shellRadiusSpinner);
    }

    public void setSelectedBindingSite(Site site) {
        Structure structure = getSelectedStructure();
        if (structure != null) {
            // set copy of the binding site
            site = site.clone();
            siteController.setCurrentSite(site);
            siteController.setLastUsedSite(structure, site);
            // select site in combo box
            programmaticBindingSiteChange = true;
            siteComboBox.setSelectedItem(site);
            programmaticBindingSiteChange = false;
        }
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
     * Adds a new item (atom or residue) defining the binding site.
     *
     * @param element
     */
    private void addBindingSiteItem(StructureElement element) {
        addBindingSiteItem(element, false);
    }

    /**
     * Adds a new item (atom or residue) defining the binding site.
     *
     * @param element
     * @param silent if true no gizmo update is performed.
     */
    private void addBindingSiteItem(StructureElement element, boolean silent) {
        if (element instanceof Atom) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, (Atom) element));
            siteController.getCurrentSite().addAtom((Atom) element);
        }
        if (element instanceof Residue) {
            bindingSiteItemsPanel.add(new BindingSitePanel(bindingSiteItemsPanel, (Residue) element));
            siteController.getCurrentSite().addResidue((Residue) element);
        }
        
        if (!silent) {
            siteController.recalculateCurrentSitePosition();
            setAbsolutePosition(siteController.getCurrentSite().getPosition());
        }
        // if structure has no sites
        Structure structure = getSelectedStructure();
        if (!siteController.hasSites(structure)) {
            Site newBS = new Site(structure, SiteSource.CUSTOM);
            for (Atom atom : siteController.getCurrentSite().getAtoms()) {
                newBS.addAtom(atom);
            }
            for (Residue residue : siteController.getCurrentSite().getResidues()) {
                newBS.addResidue(residue);
            }
            newBS.setPosition(siteController.getCurrentSite().getPosition());
            siteController.addSite(structure, newBS);
        }

        updateSelectedIncludedResidues();
        if (getBindingSiteItems().isEmpty()) {
            selectItemsButton.setEnabled(false);
        } else {
            selectItemsButton.setEnabled(true);
        }
        
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
    }

    public void removeBindingSiteItem(StructureElement item) {
        Site site = siteController.getCurrentSite();
        
        if (item instanceof Atom) {
            site.removeAtom((Atom) item);
        }
        if (item instanceof Residue) {
            site.removeResidue((Residue) item);
        }
        
        siteController.recalculateCurrentSitePosition();
        setAbsolutePosition(site.getPosition());
        
        // TODO remove
//        updateSelectedIncludedResidues();
        if (getBindingSiteItems().isEmpty()) {
            selectItemsButton.setEnabled(false);
        } else {
            selectItemsButton.setEnabled(true);
        }
        
        bindingSiteItemsPanel.revalidate();
        bindingSiteItemsPanel.repaint();
    }

    /**
     * Reloads Caver3 config.txt file.
     *
     * @param file
     */
    private void reloadCaver3Config(File file) {
        CalculationSettings cs = new CalculationSettings();
        
        File caver3Dir = new File((String) configuration.getParameter("CAVER_HOME_DIR"), Caver3.CAVER_3_DIR);
        cs.getDirs().setBin(new File(caver3Dir, "bin"));
        cs.getDirs().setConfigFiles(file, new File(file.getParentFile(), "config.adv"));
        try {
            cs.readFile();
        } catch (IOException | SettingsException ex) {
            //Exceptions.printStackTrace(ex);
            NotifyDescriptor d = new NotifyDescriptor.Message(ex.getMessage(), NotifyDescriptor.ERROR_MESSAGE);
            DialogDisplayer.getDefault().notify(d);
        }

        // set current UI
        Structure structure = getSelectedStructure();
        maxDistanceSpinner.setValue(cs.getMaxDistance());
        desiredRadiusSpinner.setValue(cs.getDesiredRadius());
        if (structure != null) {
            dynamicFromFrameSpinner.setValue(Math.min(cs.getFirstFrame(), structure.getSnapshotCount()));
            dynamicToFrameSpinner.setValue(Math.min(cs.getLastFrame(), structure.getSnapshotCount()));
        }
        dynamicSparsitySpinner.setValue(cs.getTimeSparsity());
        minProbeRadiusSpinner.setValue(cs.getProbeRadius());
        clusteringThresholdSpinner.setValue(cs.getClusteringThreshold());
        shellDepthSpinner.setValue(cs.getShellDepth());
        shellRadiusSpinner.setValue(cs.getShellRadius());

        approximationNumberCombo.setSelectedItem(cs.getNumberOfSpheres());

        // included and excluded residues and atoms: a run uses the parameters, not the file (Caver3.compute), so the
        // ones the file states go into the parameters, included types first as in loadCaverParams (the parameters
        // hold either included types or excluded ones). The panel shows them through caverParamsPropertyChanged while
        // the window is open, and through loadCaverParams when it opens. A run writes the file without these keys, so
        // a key the file does not state changes nothing.
        if (!cs.getIncludeResiduesNamed().isEmpty()) {
            caverParams.setIncludedResidueTypes(residueTypesOf(cs.getIncludeResiduesNamed()));
        } else {
            if (!cs.getExcludeResiduesNamed().isEmpty()) {
                caverParams.setExcludedResidueTypes(residueTypesOf(cs.getExcludeResiduesNamed()));
            }
            if (!cs.getExcludeResiduesIded().isEmpty()) {
                caverParams.setExcludedResidues(residueIdefsOf(cs.getExcludeResiduesIded()));
            }
        }
        if (!cs.getExcludeAtomsNumbered().isEmpty()) {
            Set<Integer> atoms = new TreeSet<>();
            cs.getExcludeAtomsNumbered().forEach(range -> {
                for (int atom = range.getA(); atom <= range.getB(); atom++) {
                    atoms.add(atom);
                }
            });
            caverParams.setExcludedAtoms(atoms);
        }

        // set residues
        Set<String> residues = cs.getStartingResidues();
        Set<Integer> atoms = cs.getStartingAtoms();
        Point point = cs.getStartingPoint();

        if (structure != null && !residues.isEmpty() || !atoms.isEmpty()
                || (point != null && point.getX() != 0 && point.getY() != 0 && point.getZ() != 0)) {
            updateActiveSite(residues, atoms, point, cs);
        }
    }

    /**
     * Residue names of config.txt as the panel's residue types. CAVER reads 20_AA as the 20 standard amino acids,
     * which the panel calls AA (Caver3CalculationSettingsBuilder.residueName writes AA as 20_AA).
     */
    private static Set<String> residueTypesOf(Set<String> residueNames) {
        Set<String> types = new TreeSet<>();
        residueNames.forEach(name -> types.add(name.toUpperCase()));
        if (types.containsAll(CalculationSettings.SHORT_NAMES)) {
            types.removeAll(CalculationSettings.SHORT_NAMES);
            types.add("AA");
        }
        return types;
    }

    /**
     * Residue identifiers of config.txt (A:117, or a range A:10-A:12 within one chain) as the panel's residue
     * identifiers. A range the panel cannot list (across chains, or not numbered) is left out, with a warning.
     */
    private Set<String> residueIdefsOf(Set<ResidueStringRange> ranges) {
        Set<String> idefs = new TreeSet<>();
        for (ResidueStringRange range : ranges) {
            if (range.getA().equals(range.getB())) {
                idefs.add(range.getA());
                continue;
            }
            int a = range.getA().lastIndexOf(':');
            int b = range.getB().lastIndexOf(':');
            String chain = a < 0 ? null : range.getA().substring(0, a);
            try {
                if (chain == null || b < 0 || !chain.equals(range.getB().substring(0, b))) {
                    throw new NumberFormatException();
                }
                int from = Integer.parseInt(range.getA().substring(a + 1));
                int to = Integer.parseInt(range.getB().substring(b + 1));
                for (int number = from; number <= to; number++) {
                    idefs.add(chain + ":" + number);
                }
            } catch (NumberFormatException ex) {
                log.warn("reloadCaver3Config: excluded residue range " + range.getA() + "-" + range.getB()
                        + " of config.txt cannot be listed in the panel; left out");
            }
        }
        return idefs;
    }

    /**
     *
     * @param residueIdefs
     * @param atomIdefs
     * @param point
     */
    private void updateActiveSite(Set<String> residueIdefs, Set<Integer> atomIdefs, Point point, CalculationSettings cs) {
        Structure structure = getSelectedStructure();
        
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            programmaticPositionChange = true;
            
            bindingSiteItemsPanel.removeAll();
            if (siteController.getCurrentSite() != null) {
                siteController.getCurrentSite().removeItems();
            }
            
            if (!residueIdefs.isEmpty()) {
                setBindingSiteItemsGUIEnabled(true);
                setBindingSiteAbsolutePositionGUIEnabled(false);
                
                itemsRadioButton.setSelected(true);
                
                for (String residueIdef : residueIdefs) {
                    Residue r = structure.findResidue(residueIdef);
                    if (r != null) {
                        addBindingSiteItem(r, true);
                    }
                }
            }
            
            if (!atomIdefs.isEmpty()) {
                setBindingSiteItemsGUIEnabled(true);
                setBindingSiteAbsolutePositionGUIEnabled(false);
                
                itemsRadioButton.setSelected(true);
                
                for (Integer atomIdef : atomIdefs) {
                    Atom a = structure.findAtom(Integer.toString(atomIdef));
                    if (a != null) {
                        addBindingSiteItem(a, true);
                    }
                }
            }
            
            if (residueIdefs.isEmpty() && atomIdefs.isEmpty() && point != null) {
                absoluteRadioButton.setSelected(true);
                
                float x = (float) point.getX();
                float y = (float) point.getY();
                float z = (float) point.getZ();
                
                setBindingSiteItemsGUIEnabled(false);
                setBindingSiteAbsolutePositionGUIEnabled(true);
                
                xCoordSpinner.setValue(x);
                yCoordSpinner.setValue(y);
                zCoordSpinner.setValue(z);
                
                Site bs = siteController.getCurrentSite();
                if (bs != null) {
                    bs.setPosition(new Vector3f(x, y, z));
                    setAbsolutePosition(new Vector3f(x, y, z));
                    RenderingRefresher.requestRefresh();
                }
            } else {
                siteController.recalculateCurrentSitePosition();
                Site bs = siteController.getCurrentSite();
                if (bs != null) {
                    setAbsolutePosition(bs.getPosition());
                    RenderingRefresher.requestRefresh();
                }
            }
            
            // select desired residues types
            computationIncludedItemsPanel.updateSelected(cs.getIncludeResiduesNamed());
            
            programmaticPositionChange = false;
        });
    }
    
    private String compute() {        
        // checks if any residues are included into channel computation
        if (tunnelController.getIncludedResidueTypes().isEmpty() && tunnelController.getIncludedAtoms().isEmpty()) {
            String message = "Could not perform tunnel detection! No residues included into the computation.";
            JOptionPane.showMessageDialog(null, message);
            return message;
        }
        
        updateBindingSiteSettings();

        // The run reads caverParams, not the spinner: push the spinner's committed value in now
        // so that what the panel shows is what runs, and log it (config.txt stays the record).
        caverParams.setClusteringThreshold(((Number) clusteringThresholdSpinner.getValue()).doubleValue());
        log.info("compute: clustering threshold for this run = " + caverParams.getClusteringThreshold());

        boolean canReload = false;
        try {
            // check if last computation found something
            if (caverParams.getLastComputationDir() != null) {
                File summaryFile = new File(caverParams.getLastComputationDir(), Caver3.SUMMARY_FILE);
                canReload = StatisticsParser.resultsContainsTunnels(summaryFile);
            }
        } catch (Exception ex) {
            // nothing
        }

        if (!haveToRecompute && canReload) {
            int answer = JOptionPane.showConfirmDialog(null,
                    "Do you want to use last computed results and avoid repetitive recomputation?",
                    "Reload results?",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE);
            if (answer == JOptionPane.YES_OPTION) {
                caverParams.setReloadResults(true);
            } else {
                caverParams.setReloadResults(false);
            }
        }
        
        setGUIEnabled(false);
        
        Structure structure = getSelectedStructure();
        if (structure.isDynamic()) {
            Functions.computeDynamicTunnels(caverParams, true);
        } else {
            Functions.computeStaticTunnels(caverParams, true);
        }

        // disable structure removal when a computation is being performed.
        StructureTopComponent stp = (StructureTopComponent) WindowManager.getDefault().findTopComponent(StructureTopComponent.UNIQUE_ID);
        if (stp != null) {
            stp.getStructurePanel(structure).setCloseEnabled(false);
        }

        return "";
    }

    @Override
    public void structureAdded(StructureEvent e) {
        if (structureController.getStructures().size() > 1) {
            convertStartingPointButton.setEnabled(true);
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // clear last structure if needed
        if (e.getStructure() == lastStructure) {
            lastStructure = null;
        }
        // disable the convert button if there are less than two structures
        if (structureController.getStructures().size() < 2) {
            convertStartingPointButton.setEnabled(false);
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        Structure structure = getSelectedStructure();
        if (structure == null) {
            setWindowTitle(null);
        } else {
            setWindowTitle(structure.getName());
        }
        // residue types included into channel computation have to be refreshed
        computationIncludedItemsPanel.refreshResidueTypeItems();
        if (structure != null) {
            dynamicFromFrameSpinner.setValue(Math.min((Integer) dynamicFromFrameSpinner.getValue(), structure.getSnapshotCount()));
            dynamicToFrameSpinner.setValue(Math.min((Integer) dynamicToFrameSpinner.getValue(), structure.getSnapshotCount()));
        }

        refresh();
    }

    @Override
    public void tunnelResultAdded(TunnelEvent e) {
        if (!structureController.getActiveDataItems().isEmpty()) {
            setGUIEnabled(true);
        }
        repaint();
    }

    @Override
    public void tunnelRemoved(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void tunnelResultRemoved(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void activeTunnelsChanged(TunnelEvent e) {
        // no reaction
    }

    @Override
    public void refreshTunnelResultEvent(TunnelEvent e) {
        // no reaction
    }
    
    @Override
    public void activeStructuresAdded(List<Structure> structures) {
        if (!isOpened()) {
            return;
        }
        
        Structure structure = getSelectedStructure();
        if (structure != null) {
            structureSelected(structure);
        } else if (lastStructure != null) {
            structureDeselected(lastStructure);
        }
        
        refresh();
    }

    private void structureSelected(Structure structure) {
        // backup CAVER 3 starting site parameters
        Set<String> startingResidues = caverParams.getStartingResidues();
        Set<Integer> startingAtoms = caverParams.getStartingAtoms();
        // force site loading since controllers state may change during the load
        SiteFunctions.getOrLoadSites(structure);
        // synchronize with global CAVER 3 parameters
        if (!startingResidues.isEmpty() || !startingAtoms.isEmpty()) {
            caverParams.setStartingResidues(startingResidues);
            caverParams.setStartingAtoms(startingAtoms);
        }
        loadCaverParams();
    }
    
    @Override
    public void activeStructuresRemoved(List<Structure> structures) {
        if (lastStructure != null) {
            // sites may not be loaded yet
            Site currentSite = siteController.getCurrentSite();
            if (currentSite != null) {
                currentSite.setPosition(getAbsolutePosition());
                siteController.setLastUsedSite(lastStructure, currentSite);
            }
            structureDeselected(lastStructure);
        }
        refresh();
    }
    
    private void structureDeselected(Structure structure) {
        // reset site in CAVER 3 parameters when structure is deselected
        caverParams.setSite(null);
        caverParams.setStartingResidues(Collections.emptySet());
        caverParams.setStartingAtoms(Collections.emptySet());
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        if (getSelectedStructure() == structure) {
            computationIncludedItemsPanel.refreshResidueTypeItems();
        }
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        if (getSelectedStructure() == structure) {
            computationIncludedItemsPanel.refreshResidueTypeItems();
        }
    }
    
    @Override
    public void onDynamicsStateChanged(Structure structure) {
        if (siteController.getCurrentSite() != null) {
            siteController.recalculateCurrentSitePosition();
            // update gizmo position
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(),
                    siteController.getCurrentSite().getPosition());
        }
    }
    
    @Override
    public void fileChanged(DirectoryWatcherEvent e) {
        // reload parameters

        //if (!guiEnabled) {
        //    return;
        //}
        if (e.getFile().getName().equals(Caver3.CONFIG_FILE)) {
            final File file = e.getFile();

            // TODO fire event on EDT
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                reloadCaver3Config(file);
            });
        }
    }

    /**
     * Checks all residues types that are necessary for currently selected residues defining the binding site.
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
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT modify this code. The content of
     * this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        startingPointButtonGroup = new javax.swing.ButtonGroup();
        channelComputationScrollPane = new javax.swing.JScrollPane();
        channelComputationPanel = new javax.swing.JPanel();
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
        createFromCavityButton = new javax.swing.JButton();
        channelSettingsPanel = new javax.swing.JPanel();
        channelSettingsSeparator = new javax.swing.JSeparator();
        dynamicTunnelLabel = new javax.swing.JLabel();
        outputDirectoriesLabel = new javax.swing.JLabel();
        jScrollPane2 = new javax.swing.JScrollPane();
        outputDirectoriesTextPane = new javax.swing.JTextPane();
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
        outputDirButton = new javax.swing.JButton();
        dynamicTunnelComputationPanel = new javax.swing.JPanel();
        dynamicFromFrameLabel = new javax.swing.JLabel();
        dynamicFromFrameSpinner = new javax.swing.JSpinner();
        dynamicToFrameLabel = new javax.swing.JLabel();
        dynamicSparsitySpinner = new javax.swing.JSpinner();
        dynamicToFrameSpinner = new javax.swing.JSpinner();
        saveVisualizationCheckBox = new javax.swing.JCheckBox();
        dynamicSparsityLabel = new javax.swing.JLabel();
        computationIncludedItemsPanel = new cz.caver.gui.controls.ComputationIncludedItemsPanel();
        startingPointOptimizationPanel = new javax.swing.JPanel();
        maxDistanceLabel = new javax.swing.JLabel();
        maxDistanceSpinner = new javax.swing.JSpinner();
        desiredRadiusLabel = new javax.swing.JLabel();
        desiredRadiusSpinner = new javax.swing.JSpinner();
        computeChannelsButton = new javax.swing.JButton();
        saveConfigurationButton = new javax.swing.JButton();
        loadConfigurationButton = new javax.swing.JButton();
        loadConfigurationFromTunnelResultButton = new javax.swing.JButton();
        advancedSettingsCheckBox = new javax.swing.JCheckBox();
        importButton = new javax.swing.JButton();

        setMinimumSize(new java.awt.Dimension(450, 0));
        setName(""); // NOI18N

        startingPointPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.startingPointPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(bindingSiteLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.bindingSiteLabel.text")); // NOI18N

        siteComboBox.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        siteComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                siteComboBoxActionPerformed(evt);
            }
        });

        startingPointButtonGroup.add(itemsRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(itemsRadioButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.itemsRadioButton.text")); // NOI18N
        itemsRadioButton.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                itemsRadioButtonItemStateChanged(evt);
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

        org.openide.awt.Mnemonics.setLocalizedText(restoreItemsButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.restoreItemsButton.text")); // NOI18N
        restoreItemsButton.setFocusable(false);
        restoreItemsButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        restoreItemsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                restoreItemsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(addItemButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.addItemButton.text")); // NOI18N
        addItemButton.setFocusable(false);
        addItemButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        addItemButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                addItemButtonActionPerformed(evt);
            }
        });

        startingPointButtonGroup.add(absoluteRadioButton);
        org.openide.awt.Mnemonics.setLocalizedText(absoluteRadioButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.absoluteRadioButton.text")); // NOI18N
        absoluteRadioButton.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                absoluteRadioButtonItemStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(xCoordLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.xCoordLabel.text")); // NOI18N

        xCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        xCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        xCoordSpinner.setPreferredSize(new java.awt.Dimension(45, 20));
        xCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                xCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(yCoordLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.yCoordLabel.text")); // NOI18N

        yCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        yCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        yCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                yCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(zCoordLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.zCoordLabel.text")); // NOI18N

        zCoordSpinner.setModel(new javax.swing.SpinnerNumberModel(0.0f, null, null, 0.1f));
        zCoordSpinner.setMaximumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setMinimumSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.setPreferredSize(new java.awt.Dimension(35, 20));
        zCoordSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                zCoordSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(createFromSelectionButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.createFromSelectionButton.text")); // NOI18N
        createFromSelectionButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        createFromSelectionButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                createFromSelectionButtonActionPerformed(evt);
            }
        });

        showStartingPointButton.setFont(showStartingPointButton.getFont().deriveFont(showStartingPointButton.getFont().getStyle() | java.awt.Font.BOLD));
        org.openide.awt.Mnemonics.setLocalizedText(showStartingPointButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.showStartingPointButton.text")); // NOI18N
        showStartingPointButton.setFocusable(false);
        showStartingPointButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        showStartingPointButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                showStartingPointButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(convertStartingPointButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.convertStartingPointButton.text_1")); // NOI18N
        convertStartingPointButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        convertStartingPointButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                convertStartingPointButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(selectItemsButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.selectItemsButton.text")); // NOI18N
        selectItemsButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        selectItemsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                selectItemsButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(createFromCavityButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.createFromCavityButton.text")); // NOI18N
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
                            .addGroup(startingPointPanelLayout.createSequentialGroup()
                                .addComponent(showStartingPointButton)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addComponent(convertStartingPointButton))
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
                .addGap(10, 10, 10))
        );
        startingPointPanelLayout.setVerticalGroup(
            startingPointPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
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
                    .addComponent(showStartingPointButton)))
        );

        channelSettingsPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.channelSettingsPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(dynamicTunnelLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.dynamicTunnelLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(outputDirectoriesLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.outputDirectoriesLabel.text")); // NOI18N

        jScrollPane2.setViewportView(outputDirectoriesTextPane);

        org.openide.awt.Mnemonics.setLocalizedText(approximationNumberLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.approximationNumberLabel.text")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(minProbeRadiusLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.minProbeRadiusLabel.text")); // NOI18N

        minProbeRadiusSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                minProbeRadiusChanged(evt);
            }
        });

        clusteringThresholdSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                clusteringThresholdChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(clusteringThresholdLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.clusteringThresholdLabel.text")); // NOI18N
        clusteringThresholdLabel.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.clusteringThresholdLabel.toolTipText")); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(shellDepthLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.shellDepthLabel.text")); // NOI18N

        shellDepthSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                shellDepthChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(shellRadiusLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.shellRadiusLabel.text")); // NOI18N
        shellRadiusLabel.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.shellRadiusLabel.toolTipText")); // NOI18N

        shellRadiusSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                shellRadiusChanged(evt);
            }
        });

        approximationNumberCombo.setModel(new javax.swing.DefaultComboBoxModel<>(new Integer[] { 1, 4, 6, 8, 12, 20 }));
        approximationNumberCombo.setSelectedItem(12);
        approximationNumberCombo.addItemListener(new java.awt.event.ItemListener() {
            public void itemStateChanged(java.awt.event.ItemEvent evt) {
                approximationNumberComboItemStateChanged(evt);
            }
        });

        javax.swing.GroupLayout caverComputationSettingsLayout = new javax.swing.GroupLayout(caverComputationSettings);
        caverComputationSettings.setLayout(caverComputationSettingsLayout);
        caverComputationSettingsLayout.setHorizontalGroup(
            caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(caverComputationSettingsLayout.createSequentialGroup()
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(minProbeRadiusLabel)
                    .addComponent(shellDepthLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 86, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(approximationNumberLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(approximationNumberCombo, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(minProbeRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(shellDepthSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(19, 19, 19)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(clusteringThresholdLabel)
                    .addComponent(shellRadiusLabel))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(caverComputationSettingsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(clusteringThresholdSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(shellRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE))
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
                .addGap(0, 0, 0))
        );

        org.openide.awt.Mnemonics.setLocalizedText(outputDirButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.outputDirButton.text")); // NOI18N
        outputDirButton.setMargin(new java.awt.Insets(2, 7, 2, 7));
        outputDirButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                outputDirButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(dynamicFromFrameLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.dynamicFromFrameLabel.text")); // NOI18N

        dynamicFromFrameSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));
        dynamicFromFrameSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                dynamicFromFrameSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(dynamicToFrameLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.dynamicToFrameLabel.text")); // NOI18N

        dynamicSparsitySpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));
        dynamicSparsitySpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                dynamicSparsitySpinnerStateChanged(evt);
            }
        });

        dynamicToFrameSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));
        dynamicToFrameSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                dynamicToFrameSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(saveVisualizationCheckBox, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.saveVisualizationCheckBox.text")); // NOI18N
        saveVisualizationCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveVisualizationCheckBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(dynamicSparsityLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.dynamicSparsityLabel.text")); // NOI18N

        javax.swing.GroupLayout dynamicTunnelComputationPanelLayout = new javax.swing.GroupLayout(dynamicTunnelComputationPanel);
        dynamicTunnelComputationPanel.setLayout(dynamicTunnelComputationPanelLayout);
        dynamicTunnelComputationPanelLayout.setHorizontalGroup(
            dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(dynamicTunnelComputationPanelLayout.createSequentialGroup()
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(saveVisualizationCheckBox)
                    .addGroup(dynamicTunnelComputationPanelLayout.createSequentialGroup()
                        .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(dynamicFromFrameLabel)
                            .addComponent(dynamicSparsityLabel))
                        .addGap(33, 33, 33)
                        .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(dynamicFromFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                            .addComponent(dynamicSparsitySpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE))
                        .addGap(18, 18, 18)
                        .addComponent(dynamicToFrameLabel)
                        .addGap(55, 55, 55)
                        .addComponent(dynamicToFrameSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)))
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
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(dynamicTunnelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(dynamicSparsitySpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(dynamicSparsityLabel))
                .addGap(4, 4, 4)
                .addComponent(saveVisualizationCheckBox)
                .addGap(0, 0, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout channelSettingsPanelLayout = new javax.swing.GroupLayout(channelSettingsPanel);
        channelSettingsPanel.setLayout(channelSettingsPanelLayout);
        channelSettingsPanelLayout.setHorizontalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(channelSettingsSeparator)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, channelSettingsPanelLayout.createSequentialGroup()
                        .addComponent(outputDirectoriesLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(jScrollPane2)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(outputDirButton)
                        .addContainerGap())
                    .addComponent(caverComputationSettings, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(channelSettingsPanelLayout.createSequentialGroup()
                        .addComponent(dynamicTunnelLabel)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addComponent(dynamicTunnelComputationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
            .addComponent(computationIncludedItemsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        channelSettingsPanelLayout.setVerticalGroup(
            channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, channelSettingsPanelLayout.createSequentialGroup()
                .addGap(0, 0, 0)
                .addComponent(dynamicTunnelLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(dynamicTunnelComputationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(channelSettingsSeparator, javax.swing.GroupLayout.PREFERRED_SIZE, 2, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(caverComputationSettings, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(computationIncludedItemsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(channelSettingsPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(outputDirectoriesLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 23, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(outputDirButton)))
        );

        startingPointOptimizationPanel.setBorder(javax.swing.BorderFactory.createTitledBorder(javax.swing.BorderFactory.createEtchedBorder(), org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.startingPointOptimizationPanel.border.title"), javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION, javax.swing.border.TitledBorder.DEFAULT_POSITION, new java.awt.Font("Tahoma", 1, 11), Color.CAVER_DARK_BLUE)); // NOI18N

        org.openide.awt.Mnemonics.setLocalizedText(maxDistanceLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.maxDistanceLabel.text")); // NOI18N

        maxDistanceSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                maxDistanceSpinnerStateChanged(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(desiredRadiusLabel, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.desiredRadiusLabel.text")); // NOI18N
        desiredRadiusLabel.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.desiredRadiusLabel.toolTipText")); // NOI18N

        desiredRadiusSpinner.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                desiredRadiusSpinnerStateChanged(evt);
            }
        });

        javax.swing.GroupLayout startingPointOptimizationPanelLayout = new javax.swing.GroupLayout(startingPointOptimizationPanel);
        startingPointOptimizationPanel.setLayout(startingPointOptimizationPanelLayout);
        startingPointOptimizationPanelLayout.setHorizontalGroup(
            startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointOptimizationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(maxDistanceLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(maxDistanceSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(desiredRadiusLabel)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(desiredRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, 69, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
        startingPointOptimizationPanelLayout.setVerticalGroup(
            startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(startingPointOptimizationPanelLayout.createSequentialGroup()
                .addGroup(startingPointOptimizationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(desiredRadiusLabel)
                    .addComponent(desiredRadiusSpinner, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(maxDistanceLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 21, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(maxDistanceSpinner))
                .addGap(0, 0, 0))
        );

        computeChannelsButton.setBackground(Color.CAVER_ORANGE);
        computeChannelsButton.setFont(computeChannelsButton.getFont().deriveFont(computeChannelsButton.getFont().getStyle() | java.awt.Font.BOLD));
        org.openide.awt.Mnemonics.setLocalizedText(computeChannelsButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.computeChannelsButton.text")); // NOI18N
        computeChannelsButton.setFocusable(false);
        computeChannelsButton.setMargin(new java.awt.Insets(2, 5, 2, 5));
        computeChannelsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                computeChannelsButtonActionPerformed(evt);
            }
        });

        saveConfigurationButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/save.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(saveConfigurationButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.saveConfigurationButton.text")); // NOI18N
        saveConfigurationButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.saveConfigurationButton.toolTipText")); // NOI18N
        saveConfigurationButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveConfigurationButtonActionPerformed(evt);
            }
        });

        loadConfigurationButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/structure_open.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(loadConfigurationButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.loadConfigurationButton.text")); // NOI18N
        loadConfigurationButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.loadConfigurationButton.toolTipText")); // NOI18N
        loadConfigurationButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                loadConfigurationButtonActionPerformed(evt);
            }
        });

        loadConfigurationFromTunnelResultButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/resources/copy.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(loadConfigurationFromTunnelResultButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.loadConfigurationFromTunnelResultButton.text")); // NOI18N
        loadConfigurationFromTunnelResultButton.setToolTipText(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.loadConfigurationFromTunnelResultButton.toolTipText")); // NOI18N
        loadConfigurationFromTunnelResultButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                loadConfigurationFromTunnelResultButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(advancedSettingsCheckBox, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.advancedSettingsCheckBox.text")); // NOI18N
        advancedSettingsCheckBox.setMargin(new java.awt.Insets(1, 3, 0, 0));
        advancedSettingsCheckBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                advancedSettingsCheckBoxActionPerformed(evt);
            }
        });

        importButton.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(importButton, org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.importButton.text")); // NOI18N
        importButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                importButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout channelComputationPanelLayout = new javax.swing.GroupLayout(channelComputationPanel);
        channelComputationPanel.setLayout(channelComputationPanelLayout);
        channelComputationPanelLayout.setHorizontalGroup(
            channelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(startingPointPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(startingPointOptimizationPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(channelSettingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, channelComputationPanelLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(computeChannelsButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(importButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 41, Short.MAX_VALUE)
                .addComponent(saveConfigurationButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(loadConfigurationButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(loadConfigurationFromTunnelResultButton)
                .addContainerGap())
            .addGroup(channelComputationPanelLayout.createSequentialGroup()
                .addComponent(advancedSettingsCheckBox)
                .addGap(0, 0, Short.MAX_VALUE))
        );
        channelComputationPanelLayout.setVerticalGroup(
            channelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(channelComputationPanelLayout.createSequentialGroup()
                .addComponent(advancedSettingsCheckBox)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(startingPointPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(startingPointOptimizationPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(2, 2, 2)
                .addComponent(channelSettingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(channelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(loadConfigurationButton, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addComponent(saveConfigurationButton, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addGroup(channelComputationPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                        .addComponent(computeChannelsButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(importButton))
                    .addComponent(loadConfigurationFromTunnelResultButton, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE))
                .addGap(14, 14, 14))
        );

        startingPointPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.startingPointPanel.AccessibleContext.accessibleName")); // NOI18N
        channelSettingsPanel.getAccessibleContext().setAccessibleName(org.openide.util.NbBundle.getMessage(TunnelTopComponent.class, "TunnelTopComponent.channelSettingsPanel.AccessibleContext.accessibleName")); // NOI18N

        channelComputationScrollPane.setViewportView(channelComputationPanel);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(channelComputationScrollPane, javax.swing.GroupLayout.Alignment.TRAILING)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(channelComputationScrollPane, javax.swing.GroupLayout.Alignment.TRAILING)
        );
    }// </editor-fold>//GEN-END:initComponents

    private void computeChannelsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_computeChannelsButtonActionPerformed
        compute();
    }//GEN-LAST:event_computeChannelsButtonActionPerformed

    private void showStartingPointButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_showStartingPointButtonActionPerformed
        if (siteController.isCurrentSiteVisible()) {
            siteController.setCurrentSiteVisible(false);
            renderManager.hideBindingSite(getSelectedStructure());
            showStartingPointButton.setText("Show Starting Point");
        } else {
            siteController.setCurrentSiteVisible(true);
            renderManager.showBindingSite(getSelectedStructure());
            showStartingPointButton.setText("Hide Starting Point");
        }
    }//GEN-LAST:event_showStartingPointButtonActionPerformed

    private void zCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_zCoordSpinnerStateChanged
        haveToRecompute = true;
        if (!programmaticPositionChange) {
            Vector3f pos = getAbsolutePosition();
            siteController.setCurrentSiteAbsolutePosition(pos);
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), pos);
        }
    }//GEN-LAST:event_zCoordSpinnerStateChanged

    private void yCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_yCoordSpinnerStateChanged
        haveToRecompute = true;
        if (!programmaticPositionChange) {
            Vector3f pos = getAbsolutePosition();
            siteController.setCurrentSiteAbsolutePosition(pos);
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), pos);
        }
    }//GEN-LAST:event_yCoordSpinnerStateChanged

    private void xCoordSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_xCoordSpinnerStateChanged
        haveToRecompute = true;
        if (!programmaticPositionChange) {
            Vector3f pos = getAbsolutePosition();
            siteController.setCurrentSiteAbsolutePosition(pos);
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), pos);
        }
    }//GEN-LAST:event_xCoordSpinnerStateChanged

    private void addItemButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_addItemButtonActionPerformed
        NewBindingSiteItemDialog dialog = new NewBindingSiteItemDialog(WindowManager.getDefault().getMainWindow(), true, getSelectedStructure());
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            for (StructureElement item : dialog.getItems()) {
                addBindingSiteItem(item);
            }
        }
    }//GEN-LAST:event_addItemButtonActionPerformed

    private void restoreItemsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_restoreItemsButtonActionPerformed
        Site site = getSelectedBindingSite().clone();
        siteController.setCurrentSite(site);
        siteController.setLastUsedSite(lastStructure, site);
    }//GEN-LAST:event_restoreItemsButtonActionPerformed

    private void siteComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_siteComboBoxActionPerformed
        if (programmaticBindingSiteChange) {
            return;
        }
        
        // if a binding site is selected
        if (siteComboBox.getSelectedItem() != null) {
            // copy of selected binding site is set as current
            Site site = getSelectedBindingSite().clone();
            siteController.setCurrentSite(site);
            siteController.setLastUsedSite(getSelectedStructure(), site);
            // TODO comment
            updateSelectedIncludedResidues();
            if (siteController.isCurrentSiteVisible()) {
                //renderManager.hideBindingSite(getSelectedStructure());
                renderManager.showBindingSite(getSelectedStructure());
            }
        }
    }//GEN-LAST:event_siteComboBoxActionPerformed

    private void bindingSiteItemsPanelComponentRemoved(java.awt.event.ContainerEvent evt) {//GEN-FIRST:event_bindingSiteItemsPanelComponentRemoved
        haveToRecompute = true;
    }//GEN-LAST:event_bindingSiteItemsPanelComponentRemoved

    private void bindingSiteItemsPanelComponentAdded(java.awt.event.ContainerEvent evt) {//GEN-FIRST:event_bindingSiteItemsPanelComponentAdded
        haveToRecompute = true;
    }//GEN-LAST:event_bindingSiteItemsPanelComponentAdded

    private void createFromSelectionButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_createFromSelectionButtonActionPerformed
        SelectionToActiveSiteDialog dialog = new SelectionToActiveSiteDialog(selectionController.getSelections().get(0));
        dialog.setVisible(true);
        if (dialog.getReturnStatus() == 1) {
            Site bs = dialog.getSelection().toSite(dialog.getStructure());
            if (!bs.isEmpty()) {
                siteController.addSite(dialog.getStructure(), bs);
                setSelectedBindingSite(bs);
            }
        }
    }//GEN-LAST:event_createFromSelectionButtonActionPerformed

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

    private void saveConfigurationButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveConfigurationButtonActionPerformed
        updateBindingSiteSettings();
        
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        fileChooser.addChoosableFileFilter(new FileNameExtensionFilter("Text files (.txt)", "txt"));
        int result = fileChooser.showDialog(null, "Select File");
        if (result == JFileChooser.APPROVE_OPTION) {
            try {
                File selectedFile = FileUtilities.ensureExtension(fileChooser.getSelectedFile(), ".txt");

                if (!FileUtilities.canWrite(selectedFile)) {
                    return;
                }

                if (FileUtilities.rewriteFileConfirm(selectedFile)) {
                    Caver3CalculationSettingsBuilder.write(selectedFile, caverParams);
                }
            } catch (IOException ex) {
                log.error("Saving configuration failed", ex);
            }
        }
    }//GEN-LAST:event_saveConfigurationButtonActionPerformed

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
                } catch (IOException ex) {
                    log.error(ex);
                }
            }
        }
    }//GEN-LAST:event_loadConfigurationButtonActionPerformed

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

    private void advancedSettingsCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_advancedSettingsCheckBoxActionPerformed
        advancedSettings = advancedSettingsCheckBox.isSelected();
        refresh();
    }//GEN-LAST:event_advancedSettingsCheckBoxActionPerformed

    private void itemsRadioButtonItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_itemsRadioButtonItemStateChanged
        if (itemsRadioButton.isSelected()) {
            // restore binding site items
            Site site = siteController.getCurrentSite();
            site.addItems(getBindingSiteItems());
            // prevents switching to absolute position GUI when site is empty
            forceUseBindingSiteItemsGUI = site.isEmpty();
            siteController.recalculateCurrentSitePosition();
            forceUseBindingSiteItemsGUI = false;
            // define binding site using items
            useBindingSiteItemsGUI();
            // update gizmo position
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), site.getPosition());
        }
    }//GEN-LAST:event_itemsRadioButtonItemStateChanged

    private void absoluteRadioButtonItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_absoluteRadioButtonItemStateChanged
        if (absoluteRadioButton.isSelected()) {
            // remove all items from site definition
            Site site = siteController.getCurrentSite();
            site.removeItems();
            // define binding site using position
            useBindingSiteAbsolutePositionGUI();
            // update gizmo position
            renderManager.updateBindingSiteGizmoPosition(getSelectedStructure(), site.getPosition());
        }
    }//GEN-LAST:event_absoluteRadioButtonItemStateChanged

    private void maxDistanceSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_maxDistanceSpinnerStateChanged
        caverParams.setMaxDistance(getPreciseDoubleValue(maxDistanceSpinner));
    }//GEN-LAST:event_maxDistanceSpinnerStateChanged

    private void desiredRadiusSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_desiredRadiusSpinnerStateChanged
        caverParams.setDesiredRadius(getPreciseDoubleValue(desiredRadiusSpinner));
    }//GEN-LAST:event_desiredRadiusSpinnerStateChanged

    private void dynamicToFrameSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_dynamicToFrameSpinnerStateChanged
        caverParams.setEndFrame(getEndFrame());
    }//GEN-LAST:event_dynamicToFrameSpinnerStateChanged

    private void dynamicSparsitySpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_dynamicSparsitySpinnerStateChanged
        caverParams.setSparsity(getSparsity());
    }//GEN-LAST:event_dynamicSparsitySpinnerStateChanged

    private void dynamicFromFrameSpinnerStateChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_dynamicFromFrameSpinnerStateChanged
        caverParams.setStartFrame(getStartFrame());
    }//GEN-LAST:event_dynamicFromFrameSpinnerStateChanged

    private void outputDirButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_outputDirButtonActionPerformed
        final JFileChooser chooser;
        chooser = new JFileChooser(FileUtilities.CAVER_HOME_FOLDER);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select Output Directory...");

        int returnVal = chooser.showOpenDialog(null);

        if (returnVal == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();

            if (!FileUtilities.canWrite(file)) {
                outputDirectoriesTextPane.setBackground(Color.red);
                return;
            }

            outputDirectoriesTextPane.setBackground(Color.white);
            outputDirectoriesTextPane.setText(file.getPath());
        }
    }//GEN-LAST:event_outputDirButtonActionPerformed

    private void approximationNumberComboItemStateChanged(java.awt.event.ItemEvent evt) {//GEN-FIRST:event_approximationNumberComboItemStateChanged
        caverParams.setApproximationNumber(getApproximation());
        haveToRecompute = true;
    }//GEN-LAST:event_approximationNumberComboItemStateChanged

    private void shellRadiusChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_shellRadiusChanged
        caverParams.setShellRadius(getPreciseDoubleValue(shellRadiusSpinner));
        haveToRecompute = true;
    }//GEN-LAST:event_shellRadiusChanged

    private void shellDepthChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_shellDepthChanged
        caverParams.setShellDepth(getPreciseDoubleValue(shellDepthSpinner));
        haveToRecompute = true;
    }//GEN-LAST:event_shellDepthChanged

    private void clusteringThresholdChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_clusteringThresholdChanged
        caverParams.setClusteringThreshold(getPreciseDoubleValue(clusteringThresholdSpinner));
        //haveToRecompute = false;
    }//GEN-LAST:event_clusteringThresholdChanged

    private void minProbeRadiusChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_minProbeRadiusChanged
        caverParams.setMinProbeRadius(getPreciseDoubleValue(minProbeRadiusSpinner));
        haveToRecompute = true;
    }//GEN-LAST:event_minProbeRadiusChanged

    private void importButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_importButtonActionPerformed
        Functions.importCaver3Results(lastStructure);
    }//GEN-LAST:event_importButtonActionPerformed

    private void saveVisualizationCheckBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveVisualizationCheckBoxActionPerformed
        caverParams.setSaveVisualization(saveVisualizationCheckBox.isSelected());
        haveToRecompute = true;
    }//GEN-LAST:event_saveVisualizationCheckBoxActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JRadioButton absoluteRadioButton;
    private javax.swing.JButton addItemButton;
    private javax.swing.JCheckBox advancedSettingsCheckBox;
    private javax.swing.JComboBox<Integer> approximationNumberCombo;
    private javax.swing.JLabel approximationNumberLabel;
    private javax.swing.JPanel bindingSiteItemsPanel;
    private javax.swing.JScrollPane bindingSiteItemsScrollPane;
    private javax.swing.JLabel bindingSiteLabel;
    private javax.swing.JPanel caverComputationSettings;
    private javax.swing.JPanel channelComputationPanel;
    private javax.swing.JScrollPane channelComputationScrollPane;
    private javax.swing.JPanel channelSettingsPanel;
    private javax.swing.JSeparator channelSettingsSeparator;
    private javax.swing.JLabel clusteringThresholdLabel;
    private javax.swing.JSpinner clusteringThresholdSpinner;
    private cz.caver.gui.controls.ComputationIncludedItemsPanel computationIncludedItemsPanel;
    private javax.swing.JButton computeChannelsButton;
    private javax.swing.JButton convertStartingPointButton;
    private javax.swing.JButton createFromCavityButton;
    private javax.swing.JButton createFromSelectionButton;
    private javax.swing.JLabel desiredRadiusLabel;
    private javax.swing.JSpinner desiredRadiusSpinner;
    private javax.swing.JLabel dynamicFromFrameLabel;
    private javax.swing.JSpinner dynamicFromFrameSpinner;
    private javax.swing.JLabel dynamicSparsityLabel;
    private javax.swing.JSpinner dynamicSparsitySpinner;
    private javax.swing.JLabel dynamicToFrameLabel;
    private javax.swing.JSpinner dynamicToFrameSpinner;
    private javax.swing.JPanel dynamicTunnelComputationPanel;
    private javax.swing.JLabel dynamicTunnelLabel;
    private javax.swing.JButton importButton;
    private javax.swing.JRadioButton itemsRadioButton;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JButton loadConfigurationButton;
    private javax.swing.JButton loadConfigurationFromTunnelResultButton;
    private javax.swing.JLabel maxDistanceLabel;
    private javax.swing.JSpinner maxDistanceSpinner;
    private javax.swing.JLabel minProbeRadiusLabel;
    private javax.swing.JSpinner minProbeRadiusSpinner;
    private javax.swing.JButton outputDirButton;
    private javax.swing.JLabel outputDirectoriesLabel;
    private javax.swing.JTextPane outputDirectoriesTextPane;
    private javax.swing.JButton restoreItemsButton;
    private javax.swing.JButton saveConfigurationButton;
    private javax.swing.JCheckBox saveVisualizationCheckBox;
    private javax.swing.JButton selectItemsButton;
    private javax.swing.JLabel shellDepthLabel;
    private javax.swing.JSpinner shellDepthSpinner;
    private javax.swing.JLabel shellRadiusLabel;
    private javax.swing.JSpinner shellRadiusSpinner;
    private javax.swing.JButton showStartingPointButton;
    private javax.swing.JComboBox<Site> siteComboBox;
    private javax.swing.ButtonGroup startingPointButtonGroup;
    private javax.swing.JPanel startingPointOptimizationPanel;
    private javax.swing.JPanel startingPointPanel;
    private javax.swing.JLabel xCoordLabel;
    private javax.swing.JSpinner xCoordSpinner;
    private javax.swing.JLabel yCoordLabel;
    private javax.swing.JSpinner yCoordSpinner;
    private javax.swing.JLabel zCoordLabel;
    private javax.swing.JSpinner zCoordSpinner;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        // better to version settings since initial version as advocated at
        // http://wiki.apidesign.org/wiki/PropertyFiles
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        String version = p.getProperty("version");
    }

    @Override
    protected void componentOpened() {
        super.componentOpened();
        SystemAction.get(TunnelComputationToggleAction.class).setBooleanState(true);
        
        Structure structure = getSelectedStructure();
        if (structure != null) {
            structureSelected(structure);
        }
        
        refresh();
    }

    @Override
    protected void componentActivated() {
        // reloads current settigs from Caver3 folder
//        File file = new File(Caver3.CAVER_3_HOME_FOLDER + File.separator + Caver3.CONFIG_FILE);
//        if (file.exists()) {
//            reloadCaver3Config(file);
//        }
    }

    @Override
    protected void componentClosed() {
        super.componentClosed();
        SystemAction.get(TunnelComputationToggleAction.class).setBooleanState(false);
        
        Structure structure = getSelectedStructure();
        if (structure != null) {
            structureDeselected(structure);
        }
    }
    
    @Override
    public void siteAdded(Site site) {
        refresh();
    }

    @Override
    public void siteRemoved(Site site) {
        
    }
    
    @Override
    public void currentSiteChanged(Site site) {
        // ignore site change events when closed
        if (!isOpened() || structureController.getActiveDataItemsCount() != 1) {
            return;
        }
        
        log.debug("currentSiteChanged: " + site + ", " + site.getDescription());
        if (!site.isEmpty() || forceUseBindingSiteItemsGUI) {
            // automatically swhich to binding site items when there are some
            if (!itemsRadioButton.isSelected()) {
                useBindingSiteItemsGUI();
            }
            refreshBindingSiteItemsPanel();
            selectItemsButton.setEnabled(true);
            // enable restore button if site has changed
            Site orignal = getSelectedBindingSite();
            if (orignal != null) {
                boolean changed = !areEqualSiteItems(getSelectedBindingSite(), site);
                restoreItemsButton.setEnabled(changed);
            }
        } else {
            // automatically swhich to absolute position when site items were cleared
            if (!absoluteRadioButton.isSelected()) {
                useBindingSiteAbsolutePositionGUI();
            }
        }
        setAbsolutePosition(site.getPosition());
    }

    private boolean areEqualSiteItems(Site s1, Site s2) {
        return CollectionUtils.isEqualCollection(s1.getAtoms(), s2.getAtoms())
                && CollectionUtils.isEqualCollection(s1.getResidues(), s2.getResidues());
    }
    
    private void initNumberSpinner(JSpinner spinner, double min, double max, double value) {
        SpinnerNumberModel numModel = new SpinnerNumberModel(value, min, max, 0.1);
        spinner.setModel(numModel);
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.###########"));
        enableImmediateValidation(spinner);
    }

    public void enableImmediateValidation(JSpinner spinner) {
        NumberEditor editor = (NumberEditor) spinner.getEditor();
        NumberFormatter formatter = (NumberFormatter) editor.getTextField().getFormatter();
        formatter.setCommitsOnValidEdit(true);
    }

    private double getPreciseDoubleValue(JSpinner spinner) throws NumberFormatException {
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) spinner.getEditor();
        BigDecimal bd = new BigDecimal(editor.getTextField().getText());

        if (Math.abs(bd.doubleValue() - (Double) spinner.getValue()) > 1e-3) {
            throw new NumberFormatException("Values doesn't correspond!");
        }
        
        return bd.doubleValue();
    }

    @Override
    public void selectionAdded(GlobalSelection selection) {
        if (startingPointPanel.isEnabled()) {
            createFromSelectionButton.setEnabled(true);
        }
    }

    @Override
    public void selectionRemoved(GlobalSelection selection) {
        if (selectionController.getSelections().isEmpty()) {
            createFromSelectionButton.setEnabled(false);
        }
    }

    @Override
    public void selectionPropertiesChanged(GlobalSelection selection) {
        // no reaction
    }

    @Override
    public void onWorkspaceSaveStarted() {
        // nothing
    }

    @Override
    public void onWorkspaceSaveFinished() {
        // nothing
    }

    @Override
    public void onWorkspaceLoadStarted() {
        loading = true;
    }

    @Override
    public void onWorkspaceLoadFinished() {
        loading = false;
        SwingUtilities.invokeLater(this::refresh);
    }

    @Override
    public void activeTunnelSetsChanged() {
        // no reaction
    }

    private void caverParamsPropertyChanged(PropertyChangeEvent evt) {
        if (!isOpened() || structureController.getActiveDataItemsCount() != 1) {
            return;
        }
        
        log.debug("propertyChange: " + evt);
        
        boolean dynamic = getSelectedStructure().isDynamic();
        int lastFrame = getSelectedStructure().getSnapshotCount();
        Caver3Params.Property p = Caver3Params.Property.valueOf(evt.getPropertyName());
        
        switch (p) {
            case minProbeRadius:
                minProbeRadiusSpinner.setValue(caverParams.getMinProbeRadius());
                break;
            case maxDistance:
                maxDistanceSpinner.setValue(caverParams.getMaxDistance());
                break;
            case desiredRadius:
                desiredRadiusSpinner.setValue(caverParams.getDesiredRadius());
                break;
            case approximationNumber:
                approximationNumberCombo.setSelectedItem(caverParams.getApproximationNumber());
                break;
            case clusteringThreshold:
                clusteringThresholdSpinner.setValue(caverParams.getClusteringThreshold());
                break;
            case shellDepth:
                shellDepthSpinner.setValue(caverParams.getShellDepth());
                break;
            case shellRadius:
                shellRadiusSpinner.setValue(caverParams.getShellRadius());
                break;
            case preferredTargetDir:
                outputDirectoriesTextPane.setText(caverParams.getPreferredTargetDir().getPath());
                break;
            case startFrame:
                int startFrame = MathUtilities.clamp(caverParams.getStartFrame(), 1, lastFrame);
                dynamicFromFrameSpinner.setValue(dynamic ? startFrame : 1);
                break;
            case endFrame:
                int endFrame = MathUtilities.clamp(caverParams.getEndFrame(), 1, lastFrame);
                dynamicToFrameSpinner.setValue(dynamic ? endFrame : 1);
                break;
            case sparsity:
                int sparsity = caverParams.getSparsity();
                dynamicSparsitySpinner.setValue(dynamic ? sparsity : 1);
                break;
            case saveVisualization:
                saveVisualizationCheckBox.setSelected(caverParams.getSaveVisualization());
                break;
            case includedResidueTypes:
                computationIncludedItemsPanel.setIncludedResidueTypes(caverParams.getIncludedResidueTypes());
                break;
            case excludedResidueTypes:
                computationIncludedItemsPanel.setExcludedResidueTypes(caverParams.getExcludedResidueTypes());
                break;
            case excludedResidues:
                computationIncludedItemsPanel.setExcludedResidues(caverParams.getExcludedResidues());
                break;
            case excludedAtoms:
                computationIncludedItemsPanel.setExcludedAtoms(caverParams.getExcludedAtoms().stream()
                        .map(i -> i.toString()).collect(Collectors.toSet()));
                break;
        }
    }
    
    private void loadCaverParams() {
        // binding site
        if (!caverParams.getStartingResidues().isEmpty()
                || !caverParams.getStartingAtoms().isEmpty()) {
            Structure structure = getSelectedStructure();
            
            Set<Residue> residues = StructureHelper.findResidues(structure, caverParams.getStartingResidues());
            Set<Atom> atoms = StructureHelper.findAtoms(structure, caverParams.getStartingAtoms().stream()
                    .map(i -> i.toString()).collect(Collectors.toSet()));
            
            Site site = findSite(structure, residues, atoms);
            if (site != null) {
                // set found site
                Site copy = site.clone();
                siteController.setCurrentSite(copy);
                siteController.setLastUsedSite(structure, copy);
            } else {
                // add new site
                site = new Site(structure, SiteSource.CUSTOM);
                site.setResidues(new ArrayList<>(residues));
                site.setAtoms(new ArrayList<>(atoms));
                siteController.addSite(structure, site);
                // set the site
                Site copy = site.clone();
                siteController.setCurrentSite(copy);
                siteController.setLastUsedSite(structure, copy);
            }
        }
        
        boolean dynamic = getSelectedStructure().isDynamic();
        
        // numeric parameters
        minProbeRadiusSpinner.setValue(caverParams.getMinProbeRadius());
        maxDistanceSpinner.setValue(caverParams.getMaxDistance());
        desiredRadiusSpinner.setValue(caverParams.getDesiredRadius());
        approximationNumberCombo.setSelectedItem(caverParams.getApproximationNumber());
        clusteringThresholdSpinner.setValue(caverParams.getClusteringThreshold());
        shellDepthSpinner.setValue(caverParams.getShellDepth());
        shellRadiusSpinner.setValue(caverParams.getShellRadius());
        dynamicSparsitySpinner.setValue(dynamic ? caverParams.getSparsity() : 1);
        saveVisualizationCheckBox.setSelected(caverParams.getSaveVisualization());
        outputDirectoriesTextPane.setText(caverParams.getPreferredTargetDir().getPath());
        
        // included/excluded residues/atoms
        if (!caverParams.getIncludedResidueTypes().isEmpty()) {
            computationIncludedItemsPanel.setIncludedResidueTypes(caverParams.getIncludedResidueTypes());
        } else {
            computationIncludedItemsPanel.setExcludedResidueTypes(caverParams.getExcludedResidueTypes());
            computationIncludedItemsPanel.setExcludedResidues(caverParams.getExcludedResidues());
        }
        computationIncludedItemsPanel.setExcludedAtoms(caverParams.getExcludedAtoms().stream()
                .map(i -> i.toString()).collect(Collectors.toSet()));
    }
    
    private Site findSite(Structure structure, Set<Residue> residues, Set<Atom> atoms) {
        List<Site> sites = siteController.getSites(structure);
        
        for (Site s : sites) {
            if (CollectionUtils.isEqualCollection(s.getResidues(), residues)
                    && CollectionUtils.isEqualCollection(s.getAtoms(), atoms)) {
                return s;
            }
        }
        
        return null;
    }
    
}
