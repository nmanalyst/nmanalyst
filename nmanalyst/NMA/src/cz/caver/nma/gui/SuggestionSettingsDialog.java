package cz.caver.nma.gui;

import cz.caver.nma.computation.SuggestionSettings;
import cz.caver.nma.computation.SuggestionSettings.AlgorithmMode;
import cz.caver.nma.model.ModeTrajectory;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * Dialog for configuring mode combination suggestion settings.
 *
 * <p>
 * Allows the user to select an algorithm mode and configure advanced options
 * for the Automatic mode.</p>
 */
public class SuggestionSettingsDialog extends JDialog {

    // ==================== Result ====================
    /**
     * Whether the user clicked Run (true) or Cancel (false).
     */
    private boolean confirmed = false;

    /**
     * The settings configured by the user.
     */
    private SuggestionSettings result = null;

    // ==================== UI Components ====================
    // Algorithm mode radio buttons
    private JRadioButton radioAutomatic;
    private JRadioButton radioCalphaOnly;
    private JRadioButton radioFullSidechain;
    private ButtonGroup algorithmModeGroup;

    // Advanced options panel (visible only for Automatic mode)
    private JPanel advancedPanel;

    // Spinners for advanced options
    private JSpinner spinnerCumulativeContribution;
    private JSpinner spinnerSphereCoverage;
    private JSpinner spinnerTangentiality;

    // Buttons
    private JButton buttonRun;
    private JButton buttonCancel;
    private JButton buttonResetDefaults;

    // Experimental options
    private JCheckBox checkboxUseKabsch;

    // Experimental options - Kabsch neighbor count
    private JSpinner spinnerKabschNeighbors;
    private JLabel labelKabschNeighbors;

