package com.caversoft.color.gui;

import com.caversoft.color.Color;
import com.caversoft.color.ColorController;
import com.caversoft.color.ColorListener;
import com.caversoft.color.ColorProfile;
import com.caversoft.color.ColorScheme;
import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringGlobalType;
import com.caversoft.color.ColoringGroup;
import com.caversoft.color.ColoringType;
import com.caversoft.color.UserColorSchemeException;
import com.caversoft.color.settings.ColorsOptionsPanelController;
import com.caversoft.color.strategy.ColoringStrategy;
import com.caversoft.color.strategy.ColoringStrategyParameter;
import com.caversoft.configuration.Configuration;
import com.caversoft.core.gui.BatchComboBoxModel;
import com.caversoft.core.gui.IconUtils;
import com.caversoft.core.gui.TextListCellRenderer;
import com.caversoft.core.gui.dialog.AbstractDialog;
import com.caversoft.core.gui.dialog.Dialogs;
import com.caversoft.core.utilities.file.FileUtilities;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.Insets;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.UIManager;
import javax.swing.plaf.LabelUI;
import one.util.streamex.StreamEx;
import org.apache.commons.lang3.StringUtils;
import org.openide.util.Lookup;

/**
 * Default Coloring panel describes interface of basic work with color schemes.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Henrich Lauko
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class DefaultColoringPanel extends ColoringPanel implements ColorListener {

    /**
     * Coloring group representing activation of all available controller's
     * coloring groups.
     */
    protected final ColoringGroup ALL_COLORING_GROUP = () -> "All";
    /**
     * Log.
     */
    protected Logger log = Logger.getLogger((getClass().getName()));
    /**
     * Combo box model for all colorables.
     */
    protected DefaultComboBoxModel<Colorable> colorablesModel;
    /**
     * Combo box model for all registered rendering strategies.
     */
    private DefaultComboBoxModel<ColoringGroup> coloringGroupsModel;
    /**
     * Combo box model for all registered coloring types.
     */
    private DefaultComboBoxModel<ColoringType> coloringTypesModel;
    /**
     * Combo box model for all registered coloring types.
     */
    private DefaultComboBoxModel<ColoringStrategy> coloringStrategiesModel;
    /**
     * Combo box model for all registered coloring types.
     */
    private BatchComboBoxModel<ColorScheme> colorSchemesModel;
    /**
     * Global coloring type.
     */
    protected ColoringGlobalType coloringGlobalType;
    /**
     * Configuration.
     */
    protected Configuration configuration;
    /**
     * Coloring strategy parameters with their components.
     */
    protected List<ColoringStrategyParameterComponent<?>> parameters;
    /**
     * Coloring strategy parameter component factories.
     */
    private static Map<Class<?>, ColoringStrategyParameterComponentFactory> parameterComponentFactories = new HashMap<>();

    /**
     * Enables to add a component factory for a coloring strategy parameter
     * type.
     *
     * @param <P> coloring strategy parameter type
     * @param clazz a {@code class} object of a coloring strategy parameter
     * @param factory component factory
     */
    public static <P extends ColoringStrategyParameter<?>> void addParameterComponentFactory(
            Class<P> clazz, ColoringStrategyParameterComponentFactory factory) {
        // add coloring strategy parameter component factory
        parameterComponentFactories.put(clazz, factory);
    }

    /**
     * Creates initial default coloring panel11
     *
     * @param name of the panel
     * @param controller global manager of colors
     * @param position position relative to other coloring panels
     * @param globalType global coloring type associated with the panel
     */
    public DefaultColoringPanel(String name, ColorController controller, int position, ColoringGlobalType globalType) {
        super(controller, position);

        coloringGroupsModel = new DefaultComboBoxModel<>();
        coloringTypesModel = new DefaultComboBoxModel<>();
        coloringStrategiesModel = new DefaultComboBoxModel<>();
        colorSchemesModel = new BatchComboBoxModel<>();
        colorablesModel = new DefaultComboBoxModel<>();

        coloringGlobalType = globalType;

        configuration = Lookup.getDefault().lookup(Configuration.class);

        parameters = new ArrayList<>();

        initComponents();
        setName(name);

        TextListCellRenderer<ColoringGroup> renderer = new TextListCellRenderer<>(ColoringGroup::getName);
        // TODO test this on Ubuntu
        renderer.setUI((LabelUI) UIManager.getDefaults().getUI(renderer));
        coloringGroupComboBox.setRenderer(renderer);
        coloredElementsPanel = colorPanel;

        // refresh coloring groups and react to events - this will also do nothing :D
        refreshColoringGroups(false);
        // refresh coloring strategies and react to events - this will also refresh strategy and scheme combox
        refreshColoringStrategies(true);
        // refreshes color labels and parameters and disables controls
        refresh();

        init();
    }

    private void init() {
        colorController.addColorListener(this);
    }

    /**
     * Refreshes graphical interface to default state.
     */
    protected void refresh() {
        refreshColorLabels();
        refreshParameters();
        refreshMessage();
        if (colorController.hasActiveColorProfiles()) {
            setGUIEnabled(true);
        } else {
            setGUIEnabled(false);
        }
    }

    private void updateComboBoxesFromActiveProfile() {
        if (!colorController.hasActiveColorProfiles()) {
            return;
        }

        // Get the first active profile (or the one for active colorable)
        ColorProfile activeProfile = null;
        Colorable activeColorable = colorController.getActiveColorable();
        if (activeColorable != null) {
            Set<ColorProfile> profiles = colorController.getColorProfiles(activeColorable);
            if (profiles != null && !profiles.isEmpty()) {
                activeProfile = profiles.stream()
                        .filter(p -> colorController.getActiveColorProfiles().contains(p))
                        .findFirst()
                        .orElse(profiles.iterator().next());
            }
        }

        if (activeProfile == null) {
            activeProfile = colorController.getActiveColorProfiles().iterator().next();
        }

        // Temporarily disable event reactions to avoid loops
        // Ensure reactToEvents is false during ALL combo updates
        boolean wasReacting = reactToEvents;
        reactToEvents = false;
        try {
            // Update the combo boxes to match the active profile
            ColoringType activeType = activeProfile.getColoringType();
            ColoringStrategy activeStrategy = activeProfile.getColoringStrategy();
            ColorScheme activeScheme = activeProfile.getActiveScheme();

            // Update all combos here
            if (!activeType.equals(coloringTypesModel.getSelectedItem())) {
                coloringTypesModel.setSelectedItem(activeType);
                refreshColoringStrategies(false); // Pass false to not react
            }

            if (!activeStrategy.equals(coloringStrategiesModel.getSelectedItem())) {
                coloringStrategiesModel.setSelectedItem(activeStrategy);
                refreshColorSchemes(false); // Pass false to not react
            }

            if (activeScheme != null && !activeScheme.equals(colorSchemesModel.getSelectedItem())) {
                colorSchemesModel.setSelectedItem(activeScheme);
            }
        } finally {
            reactToEvents = wasReacting; // Restore original state
        }
    }

    protected void refreshColoringGroups(boolean withReaction) {
        reactToEvents = false;

        coloringGroupsModel.removeAllElements();

        List<ColoringGroup> groups = colorController.getColoringGroups().stream()
                .sorted(Comparator.comparing(ColoringGroup::getName))
                .collect(Collectors.toList());
        if (groups.size() > 1) {
            coloringGroupsModel.addElement(ALL_COLORING_GROUP);
        }

        if (withReaction) {
            // in this case the selection of the first strategy will also refresh schema combobox (and apply the last active schema)
            reactToEvents = true;
        }
        for (ColoringGroup group : groups) {
            coloringGroupsModel.addElement(group);
        }

        reactToEvents = true;
    }

    protected void refreshColoringTypes(boolean withReaction) {
        reactToEvents = false;

        coloringTypesModel.removeAllElements();

        Set<ColoringGroup> groups = getSelectedColoringGroups();

        if (withReaction) {
            // in this case the selection of the first strategy will also refresh schema combobox (and apply the last active schema)
            reactToEvents = true;
        }
        for (ColoringType type : colorController.getColoringTypes(groups)) {
            coloringTypesModel.addElement(type);
        }

        reactToEvents = true;
    }

    /**
     * Returns coloring groups selected in coloring groups combo box.
     *
     * @return selected coloring groups
     */
    protected Set<ColoringGroup> getSelectedColoringGroups() {
        ColoringGroup group = (ColoringGroup) coloringGroupsModel.getSelectedItem();

        Set<ColoringGroup> groups;
        if (group == ALL_COLORING_GROUP) {
            groups = colorController.getColoringGroups();
        } else {
            groups = Collections.singleton(group);
        }

        return groups;
    }

    /**
     * Refreshes coloring strategies to default state. This method refreshes
     * also coloring types.
     */
    protected void refreshColoringStrategies(boolean withReaction) {
        reactToEvents = false; // we dont need to react to event while removing

        coloringStrategiesModel.removeAllElements();

        Set<ColoringGroup> groups = getSelectedColoringGroups();
        ColoringType type = (ColoringType) coloringTypesModel.getSelectedItem();

        if (type == null) {
            type = colorController.getDefaultColoringType(groups);
        }

        if (withReaction) {
            // in this case the selection of the first strategy will also refresh schema combobox (and apply the current active scheme)
            reactToEvents = true;
        }

        List<ColoringStrategy> coloringStrategies = colorController.getColoringStrategies(groups, type);
        for (ColoringStrategy cs : coloringStrategies) {
            coloringStrategiesModel.addElement(cs);
        }

        reactToEvents = true;
    }

    protected abstract void applyCurrentSettingsToAll(boolean activeOnly);

    protected void resetColoring() {
        colorController.applyColorScheme(saveChangedScheme());
    }

    /**
     * Refresh coloring schemes to default state
     */
    @Override
    protected void refreshColorSchemes(boolean withReaction) {
        String selection = null;
        if (keepColorChanges() && getCurrentColorScheme() != null) {
            selection = getCurrentColorScheme().getName();
        }

        reactToEvents = false; // we dont need to react to event while removing
        colorSchemesModel.removeAllElements();

        if (withReaction) {
            // in this case the selection of the first strategy will also apply the last active scheme
            reactToEvents = true;
        }
        ColoringStrategy cs = (ColoringStrategy) coloringStrategiesModel.getSelectedItem();
        Collection<ColorScheme> schemes = schemeManager.getColorSchemes(cs);
        if (schemes != null) {
            colorSchemesModel.addElements(schemes);
        } else {
            refreshColorLabels();
        }

        reactToEvents = true;

        if (keepColorChanges() && selection != null) {
            ColorScheme selectionScheme = schemeManager.getColorScheme(getCurrentColoringStrategy(), selection);
            if (selectionScheme != null) {
                colorSchemesModel.setSelectedItem(selectionScheme);
            } else {
                setKeepColorChanges(false);
                colorSchemesModel.setSelectedItem(getCurrentStrategyDefaultColorScheme());
                colorSchemeComboBoxActionPerformed(null);
            }
        }
        refresh();
    }

    protected void refreshMessage() {
        Colorable colorable = colorController.getActiveColorable();
        if (colorable != null) {
            ColoringStrategy cs = getCurrentColoringStrategy();
            Optional<String> warning = cs.getWarning(colorable);
            if (warning.isPresent()) {
                messageLabel.setIcon(IconUtils.getWarningIcon());
                messageLabel.setText(warning.get());
            }
            messageLabel.setVisible(warning.isPresent());
        } else {
            messageLabel.setVisible(false);
        }
    }

    private ColorScheme getCurrentStrategyDefaultColorScheme() {
        ColoringStrategy strategy = getCurrentColoringStrategy();
        return schemeManager.getDefaultColorScheme(strategy);
    }

    @Override
    protected void setGUIEnabled(boolean enabled) {
        colorByLabel.setEnabled(enabled);
        colorLabel.setEnabled(enabled);
        colorPanel.setEnabled(enabled);
        if (colorSchemesModel.getSize() > 0) {
            colorSchemeComboBox.setEnabled(enabled);
            schemeLabel.setEnabled(enabled);
            resetColorSchemeButton.setEnabled(enabled);
            saveColorSchemeButton.setEnabled(enabled);
            deleteButton.setEnabled(schemeManager.isUserColorScheme(getCurrentColorScheme()));
            exportButton.setEnabled(enabled);
        } else {
            colorSchemeComboBox.setEnabled(false);
            schemeLabel.setEnabled(false);
            resetColorSchemeButton.setEnabled(false);
            saveColorSchemeButton.setEnabled(false);
            deleteButton.setEnabled(false);
            exportButton.setEnabled(false);
        }
        colorScrollPane.setEnabled(enabled);
        colorToolBarPanel.setEnabled(enabled);
        coloringStrategyComboBox.setEnabled(enabled);
        coloringTypeComboBox.setEnabled(enabled);
        colorableComboBox.setEnabled(enabled);
        coloringGroupComboBox.setEnabled(enabled);
        importButton.setEnabled(enabled);
        applyToActiveButton.setEnabled(enabled);
        applyToAllButton.setEnabled(enabled);
    }

    @Override
    public ColoringStrategy getCurrentColoringStrategy() {
        return (ColoringStrategy) coloringStrategiesModel.getSelectedItem();
    }

    @Override
    protected void loadGUIFromProfile(ColorProfile profile) {
        if (profile == null) {
            // FIXME a brute way to prevent NPE 
            return;
        }

        ColoringStrategy activeStrategy = profile.getColoringStrategy();
        ColorScheme activeScheme = profile.getActiveScheme();
        ColoringGroup activeGroup = profile.getColoringGroup();
        ColoringType activeType = profile.getColoringType();

        // select coloring group
        reactToEvents = false;
        if (colorController.getActiveColorProfiles().size() > 1) {
            coloringGroupsModel.setSelectedItem(ALL_COLORING_GROUP);
        } else {
            coloringGroupsModel.setSelectedItem(activeGroup);
        }
        refreshColoringTypes(false);

        // select coloring type
        reactToEvents = false;
        coloringTypesModel.setSelectedItem(activeType);
        refreshColoringStrategies(false);

        // select coloring strategy
        reactToEvents = false;
        coloringStrategiesModel.setSelectedItem(activeStrategy);
        refreshColorSchemes(false);

        // select coloring scheme
        reactToEvents = false;
        colorSchemesModel.setSelectedItem(activeScheme);

        reactToEvents = true;
    }

    @Override
    protected ColorScheme getCurrentColorScheme() {
        return (ColorScheme) colorSchemesModel.getSelectedItem();
    }

    @Override
    public void colorableAdded(Colorable colorable) {
        refresh();
    }

    @Override
    public void colorableRemoved(Colorable colorable) {
        refresh();
    }

    @Override
    public void activeColorableChanged(Colorable colorable) {
        colorableComboBox.setSelectedItem(colorable);
        refresh();
    }

    @Override
    public void coloringChanged(ColoringGlobalType globalType) {
        if (reactToEvents) {
            // Update combo boxes to reflect the actual active strategy
            updateComboBoxesFromActiveProfile();

            refreshColorLabels();
            refreshParameters();
        }
    }

    @Override
    public void coloringGroupRegistered() {
        refreshColoringGroups(false);
    }

    private ColorScheme saveChangedScheme() {
        reactToEvents = false;
        // a new scheme - the one that evoked an event
        ColorScheme scheme = getCurrentColorScheme();
        if (scheme == null) {
            // handles events during innitializations
            return null;
        }
        ColoringStrategy strategy = colorController.getColoringStrategy(scheme.getColoringTypeName(), scheme.getColoringStrategyName());

        // check for ambiguos colors - in such case ignore saving
        if (anyCurrentColorAmbigious(strategy)) {
            return scheme;
        }

        if (ColorsOptionsPanelController.getAskIfSaveScheme()) {
            boolean schemeChanged = false;
            // check all active profiles 
            for (ColorProfile profile : colorController.getActiveColorProfiles()) {
                if (profile.isSchemeChanged()) {
                    schemeChanged = true;
                    // inform profile that we have noticed
                    profile.setSchemeChanged(false);
                }
            }

            if (schemeChanged) {
                SchemeWarningDialog dialog = new SchemeWarningDialog("The current scheme was changed. Do you want to save changes?");
                dialog.setVisible(true);
                if (dialog.getReturnStatus() == AbstractDialog.RET_OK) {
                    saveCurrentScheme(strategy);
                }
                ColorsOptionsPanelController.setAskIfSaveScheme(!dialog.dontShowAgain());
            }
        }
        reactToEvents = true;
        return scheme;
    }

    protected void refreshParameters() {
        Colorable colorable = colorController.getActiveColorable();
        if (colorable == null) {
            // hide settings if no colorable active
            settingsPanel.setVisible(false);
            return;
        }

        ColoringStrategy cs = getCurrentColoringStrategy();
        if (cs != null) {
            List<ColoringStrategyParameter<?>> params = cs.getParameters();

            // remove all components except apply button
            Stream.of(settingsPanel.getComponents())
                    .filter(c -> c != applySettingsButton)
                    .forEach(settingsPanel::remove);

            settingsPanel.setVisible(!params.isEmpty());

            // clear visible parameter components
            parameters.clear();

            for (ColoringStrategyParameter<?> p : params) {
                ColoringStrategyParameterComponentFactory factory = parameterComponentFactories.get(p.getClass());
                if (factory != null) {
                    // create and add new parameter component
                    ColoringStrategyParameterComponent<?> cspc = factory.newComponent(p);
                    addParameterComponent(p.getName(), cspc.getComponent());
                    // set current parameter value
                    Object value = getParameter(cs, p);
                    if (value == null) {
                        // ambigious parameters when multiple color profiles are active
                        value = p.getDefaultValue();
                    }
                    cspc.setValue(value);
                    // add to current parameters
                    parameters.add(cspc);
                } else {
                    log.log(Level.SEVERE, "Component factory for parameter {0} of type {1} not found",
                            new Object[]{p.getName(), p.getClass().getName()});
                }
            }
        }
    }

    private void addParameterComponent(String name, Component c) {
        int nextRow = settingsPanel.getComponentCount();

        int top = nextRow > 0 ? 4 : 0;

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = nextRow;
        gbc.anchor = GridBagConstraints.BASELINE_TRAILING;
        gbc.insets = new Insets(top, 0, 0, 0);

        settingsPanel.add(new JLabel(name + ":"), gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.BASELINE;
        gbc.insets = new Insets(top, 5, 0, 0);

        settingsPanel.add(c, gbc);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        colorToolBarPanel = new javax.swing.JPanel();
        colorLabel = new javax.swing.JLabel();
        colorByLabel = new javax.swing.JLabel();
        coloringTypeComboBox = new javax.swing.JComboBox<>();
        coloringStrategyComboBox = new javax.swing.JComboBox<>();
        schemeLabel = new javax.swing.JLabel();
        colorSchemeComboBox = new javax.swing.JComboBox<>();
        resetColorSchemeButton = new javax.swing.JButton();
        saveColorSchemeButton = new javax.swing.JButton();
        deleteButton = new javax.swing.JButton();
        importButton = new javax.swing.JButton();
        exportButton = new javax.swing.JButton();
        whatLabel = new javax.swing.JLabel();
        coloringGroupComboBox = new javax.swing.JComboBox<>();
        jLabel1 = new javax.swing.JLabel();
        colorableLabel = new javax.swing.JLabel();
        colorableComboBox = new javax.swing.JComboBox<>();
        applyToAllButton = new javax.swing.JButton();
        applyToActiveButton = new javax.swing.JButton();
        colorScrollPane = new javax.swing.JScrollPane();
        colorPanel = new javax.swing.JPanel();
        settingsPanel = new javax.swing.JPanel();
        applySettingsButton = new javax.swing.JButton();
        messageLabel = new javax.swing.JLabel();

        setName(""); // NOI18N

        colorToolBarPanel.setBorder(javax.swing.BorderFactory.createEtchedBorder());
        colorToolBarPanel.setMinimumSize(new java.awt.Dimension(500, 118));

        colorLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(colorLabel, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.colorLabel.text")); // NOI18N

        colorByLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(colorByLabel, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.colorByLabel.text")); // NOI18N

        coloringTypeComboBox.setModel(coloringTypesModel);
        coloringTypeComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                coloringTypeComboBoxActionPerformed(evt);
            }
        });

        coloringStrategyComboBox.setModel(coloringStrategiesModel);
        coloringStrategyComboBox.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.coloringStrategyComboBox.toolTipText")); // NOI18N
        coloringStrategyComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                coloringStrategyComboBoxActionPerformed(evt);
            }
        });

        schemeLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(schemeLabel, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.schemeLabel.text")); // NOI18N

        colorSchemeComboBox.setModel(colorSchemesModel);
        colorSchemeComboBox.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.colorSchemeComboBox.toolTipText")); // NOI18N
        colorSchemeComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                colorSchemeComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(resetColorSchemeButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.resetColorSchemeButton.text")); // NOI18N
        resetColorSchemeButton.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.resetColorSchemeButton.toolTipText")); // NOI18N
        resetColorSchemeButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        resetColorSchemeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                resetColorSchemeButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(saveColorSchemeButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.saveColorSchemeButton.text")); // NOI18N
        saveColorSchemeButton.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.saveColorSchemeButton.toolTipText")); // NOI18N
        saveColorSchemeButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        saveColorSchemeButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveColorSchemeButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(deleteButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.deleteButton.text")); // NOI18N
        deleteButton.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.deleteButton.toolTipText")); // NOI18N
        deleteButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        deleteButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                deleteButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(importButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.importButton.text")); // NOI18N
        importButton.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.importButton.toolTipText")); // NOI18N
        importButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        importButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                importButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(exportButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.exportButton.text")); // NOI18N
        exportButton.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.exportButton.toolTipText")); // NOI18N
        exportButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        exportButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                exportButtonActionPerformed(evt);
            }
        });

        whatLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(whatLabel, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.whatLabel.text")); // NOI18N
        whatLabel.setMinimumSize(new java.awt.Dimension(30, 14));

        coloringGroupComboBox.setModel(coloringGroupsModel);
        coloringGroupComboBox.setToolTipText(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.coloringGroupComboBox.toolTipText")); // NOI18N
        coloringGroupComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                coloringGroupComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(jLabel1, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.jLabel1.text")); // NOI18N

        colorableLabel.setFont(new java.awt.Font("Tahoma", 1, 11)); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(colorableLabel, StringUtils.capitalize(coloringGlobalType.toString().toLowerCase()) + ":");
        colorableLabel.setMinimumSize(new java.awt.Dimension(70, 14));

        colorableComboBox.setModel(colorablesModel);
        colorableComboBox.setMaximumSize(new java.awt.Dimension(41, 28));
        colorableComboBox.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                colorableComboBoxActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(applyToAllButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.applyToAllButton.text")); // NOI18N
        applyToAllButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        applyToAllButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                applyToAllButtonActionPerformed(evt);
            }
        });

        org.openide.awt.Mnemonics.setLocalizedText(applyToActiveButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.applyToActiveButton.text")); // NOI18N
        applyToActiveButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        applyToActiveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                applyToActiveButtonActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout colorToolBarPanelLayout = new javax.swing.GroupLayout(colorToolBarPanel);
        colorToolBarPanel.setLayout(colorToolBarPanelLayout);
        colorToolBarPanelLayout.setHorizontalGroup(
            colorToolBarPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(colorToolBarPanelLayout.createSequentialGroup()
                .addGap(5, 5, 5)
                .addGroup(colorToolBarPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(colorToolBarPanelLayout.createSequentialGroup()
                        .addComponent(colorableLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(6, 6, 6)
                        .addComponent(colorableComboBox, 0, 109, Short.MAX_VALUE)
                        .addGap(5, 5, 5)
                        .addComponent(whatLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(6, 6, 6)
                        .addComponent(coloringGroupComboBox, 0, 110, Short.MAX_VALUE)
                        .addGap(6, 6, 6)
                        .addComponent(jLabel1)
                        .addGap(0, 0, 0)
                        .addComponent(applyToAllButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(applyToActiveButton))
                    .addGroup(colorToolBarPanelLayout.createSequentialGroup()
                        .addComponent(colorLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(coloringTypeComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(colorByLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(coloringStrategyComboBox, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                    .addGroup(colorToolBarPanelLayout.createSequentialGroup()
                        .addComponent(schemeLabel)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(colorSchemeComboBox, 0, 173, Short.MAX_VALUE)
                        .addGap(6, 6, 6)
                        .addComponent(resetColorSchemeButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(saveColorSchemeButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(deleteButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(exportButton)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(importButton)))
                .addGap(5, 5, 5))
        );
        colorToolBarPanelLayout.setVerticalGroup(
            colorToolBarPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(colorToolBarPanelLayout.createSequentialGroup()
                .addGap(4, 4, 4)
                .addGroup(colorToolBarPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
                    .addComponent(jLabel1)
                    .addComponent(colorableLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(colorableComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(whatLabel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(coloringGroupComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(applyToAllButton)
                    .addComponent(applyToActiveButton))
                .addGap(5, 5, 5)
                .addGroup(colorToolBarPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(colorLabel)
                    .addComponent(coloringTypeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(colorByLabel)
                    .addComponent(coloringStrategyComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(4, 4, 4)
                .addGroup(colorToolBarPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(schemeLabel)
                    .addComponent(colorSchemeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(importButton)
                    .addComponent(exportButton)
                    .addComponent(deleteButton)
                    .addComponent(saveColorSchemeButton)
                    .addComponent(resetColorSchemeButton))
                .addGap(5, 5, 5))
        );

        colorScrollPane.setBorder(null);

        colorPanel.setBackground(Color.WHITE.toColor());
        colorPanel.setLayout(new javax.swing.BoxLayout(colorPanel, javax.swing.BoxLayout.Y_AXIS));
        colorScrollPane.setViewportView(colorPanel);

        settingsPanel.setBorder(javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createEmptyBorder(5, 0, 0, 0), javax.swing.BorderFactory.createCompoundBorder(javax.swing.BorderFactory.createTitledBorder(org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.settingsPanel.border.insideBorder.outsideBorder.title")), javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5)))); // NOI18N
        java.awt.GridBagLayout settingsPanelLayout = new java.awt.GridBagLayout();
        settingsPanelLayout.columnWidths = new int[] {0, 70, 0};
        settingsPanel.setLayout(settingsPanelLayout);

        org.openide.awt.Mnemonics.setLocalizedText(applySettingsButton, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.applySettingsButton.text")); // NOI18N
        applySettingsButton.setMargin(new java.awt.Insets(2, 6, 2, 6));
        applySettingsButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                applySettingsButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridheight = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.LAST_LINE_END;
        gridBagConstraints.weightx = 1.0;
        settingsPanel.add(applySettingsButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(messageLabel, org.openide.util.NbBundle.getMessage(DefaultColoringPanel.class, "DefaultColoringPanel.messageLabel.text")); // NOI18N
        messageLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 5, 5, 5));

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(colorToolBarPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(settingsPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(colorScrollPane)
            .addComponent(messageLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(colorToolBarPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(5, 5, 5)
                .addComponent(messageLabel)
                .addGap(0, 0, 0)
                .addComponent(colorScrollPane, javax.swing.GroupLayout.DEFAULT_SIZE, 115, Short.MAX_VALUE)
                .addGap(0, 0, 0)
                .addComponent(settingsPanel, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
    }// </editor-fold>//GEN-END:initComponents

    private void coloringGroupComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_coloringGroupComboBoxActionPerformed
        if (reactToEvents) {
            // handle changes
            Set<ColoringGroup> groups = getSelectedColoringGroups();
            // set active rendering stratgies - it will also refresh active color profiles
            colorController.setActiveColoringGroups(groups);
            // update GUI
            if (groups.size() == 1) {
                ColorProfile profile = colorController.getColorProfile(
                        groups.stream().findAny().get(),
                        colorController.getActiveColorable());
                loadGUIFromProfile(profile);
            } else {
                refreshColoringTypes(true);
            }
            // after refreshing set current coloring strategy to controller
            colorController.applyColoringStrategy(getCurrentColoringStrategy());
            if (colorSchemesModel.getSize() > 0) {
                deleteButton.setEnabled(schemeManager.isUserColorScheme(getCurrentColorScheme()));
            }
        }
    }//GEN-LAST:event_coloringGroupComboBoxActionPerformed

    /**
     * Opens dialog for exporting of color schemes and handle export.
     *
     * @param evt event
     */
    private void exportButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_exportButtonActionPerformed
        ColoringStrategy strategy = getCurrentColoringStrategy();

        // check color profiles for ambigious colors
        if (anyCurrentColorAmbigious(strategy)) {
            JOptionPane.showMessageDialog(null,
                    "Cannot export color scheme with ambigious colors.",
                    "Coloring", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileFilter(new XMLFilter());

        while ((fileChooser.showSaveDialog(null) != JFileChooser.CANCEL_OPTION)) {
            // check if the file already exists
            if (FileUtilities.rewriteFileConfirm(fileChooser.getSelectedFile())) {
                String suffix = ".xml";
                File exportFile = fileChooser.getSelectedFile();
                String name = exportFile.getName().indexOf(".") > 0
                        ? exportFile.getName().substring(0, exportFile.getName().indexOf(".")) : exportFile.getName();

                if (!exportFile.getAbsolutePath().endsWith(suffix)) {
                    exportFile = new File(exportFile + suffix);
                }

                Colorable colorable = colorController.getActiveColorable();
                ColorProfile profile = colorController.getActiveColorProfiles().stream()
                        .findAny().get();

                Map<Integer, Color> colors = strategy.exportColors(colorable, profile);

                try {
                    schemeManager.exportScheme(name, strategy, colors, exportFile);
                } catch (UserColorSchemeException ex) {
                    Dialogs.showMessageDialog(ex.getMessage(), JOptionPane.ERROR_MESSAGE);
                }
                return;
            }
        }
    }//GEN-LAST:event_exportButtonActionPerformed

    /**
     * Opens dialog for importing of color schemes and handle import.
     *
     * Uses project XSD to verify the correctness of XML.
     *
     * In the case the import will overwrite some current user schemes, user
     * will be asked to confirm action.
     *
     * @param evt event
     */
    private void importButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_importButtonActionPerformed
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new XMLFilter());

        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fc.getSelectedFile();

            List<ColorScheme> imported = schemeManager.importSchemes(file);

            refreshColorSchemes(false);
            try {
                schemeManager.saveUserColorSchemes();
            } catch (UserColorSchemeException ex) {
                Dialogs.showMessageDialog(ex.getMessage(), JOptionPane.ERROR_MESSAGE);
            }

            if (imported.size() == 1) {
                ColoringType type = colorController.getColoringType(imported.get(0).getColoringTypeName());
                ColoringStrategy strategy = colorController.getColoringStrategy(type, imported.get(0).getColoringStrategyName());
                coloringTypesModel.setSelectedItem(type);
                coloringStrategiesModel.setSelectedItem(strategy);
                colorSchemeComboBox.setSelectedItem(imported.get(0));
            }
        }
    }//GEN-LAST:event_importButtonActionPerformed

    /**
     * Deletes selected scheme in combo box
     *
     * @param evt
     */
    private void deleteButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_deleteButtonActionPerformed
        if (deleteCurrentScheme()) {
            //            refreshColorSchemes();
            colorSchemesModel.setSelectedItem(getCurrentStrategyDefaultColorScheme());
            deleteButton.setEnabled(false);
        }
    }//GEN-LAST:event_deleteButtonActionPerformed

    /**
     * Saves selected scheme in combo box
     *
     * @param evt
     */
    private void saveColorSchemeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveColorSchemeButtonActionPerformed
        String name = saveCurrentScheme();
        if (name != null) {
            ColorScheme scheme = schemeManager.getColorScheme(getCurrentColoringStrategy(), name);
            colorSchemesModel.setSelectedItem(scheme);
        }
    }//GEN-LAST:event_saveColorSchemeButtonActionPerformed

    /**
     * Reset all modifications of color schemes
     *
     * @param evt
     */
    private void resetColorSchemeButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_resetColorSchemeButtonActionPerformed
        resetColoring();
    }//GEN-LAST:event_resetColorSchemeButtonActionPerformed

    /**
     * Synchronize actions between panels with controller
     *
     * @param evt
     */
    private void colorSchemeComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_colorSchemeComboBoxActionPerformed
        if (reactToEvents) {
            if (colorablesModel.getSelectedItem() != null && colorSchemesModel.getSize() > 0) {
                colorController.applyColorScheme(saveChangedScheme());
                refreshColorLabels();
                deleteButton.setEnabled(schemeManager.isUserColorScheme(getCurrentColorScheme()));
            }
        }
    }//GEN-LAST:event_colorSchemeComboBoxActionPerformed

    /**
     * Synchronize actions between panels with controller
     *
     * @param evt
     */
    private void coloringStrategyComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_coloringStrategyComboBoxActionPerformed
        if (reactToEvents) {
            // handle changes before refreshing present elements to avoid concurent modification
            saveChangedScheme();
            // all currently active color profiles are set to chosen coloring strategy
            colorController.applyColoringStrategy(getCurrentColoringStrategy());
            if (coloringStrategiesModel.getSize() > 0) {
                // refresh present elements
                refreshPresentElements();
                refreshColorSchemes(reactToEvents);
            }
        }
    }//GEN-LAST:event_coloringStrategyComboBoxActionPerformed

    private void coloringTypeComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_coloringTypeComboBoxActionPerformed
        if (reactToEvents) {
            // refresh coloring strategies
            refreshColoringStrategies(reactToEvents);
        }
    }//GEN-LAST:event_coloringTypeComboBoxActionPerformed

    private void colorableComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_colorableComboBoxActionPerformed
        activateColorable((Colorable) colorablesModel.getSelectedItem());
        if (colorController.hasActiveColorProfiles()) {
            loadGUIFromProfile(colorController.getActiveColorProfiles().iterator().next());
        }
        refresh();
    }//GEN-LAST:event_colorableComboBoxActionPerformed

    private void applyToActiveButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_applyToActiveButtonActionPerformed
        applyCurrentSettingsToAll(true);
    }//GEN-LAST:event_applyToActiveButtonActionPerformed

    private void applyToAllButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_applyToAllButtonActionPerformed
        applyCurrentSettingsToAll(false);
    }//GEN-LAST:event_applyToAllButtonActionPerformed

    private void applySettingsButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_applySettingsButtonActionPerformed
        Map<ColoringStrategyParameter<?>, Object> params = StreamEx.of(parameters)
                .toMap(p -> p.getParameter(), p -> p.getValue());

        colorController.setColoringStrategyParameters(
                getCurrentColoringStrategy(), getSelectedColoringGroups(), params);
    }//GEN-LAST:event_applySettingsButtonActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton applySettingsButton;
    private javax.swing.JButton applyToActiveButton;
    private javax.swing.JButton applyToAllButton;
    private javax.swing.JLabel colorByLabel;
    private javax.swing.JLabel colorLabel;
    private javax.swing.JPanel colorPanel;
    private javax.swing.JComboBox<ColorScheme> colorSchemeComboBox;
    private javax.swing.JScrollPane colorScrollPane;
    private javax.swing.JPanel colorToolBarPanel;
    private javax.swing.JComboBox<Colorable> colorableComboBox;
    private javax.swing.JLabel colorableLabel;
    private javax.swing.JComboBox<ColoringGroup> coloringGroupComboBox;
    private javax.swing.JComboBox<ColoringStrategy> coloringStrategyComboBox;
    private javax.swing.JComboBox<ColoringType> coloringTypeComboBox;
    private javax.swing.JButton deleteButton;
    private javax.swing.JButton exportButton;
    private javax.swing.JButton importButton;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel messageLabel;
    private javax.swing.JButton resetColorSchemeButton;
    private javax.swing.JButton saveColorSchemeButton;
    private javax.swing.JLabel schemeLabel;
    private javax.swing.JPanel settingsPanel;
    private javax.swing.JLabel whatLabel;
    // End of variables declaration//GEN-END:variables
}
