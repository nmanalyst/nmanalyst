package cz.caver.nma.gui;

import com.caversoft.log.Log;
import cz.caver.nma.computation.SphereRange;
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
 * DEACTIVATION NOTE (Automatic mode hidden):
 * The "Automatic (recommended)" radio and the entire "Advanced Options
 * (Automatic mode)" panel are intentionally NOT added to the layout. Every
 * component is still constructed and every code path (build/populate) still
 * compiles, so the feature can be reinstated by uncommenting two short blocks in
 * {@link #layoutComponents()} (search for "DEACTIVATED"). The dialog now offers
 * only two honest modes: Cα-only and Full side-chain, with the side-chain
 * reconstruction window spinner. A previously stored AUTOMATIC setting is routed
 * to Full side-chain.</p>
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
    // radioAutomatic is still constructed (build/populate reference it) but is
    // NOT added to the layout - see DEACTIVATED blocks in layoutComponents().
    private JRadioButton radioAutomatic;
    private JRadioButton radioCalphaOnly;
    private JRadioButton radioFullSidechain;
    private ButtonGroup algorithmModeGroup;

    // Advanced options panel (Automatic-only). Constructed but NOT added to layout.
    private JPanel advancedPanel;

    // Spinners for advanced options (Automatic-only). Constructed but not shown.
    private JSpinner spinnerCumulativeContribution;
    private JSpinner spinnerSphereCoverage;
    private JSpinner spinnerTangentiality;

    // Buttons
    private JButton buttonRun;
    private JButton buttonCancel;
    private JButton buttonResetDefaults;

    // Side-chain reconstruction - Kabsch neighbor span (kept active)
    private JSpinner spinnerKabschNeighbors;
    private JLabel labelKabschNeighbors;

    // ==================== Tunnel spheres (apply 211) ====================
    private static final Log LOG_NMA = new Log(SuggestionSettingsDialog.class);
    /** The tunnel the Suggest will rank, and its spheres; -1 when not known (then only the whole tunnel). */
    private final String tunnelName;
    private final int sphereCount;
    private JCheckBox checkWholeTunnel;
    private JLabel labelFromSphere;
    private JTextField fieldFromSphere;
    private JLabel labelToSphere;
    private JTextField fieldToSphere;
    private JLabel labelSphereRangeInfo;
    private JLabel labelSphereRangeRefusal;

    // ==================== Constructor ====================
    /**
     * Creates a new settings dialog.
     *
     * @param parent Parent frame (can be null)
     * @param initialSettings Initial settings to populate the dialog
     */
    public SuggestionSettingsDialog(Frame parent, SuggestionSettings initialSettings) {
        this(parent, initialSettings, null, -1);
    }

    /**
     * @param tunnelName the tunnel the Suggest ranks, named beside its spheres; null when not known
     * @param sphereCount its reference snapshot's spheres, the Single Mode Chart's rows; 0 or less when not known, and
     * then only the whole tunnel is offered (apply 211)
     */
    public SuggestionSettingsDialog(Frame parent, SuggestionSettings initialSettings, String tunnelName, int sphereCount) {
        super(parent, "Suggest Mode Combination: Settings", true);  // Modal dialog
        this.tunnelName = tunnelName;
        this.sphereCount = sphereCount;

        if (initialSettings == null) {
            initialSettings = SuggestionSettings.defaults();
        }

        initComponents();
        layoutComponents();
        setupListeners();
        populateFromSettings(initialSettings);

        pack();
        setMinimumSize(new Dimension(420, 260));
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
        // Algorithm mode radio buttons with tooltip indicators.
        // radioAutomatic is constructed so build/populate logic still compiles,
        // but it is not placed in the layout (deactivated).
        radioAutomatic = new JRadioButton("Automatic (recommended) ⓘ");
        radioCalphaOnly = new JRadioButton("Cα-only (approximate, fast) ⓘ");
        radioFullSidechain = new JRadioButton("Full side-chain (precise) ⓘ");

        algorithmModeGroup = new ButtonGroup();
        // radioAutomatic remains a member of the group (harmless: it is never
        // displayed and never programmatically selected once deactivated).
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
                + "Most accurate; the default for mode-combination suggestion.</html>");

        // Advanced options spinners (Automatic-only; constructed, not shown)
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

        // Kabsch neighbor count spinner (kept active)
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

        // the spheres to rank over (apply 211): the whole tunnel unless the box is unchecked
        checkWholeTunnel = new JCheckBox("Whole tunnel");
        checkWholeTunnel.setToolTipText("<html>Rank over every sphere of the tunnel (the default).<br>"
                + "Uncheck to rank over the spheres From to To, both included,<br>"
                + "numbered as the Single Mode Chart numbers its rows.</html>");
        labelFromSphere = new JLabel("From sphere");
        fieldFromSphere = new JTextField(4);
        labelToSphere = new JLabel("to");
        fieldToSphere = new JTextField(4);
        labelSphereRangeInfo = new JLabel(sphereCount > 0
                ? (tunnelName != null ? "Tunnel " + tunnelName : "This tunnel") + ": spheres 0 to " + (sphereCount - 1)
                + ", as the chart's rows number them."
                : "The tunnel's spheres are not known: the whole tunnel is ranked.");
        labelSphereRangeInfo.setFont(labelSphereRangeInfo.getFont().deriveFont(Font.ITALIC, 11f));
        labelSphereRangeInfo.setForeground(Color.GRAY);
        labelSphereRangeRefusal = new JLabel("");
        labelSphereRangeRefusal.setForeground(new Color(180, 0, 0));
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

        // ===== DEACTIVATED: Automatic radio hidden from the Algorithm panel. =====
        // To reactivate Automatic, uncomment the next two lines.
        // algorithmPanel.add(radioAutomatic);
        // algorithmPanel.add(Box.createVerticalStrut(3));
        algorithmPanel.add(radioCalphaOnly);
        algorithmPanel.add(Box.createVerticalStrut(3));
        algorithmPanel.add(radioFullSidechain);

        contentPanel.add(algorithmPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // ========== TUNNEL SPHERES PANEL (apply 211) ==========
        JPanel spheresPanel = new JPanel();
        spheresPanel.setLayout(new BoxLayout(spheresPanel, BoxLayout.Y_AXIS));
        spheresPanel.setBorder(BorderFactory.createTitledBorder("Tunnel spheres"));
        spheresPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        checkWholeTunnel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel rangeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        rangeRow.add(labelFromSphere);
        rangeRow.add(fieldFromSphere);
        rangeRow.add(labelToSphere);
        rangeRow.add(fieldToSphere);
        rangeRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        rangeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, rangeRow.getPreferredSize().height));
        labelSphereRangeInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        labelSphereRangeRefusal.setAlignmentX(Component.LEFT_ALIGNMENT);
        spheresPanel.add(checkWholeTunnel);
        spheresPanel.add(rangeRow);
        spheresPanel.add(labelSphereRangeInfo);
        spheresPanel.add(labelSphereRangeRefusal);
        contentPanel.add(spheresPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // Advanced options panel (Automatic-only). Built here so the spinners
        // exist and remain wired; it is simply not added to contentPanel below.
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

        // ===== DEACTIVATED: advanced options panel not shown (Automatic-only). =====
        // To reactivate, uncomment the next two lines.
        // contentPanel.add(advancedPanel);
        // contentPanel.add(Box.createVerticalStrut(10));

        // ========== Side-chain reconstruction panel (kept active) ==========
        JPanel experimentalPanel = new JPanel();
        experimentalPanel.setLayout(new BoxLayout(experimentalPanel, BoxLayout.Y_AXIS));
        experimentalPanel.setBorder(BorderFactory.createTitledBorder("Side-chain reconstruction"));
        experimentalPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Kabsch neighbor count panel
        JPanel neighborPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));

        labelKabschNeighbors = new JLabel("Cα alignment window:");
        String neighborTooltip
                = "<html><b>Cα alignment window</b><br><br>"
                + "Number of Cα atoms on each side of the central residue used for the<br>"
                + "local rigid-body superposition that places each side chain.<br><br>"
                + "<b>Span → total atoms:</b><br>"
                + "  1 → 3 atoms (sharpest local signal, least stable)<br>"
                + "  2 → 5 atoms (default, balanced)<br>"
                + "  3 → 7 atoms (smoother)<br>"
                + "  4 → 9 atoms (smoothest, slowest)<br><br>"
                + "<i>Smaller captures more local deformation; larger averages it out<br>"
                + "but is better conditioned near chain termini.</i></html>";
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

        // Enable/disable neighbor spinner based on selected algorithm.
        updateSpanControlEnabled();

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
     * Updates the enabled state of the Cα alignment window spinner. The window
     * only matters when a side-chain rebuild actually runs; Cα-only does no
     * rebuild, so the spinner is irrelevant there. (radioAutomatic is retained
     * in the condition for reactivation, but is never selected while hidden.)
     */
    private void updateSpanControlEnabled() {
        boolean scRebuildUsed = radioAutomatic.isSelected() || radioFullSidechain.isSelected();
        spinnerKabschNeighbors.setEnabled(scRebuildUsed);
        labelKabschNeighbors.setEnabled(scRebuildUsed);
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
        // Algorithm mode changes. radioAutomatic keeps its listener for
        // reactivation symmetry; while hidden it never fires.
        ActionListener modeListener = e -> {
            updateAdvancedPanelVisibility();
            updateSpanControlEnabled();
        };
        radioAutomatic.addActionListener(modeListener);
        radioCalphaOnly.addActionListener(modeListener);
        radioFullSidechain.addActionListener(modeListener);

        // Run button
        buttonRun.addActionListener(e -> {
            // a range outside the tunnel or out of order is refused here, with its message: nothing is confirmed and
            // nothing computed, and no value is changed to fit (apply 211)
            String refused = sphereRangeRefusal();
            if (refused != null) {
                labelSphereRangeRefusal.setText(refused);
                LOG_NMA.info("Suggest settings refused: " + refused);
                pack();
                return;
            }
            labelSphereRangeRefusal.setText("");
            result = buildSettingsFromUI();
            confirmed = true;
            dispose();
        });
        checkWholeTunnel.addActionListener(e -> updateSphereRangeEnabled());

        // Cancel button
        buttonCancel.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        // Reset to defaults button
        buttonResetDefaults.addActionListener(e -> {
            populateFromSettings(SuggestionSettings.defaults());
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
        // Algorithm mode. Automatic is deactivated in the UI, so a stored
        // AUTOMATIC setting is routed to Full side-chain.
        switch (settings.getAlgorithmMode()) {
            case CALPHA_ONLY:
                radioCalphaOnly.setSelected(true);
                break;
            case FULL_SIDECHAIN:
                radioFullSidechain.setSelected(true);
                break;
            case AUTOMATIC:
            default:
                radioFullSidechain.setSelected(true);
                break;
        }

        // Advanced options (Automatic-only; spinners retained though hidden)
        spinnerCumulativeContribution.setValue((int) (settings.getCumulativeContributionThreshold() * 100));
        spinnerSphereCoverage.setValue((int) (settings.getSphereCoverageThreshold() * 100));
        spinnerTangentiality.setValue(settings.getSuspiciousThreshold());

        // ========== Sync Kabsch controls ==========
        spinnerKabschNeighbors.setValue(settings.getNeighborSpan());
        SphereRange range = settings.getSphereRange();
        checkWholeTunnel.setSelected(range == null || sphereCount <= 0);
        fieldFromSphere.setText(range == null ? "" : String.valueOf(range.getFirst()));
        fieldToSphere.setText(range == null ? "" : String.valueOf(range.getLast()));
        labelSphereRangeRefusal.setText("");
        updateSphereRangeEnabled();
        updateSpanControlEnabled();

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
            // Automatic radio is deactivated in the UI; default to Full side-chain.
            mode = AlgorithmMode.FULL_SIDECHAIN;
        }

        return new SuggestionSettings.Builder()
                .algorithmMode(mode)
                .cumulativeContributionThreshold(((Integer) spinnerCumulativeContribution.getValue()) / 100.0)
                .sphereCoverageThreshold(((Integer) spinnerSphereCoverage.getValue()) / 100.0)
                .suspiciousThreshold((Double) spinnerTangentiality.getValue())
                .neighborSpan((Integer) spinnerKabschNeighbors.getValue())
                .sphereRange(checkWholeTunnel.isSelected() ? null
                        : SphereRange.parse(fieldFromSphere.getText(), fieldToSphere.getText(), sphereCount))
                .build();
    }

    /** @return why the sphere range cannot be used, or null: the whole tunnel, or a range this tunnel holds (apply 211) */
    private String sphereRangeRefusal() {
        return checkWholeTunnel.isSelected() ? null
                : SphereRange.refusal(fieldFromSphere.getText(), fieldToSphere.getText(), sphereCount);
    }

    /** From and To only when the box is unchecked; the box only when the tunnel's spheres are known (apply 211). */
    private void updateSphereRangeEnabled() {
        boolean known = sphereCount > 0;
        checkWholeTunnel.setEnabled(known);
        boolean range = known && !checkWholeTunnel.isSelected();
        labelFromSphere.setEnabled(range);
        fieldFromSphere.setEnabled(range);
        labelToSphere.setEnabled(range);
        fieldToSphere.setEnabled(range);
    }

    /**
     * Shows/hides the advanced options panel based on algorithm mode. While
     * Automatic is deactivated, advancedPanel is not part of the layout, so this
     * is effectively inert (radioAutomatic is never selected). Kept for
     * reactivation symmetry.
     */
    private void updateAdvancedPanelVisibility() {
        boolean showAdvanced = radioAutomatic.isSelected();
        if (advancedPanel != null) {
            advancedPanel.setVisible(showAdvanced);
        }
        pack();
    }
}