    // ==================== Constructor ====================
    /**
     * Creates a new settings dialog.
     *
     * @param parent Parent frame (can be null)
     * @param initialSettings Initial settings to populate the dialog
     */
    public SuggestionSettingsDialog(Frame parent, SuggestionSettings initialSettings) {
        super(parent, "Suggest Mode Combination: Settings", true);  // Modal dialog

        if (initialSettings == null) {
            initialSettings = SuggestionSettings.defaults();
        }

        initComponents();
        layoutComponents();              // ← Move this BEFORE populateFromSettings
        setupListeners();
        populateFromSettings(initialSettings);  // ← Now advancedPanel exists

        pack();
        setMinimumSize(new Dimension(420, 320));
        setLocationRelativeTo(parent);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    // ==================== Public Methods ====================
    /**
     * Shows the dialog and returns the configured settings.
     *
     * @return The configured settings, or null if cancelled
     */
    public SuggestionSettings showDialog() {
        setVisible(true);  // Blocks until dialog is closed
        return confirmed ? result : null;
    }

    /**
     * Returns whether the dialog was confirmed (Run clicked).
     */
    public boolean isConfirmed() {
        return confirmed;
    }

    // ==================== Initialization ====================
    private void initComponents() {
        // Algorithm mode radio buttons with tooltip indicators
        radioAutomatic = new JRadioButton("Automatic (recommended) ⓘ");
        radioCalphaOnly = new JRadioButton("Cα-only (approximate, fast) ⓘ");
        radioFullSidechain = new JRadioButton("Full side-chain (precise, slower) ⓘ");

        algorithmModeGroup = new ButtonGroup();
        algorithmModeGroup.add(radioAutomatic);
        algorithmModeGroup.add(radioCalphaOnly);
        algorithmModeGroup.add(radioFullSidechain);

        // Tooltips for algorithm modes
        radioAutomatic.setToolTipText(
                "<html>Smart tiered approach: screens all modes quickly with Cα atoms,<br>"
                + "then refines top modes with full side-chain computation.<br>"
                + "Falls back to full computation if Cα coverage is insufficient.</html>");
        radioCalphaOnly.setToolTipText(
                "<html>Uses only backbone Cα atoms for overlap computation.<br>"
                + "Very fast but may miss side-chain contributions.</html>");
        radioFullSidechain.setToolTipText(
                "<html>Uses all atoms including side chains.<br>"
                + "Most accurate but slower for large mode sets.</html>");

        // Advanced options spinners
        SpinnerNumberModel cumulativeModel = new SpinnerNumberModel(80, 50, 99, 5);
        spinnerCumulativeContribution = new JSpinner(cumulativeModel);
        ((JSpinner.DefaultEditor) spinnerCumulativeContribution.getEditor()).getTextField().setColumns(4);

        SpinnerNumberModel coverageModel = new SpinnerNumberModel(50, 30, 80, 5);
        spinnerSphereCoverage = new JSpinner(coverageModel);
        ((JSpinner.DefaultEditor) spinnerSphereCoverage.getEditor()).getTextField().setColumns(4);

        SpinnerNumberModel tangentialityModel = new SpinnerNumberModel(0.20, 0.10, 0.50, 0.05);
        spinnerTangentiality = new JSpinner(tangentialityModel);
        JSpinner.NumberEditor tangEditor = new JSpinner.NumberEditor(spinnerTangentiality, "0.00");
        spinnerTangentiality.setEditor(tangEditor);
        tangEditor.getTextField().setColumns(4);

        // Buttons
        buttonRun = new JButton("Run");
        buttonCancel = new JButton("Cancel");
        buttonResetDefaults = new JButton("Reset to Defaults");

        // Experimental options
        checkboxUseKabsch = new JCheckBox("Use Kabsch algorithm for trajectory (experimental)");
        checkboxUseKabsch.setSelected(ModeTrajectory.isUseKabschForTrajectory());
        checkboxUseKabsch.setToolTipText(
                "<html><b>Experimental: Kabsch SVD alignment</b><br><br>"
                + "Uses Kabsch algorithm instead of CombinatorialExtensions<br>"
                + "for side-chain rebuilding during trajectory computation.<br><br>"
                + "Enable this to compare trajectory visualization between<br>"
                + "the two alignment methods.<br><br>"
                + "<i>Default: OFF (uses proven CE algorithm)</i></html>");

        // Kabsch neighbor count spinner
        SpinnerNumberModel neighborModel = new SpinnerNumberModel(
                ModeTrajectory.DEFAULT_NEIGHBOR_SPAN, // initial value
                ModeTrajectory.MIN_NEIGHBOR_SPAN, // min (1 = 3 atoms)
                ModeTrajectory.MAX_NEIGHBOR_SPAN, // max (4 = 9 atoms)
                1);                                     // step
        spinnerKabschNeighbors = new JSpinner(neighborModel);
        spinnerKabschNeighbors.setValue(ModeTrajectory.getKabschNeighborSpan());
        ((JSpinner.DefaultEditor) spinnerKabschNeighbors.getEditor()).getTextField().setColumns(3);

        // Make Run the default button
        getRootPane().setDefaultButton(buttonRun);
    }

    private void layoutComponents() {
        setLayout(new BorderLayout(10, 10));

        // Main content panel with padding
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBorder(BorderFactory.createEmptyBorder(15, 15, 10, 15));

        // Algorithm mode panel
        JPanel algorithmPanel = new JPanel();
        algorithmPanel.setLayout(new BoxLayout(algorithmPanel, BoxLayout.Y_AXIS));
        algorithmPanel.setBorder(BorderFactory.createTitledBorder("Algorithm"));
        algorithmPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        radioAutomatic.setAlignmentX(Component.LEFT_ALIGNMENT);
        radioCalphaOnly.setAlignmentX(Component.LEFT_ALIGNMENT);
        radioFullSidechain.setAlignmentX(Component.LEFT_ALIGNMENT);

        algorithmPanel.add(radioAutomatic);
        algorithmPanel.add(Box.createVerticalStrut(3));
        algorithmPanel.add(radioCalphaOnly);
        algorithmPanel.add(Box.createVerticalStrut(3));
        algorithmPanel.add(radioFullSidechain);

        contentPanel.add(algorithmPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // Advanced options panel
        advancedPanel = new JPanel();
        advancedPanel.setLayout(new BoxLayout(advancedPanel, BoxLayout.Y_AXIS));
        advancedPanel.setBorder(BorderFactory.createTitledBorder("Advanced Options (Automatic mode)"));
        advancedPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Mode selection section
        JPanel modeSelectionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));

        String cumulativeTooltip
                = "<html><b>Cumulative contribution</b><br><br>"
                + "Selects the top-ranked modes that together account for this<br>"
                + "percentage of the total absolute overlap across all modes.<br><br>"
                + "Example: At 80%, if the top 15 modes contribute 80% of the<br>"
                + "total |overlap|, only those 15 modes proceed to Tier 2.<br><br>"
                + "<i>Default: 80% — Higher values include more modes (slower but more thorough)</i></html>";

        modeSelectionPanel.add(createLabelWithTooltipIndicator("Cumulative contribution threshold:", cumulativeTooltip));
        modeSelectionPanel.add(spinnerCumulativeContribution);
        modeSelectionPanel.add(new JLabel("%"));
        modeSelectionPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        modeSelectionPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, modeSelectionPanel.getPreferredSize().height));

        JLabel cumulativeHint = new JLabel("    (Select modes contributing to this % of total overlap)");
        cumulativeHint.setFont(cumulativeHint.getFont().deriveFont(Font.ITALIC, 11f));
        cumulativeHint.setForeground(Color.GRAY);
        cumulativeHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Suspicious detection section
        JPanel suspiciousPanel1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));

        String coverageTolltip
                = "<html><b>Sphere coverage requirement</b><br><br>"
                + "Suspicious mode detection is only active when at least this<br>"
                + "percentage of tunnel spheres contain Cα atoms.<br><br>"
                + "If too few spheres have Cα atoms, the tangentiality ratio<br>"
                + "becomes unreliable and detection is disabled.<br><br>"
                + "<i>Default: 50% — Lower values enable detection in sparser tunnels</i></html>";

        suspiciousPanel1.add(createLabelWithTooltipIndicator("Minimum sphere coverage:", coverageTolltip));
        suspiciousPanel1.add(spinnerSphereCoverage);
        suspiciousPanel1.add(new JLabel("%"));
        suspiciousPanel1.setAlignmentX(Component.LEFT_ALIGNMENT);
        suspiciousPanel1.setMaximumSize(new Dimension(Integer.MAX_VALUE, suspiciousPanel1.getPreferredSize().height));

        JPanel suspiciousPanel2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));

        String tangentialityToolTip
                = "<html><b>Tangentiality ratio</b> = |overlap| / displacement<br><br>"
                + "Measures how much of a mode's atomic motion is directed radially<br>"
                + "(toward/away from tunnel center) versus tangentially (parallel to surface).<br><br>"
                + "<b>Low ratio</b>: Large displacement but small radial overlap gives rotational/twisting motion<br>"
                + "<b>High ratio</b>: Displacement is mostly radial gives tunnel opening/closing motion<br><br>"
                + "Modes below this threshold are flagged as 'suspicious' and promoted<br>"
                + "to Tier 2 for full side-chain analysis, since Cα-only scoring may<br>"
                + "miss their true impact on tunnel geometry.<br><br>"
                + "<i>Default: 0.20 — Lower values = stricter detection (fewer modes flagged)</i></html>";

        suspiciousPanel2.add(createLabelWithTooltipIndicator("Tangentiality threshold:", tangentialityToolTip));
        suspiciousPanel2.add(spinnerTangentiality);
        suspiciousPanel2.setAlignmentX(Component.LEFT_ALIGNMENT);
        suspiciousPanel2.setMaximumSize(new Dimension(Integer.MAX_VALUE, suspiciousPanel2.getPreferredSize().height));

        JLabel tangentialityHint = new JLabel("    (Lower = stricter detection of rotational modes)");
        tangentialityHint.setFont(tangentialityHint.getFont().deriveFont(Font.ITALIC, 11f));
        tangentialityHint.setForeground(Color.GRAY);
        tangentialityHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        advancedPanel.add(modeSelectionPanel);
        advancedPanel.add(cumulativeHint);
        advancedPanel.add(Box.createVerticalStrut(8));
        advancedPanel.add(suspiciousPanel1);
        advancedPanel.add(suspiciousPanel2);
        advancedPanel.add(tangentialityHint);

        contentPanel.add(advancedPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // ========== Experimental options panel ==========
        JPanel experimentalPanel = new JPanel();
        experimentalPanel.setLayout(new BoxLayout(experimentalPanel, BoxLayout.Y_AXIS));
        experimentalPanel.setBorder(BorderFactory.createTitledBorder("Experimental"));
        experimentalPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Kabsch checkbox
        checkboxUseKabsch.setAlignmentX(Component.LEFT_ALIGNMENT);
        experimentalPanel.add(checkboxUseKabsch);

        JLabel kabschHint = new JLabel("    (Affects trajectory visualization and suggestion algorithm)");
        kabschHint.setFont(kabschHint.getFont().deriveFont(Font.ITALIC, 11f));
        kabschHint.setForeground(Color.GRAY);
        kabschHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        experimentalPanel.add(kabschHint);

        experimentalPanel.add(Box.createVerticalStrut(8));

        // Kabsch neighbor count panel
        JPanel neighborPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));

        String neighborTooltip
                = "<html><b>Kabsch neighbor span</b><br><br>"
                + "Number of Cα atoms on each side of the central residue<br>"
                + "used for local rigid-body alignment.<br><br>"
                + "<b>Span → Total atoms:</b><br>"
                + "  1 → 3 atoms (like Hinsen method)<br>"
                + "  2 → 5 atoms (default, balanced)<br>"
                + "  3 → 7 atoms (smoother, slower)<br>"
                + "  4 → 9 atoms (smoothest, slowest)<br><br>"
                + "<i>Smaller values capture more local deformation.<br>"
                + "Larger values produce smoother, more averaged motion.</i></html>";

        labelKabschNeighbors = new JLabel("Neighbor span:");
        labelKabschNeighbors.setToolTipText(neighborTooltip);

        JLabel neighborIndicator = new JLabel(" ⓘ");
        neighborIndicator.setFont(neighborIndicator.getFont().deriveFont(Font.PLAIN, 11f));
        neighborIndicator.setForeground(new Color(100, 149, 237));  // Cornflower blue
        neighborIndicator.setToolTipText(neighborTooltip);
        neighborIndicator.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));

        spinnerKabschNeighbors.setToolTipText(neighborTooltip);

        // Dynamic label showing total atom count
        JLabel atomCountLabel = new JLabel("(5 atoms)");
        atomCountLabel.setForeground(Color.GRAY);
        atomCountLabel.setFont(atomCountLabel.getFont().deriveFont(Font.ITALIC));

        neighborPanel.add(labelKabschNeighbors);
        neighborPanel.add(neighborIndicator);
        neighborPanel.add(spinnerKabschNeighbors);
        neighborPanel.add(atomCountLabel);
        neighborPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        neighborPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, neighborPanel.getPreferredSize().height));

        // Update atom count label when spinner changes
        spinnerKabschNeighbors.addChangeListener(e -> {
            int span = (Integer) spinnerKabschNeighbors.getValue();
            int totalAtoms = 1 + 2 * span;
            atomCountLabel.setText("(" + totalAtoms + " atoms)");
        });

        experimentalPanel.add(neighborPanel);

        // Enable/disable neighbor spinner based on Kabsch checkbox
        updateKabschControlsEnabled();

        contentPanel.add(experimentalPanel);

        add(contentPanel, BorderLayout.CENTER);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttonPanel.add(buttonResetDefaults);
        buttonPanel.add(Box.createHorizontalStrut(20));
        buttonPanel.add(buttonCancel);
        buttonPanel.add(buttonRun);

        add(buttonPanel, BorderLayout.SOUTH);
    }

    /**
     * Updates the enabled state of Kabsch-related controls based on checkbox.
     */
    private void updateKabschControlsEnabled() {
        boolean kabschEnabled = checkboxUseKabsch.isSelected();
        spinnerKabschNeighbors.setEnabled(kabschEnabled);
        labelKabschNeighbors.setEnabled(kabschEnabled);
    }

    /**
     * Creates a label with a tooltip indicator (ⓘ) appended. The indicator is
     * styled to show that hovering will reveal more information.
     *
     * @param text The label text
     * @param tooltip The tooltip HTML content
     * @return A JPanel containing the label and indicator
     */
    private JPanel createLabelWithTooltipIndicator(String text, String tooltip) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        panel.setOpaque(false);

        JLabel label = new JLabel(text);
        label.setToolTipText(tooltip);

        JLabel indicator = new JLabel(" ⓘ");
        indicator.setFont(indicator.getFont().deriveFont(Font.PLAIN, 11f));
        indicator.setForeground(new Color(100, 149, 237));  // Cornflower blue
        indicator.setToolTipText(tooltip);
        indicator.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));

        panel.add(label);
        panel.add(indicator);

        return panel;
    }

    private void setupListeners() {
        // Algorithm mode changes
        ActionListener modeListener = e -> updateAdvancedPanelVisibility();
        radioAutomatic.addActionListener(modeListener);
        radioCalphaOnly.addActionListener(modeListener);
        radioFullSidechain.addActionListener(modeListener);

// ========== Kabsch toggle ==========
        checkboxUseKabsch.addActionListener(e -> {
            ModeTrajectory.setUseKabschForTrajectory(checkboxUseKabsch.isSelected());
            updateKabschControlsEnabled();
        });

        // ========== Kabsch neighbor span ==========
        spinnerKabschNeighbors.addChangeListener(e -> {
            int span = (Integer) spinnerKabschNeighbors.getValue();
            ModeTrajectory.setKabschNeighborSpan(span);
        });

        // Run button
        buttonRun.addActionListener(e -> {
            result = buildSettingsFromUI();
            confirmed = true;
            dispose();
        });

        // Cancel button
        buttonCancel.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        // Reset to defaults button
        buttonResetDefaults.addActionListener(e -> {
            populateFromSettings(SuggestionSettings.defaults());
            // Also reset experimental Kabsch settings
            ModeTrajectory.setUseKabschForTrajectory(false);
            ModeTrajectory.setKabschNeighborSpan(ModeTrajectory.DEFAULT_NEIGHBOR_SPAN);
            checkboxUseKabsch.setSelected(false);
            spinnerKabschNeighbors.setValue(ModeTrajectory.DEFAULT_NEIGHBOR_SPAN);
            updateKabschControlsEnabled();
        });

        // Escape key closes dialog
        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    // ==================== Helper Methods ====================
    /**
     * Populates the UI from settings.
     */
    private void populateFromSettings(SuggestionSettings settings) {
        // Algorithm mode
        switch (settings.getAlgorithmMode()) {
            case CALPHA_ONLY:
                radioCalphaOnly.setSelected(true);
                break;
            case FULL_SIDECHAIN:
                radioFullSidechain.setSelected(true);
                break;
            case AUTOMATIC:
            default:
                radioAutomatic.setSelected(true);
                break;
        }

        // Advanced options
        spinnerCumulativeContribution.setValue((int) (settings.getCumulativeContributionThreshold() * 100));
        spinnerSphereCoverage.setValue((int) (settings.getSphereCoverageThreshold() * 100));
        spinnerTangentiality.setValue(settings.getSuspiciousThreshold());

// ========== Sync Kabsch controls with static flags ==========
        checkboxUseKabsch.setSelected(ModeTrajectory.isUseKabschForTrajectory());
        spinnerKabschNeighbors.setValue(ModeTrajectory.getKabschNeighborSpan());
        updateKabschControlsEnabled();

        updateAdvancedPanelVisibility();
    }

    /**
     * Builds settings from current UI state.
     */
    private SuggestionSettings buildSettingsFromUI() {
        AlgorithmMode mode;
        if (radioCalphaOnly.isSelected()) {
            mode = AlgorithmMode.CALPHA_ONLY;
        } else if (radioFullSidechain.isSelected()) {
            mode = AlgorithmMode.FULL_SIDECHAIN;
        } else {
            mode = AlgorithmMode.AUTOMATIC;
        }

        return new SuggestionSettings.Builder()
                .algorithmMode(mode)
                .cumulativeContributionThreshold(((Integer) spinnerCumulativeContribution.getValue()) / 100.0)
                .sphereCoverageThreshold(((Integer) spinnerSphereCoverage.getValue()) / 100.0)
                .suspiciousThreshold((Double) spinnerTangentiality.getValue())
                .build();
    }

    /**
     * Shows/hides the advanced options panel based on algorithm mode.
     */
    private void updateAdvancedPanelVisibility() {
        boolean showAdvanced = radioAutomatic.isSelected();
        advancedPanel.setVisible(showAdvanced);

        // Repack to adjust dialog size
        pack();
    }
}
