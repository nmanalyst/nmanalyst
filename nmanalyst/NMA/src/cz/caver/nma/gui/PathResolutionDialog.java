package cz.caver.nma.gui;

import cz.caver.nma.util.DefaultPathConfigurationProvider;
import cz.caver.nma.util.PathDiagnostics;
import cz.caver.nma.util.PathDiagnostics.RecoverySuggestion;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.HyperlinkEvent;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.List;
import java.util.Optional;

/**
 * Dialog for interactive path resolution when automatic resolution fails. This
 * provides the user with options to resolve path issues.
 */
public class PathResolutionDialog extends JPanel {

    private final String structureName;
    private File selectedFile;
    private boolean recoveryDirCreated = false;

    /**
     * Creates a new PathResolutionDialog.
     *
     * @param structureName The name of the structure
     * @param originalPath The original path that failed to resolve
     * @param fileType The type of file (e.g., "nma", "corr")
     */
    public PathResolutionDialog(String structureName, String originalPath, String fileType) {
        this.structureName = structureName;

        // Configure the panel
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setPreferredSize(new Dimension(600, 400));

        // Create UI components
        createComponents(originalPath, fileType);
    }

    /**
     * Creates the UI components for the dialog.
     */
    private void createComponents(String originalPath, String fileType) {
        // Header
        JLabel headerLabel = new JLabel("Path Resolution");
        headerLabel.setFont(headerLabel.getFont().deriveFont(Font.BOLD, 16));

        // Problem description
        JLabel problemLabel = new JLabel("<html><body>"
                + "Unable to find the file for <b>" + structureName + "</b> of type <b>" + fileType + "</b>.<br>"
                + "The original path was: <code>" + originalPath + "</code><br><br>"
                + "Please select one of the options below to resolve this issue."
                + "</body></html>");

        // Get recovery suggestions
        List<RecoverySuggestion> suggestions = PathDiagnostics.getSuggestions(structureName);

        // Create suggestions panel
        JPanel suggestionsPanel = new JPanel();
        suggestionsPanel.setLayout(new BoxLayout(suggestionsPanel, BoxLayout.Y_AXIS));
        suggestionsPanel.setBorder(BorderFactory.createTitledBorder("Suggestions"));

        // Add suggestions
        for (RecoverySuggestion suggestion : suggestions) {
            JPanel suggestionPanel = new JPanel(new BorderLayout(5, 5));
            suggestionPanel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

            JLabel titleLabel = new JLabel("<html><b>" + suggestion.getTitle() + "</b></html>");
            JLabel descLabel = new JLabel("<html>" + suggestion.getDescription() + "</html>");
            JLabel actionLabel = new JLabel("<html><i>" + suggestion.getAction() + "</i></html>");

            JPanel labelsPanel = new JPanel();
            labelsPanel.setLayout(new BoxLayout(labelsPanel, BoxLayout.Y_AXIS));
            labelsPanel.add(titleLabel);
            labelsPanel.add(descLabel);
            labelsPanel.add(actionLabel);

            suggestionPanel.add(labelsPanel, BorderLayout.CENTER);
            suggestionsPanel.add(suggestionPanel);
            suggestionsPanel.add(Box.createVerticalStrut(10));
        }

        // Create actions panel
        JPanel actionsPanel = new JPanel();
        actionsPanel.setLayout(new GridLayout(0, 1, 5, 5));
        actionsPanel.setBorder(BorderFactory.createTitledBorder("Actions"));

        // Browse button
        JButton browseButton = new JButton("Browse for File");
        browseButton.addActionListener((ActionEvent e) -> {
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setDialogTitle("Select " + fileType + " file for " + structureName);
            fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

            if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                selectedFile = fileChooser.getSelectedFile();

                // Ask if this mapping should be saved
                int saveMapping = JOptionPane.showConfirmDialog(
                        this,
                        "Would you like to save this file path mapping for future use?",
                        "Save Mapping",
                        JOptionPane.YES_NO_OPTION);

                if (saveMapping == JOptionPane.YES_OPTION) {
                    savePathMapping(originalPath, selectedFile.getAbsolutePath());
                }

                // Close the dialog
                Window window = SwingUtilities.getWindowAncestor(this);
                if (window != null) {
                    window.dispose();
                }
            }
        });

        JButton useRecoveryButton = new JButton("Use Recovery Directory");

        // Create recovery dir button
        JButton createRecoveryButton = new JButton("Create Recovery Directory");
        createRecoveryButton.addActionListener((ActionEvent e) -> {
            Optional<File> recoveryDir = PathDiagnostics.createRecoveryStructure(structureName);
            if (recoveryDir.isPresent()) {
                recoveryDirCreated = true;
                JOptionPane.showMessageDialog(
                        this,
                        "Recovery directory created at: " + recoveryDir.get().getAbsolutePath() + "\n\n"
                        + "Please place the required files in this directory and then click 'Use Recovery Directory'.",
                        "Recovery Directory Created",
                        JOptionPane.INFORMATION_MESSAGE);

                // Enable the use recovery dir button
                useRecoveryButton.setEnabled(true);
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "Failed to create recovery directory.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        });

        // Use recovery dir button
        useRecoveryButton.setEnabled(recoveryDirCreated);
        useRecoveryButton.addActionListener((ActionEvent e) -> {
            File recoveryDir = new File(System.getProperty("user.home"), "nmanalyst_recovery/" + structureName);
            File potentialFile = new File(recoveryDir, structureName + "_" + fileType + ".dat");

            if (potentialFile.exists()) {
                selectedFile = potentialFile;

                // Save this mapping
                savePathMapping(originalPath, selectedFile.getAbsolutePath());

                // Close the dialog
                Window window = SwingUtilities.getWindowAncestor(this);
                if (window != null) {
                    window.dispose();
                }
            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "File not found in recovery directory: " + potentialFile.getAbsolutePath(),
                        "File Not Found",
                        JOptionPane.WARNING_MESSAGE);
            }
        });

        // View diagnostics button
        JButton viewDiagnosticsButton = new JButton("View Diagnostics");
        viewDiagnosticsButton.addActionListener((ActionEvent e) -> {
            String diagnostics = PathDiagnostics.getDiagnostics(structureName);

            JTextArea textArea = new JTextArea(diagnostics);
            textArea.setEditable(false);
            textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

            JScrollPane scrollPane = new JScrollPane(textArea);
            scrollPane.setPreferredSize(new Dimension(600, 400));

            JOptionPane.showMessageDialog(
                    this,
                    scrollPane,
                    "Path Resolution Diagnostics",
                    JOptionPane.INFORMATION_MESSAGE);
        });

        // Skip file button
        JButton skipButton = new JButton("Skip File (Not Recommended)");
        skipButton.addActionListener((ActionEvent e) -> {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Skipping this file may result in incomplete workspace loading.\n"
                    + "Are you sure you want to continue?",
                    "Confirm Skip",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);

            if (confirm == JOptionPane.YES_OPTION) {
                // Close the dialog with null selection
                selectedFile = null;
                Window window = SwingUtilities.getWindowAncestor(this);
                if (window != null) {
                    window.dispose();
                }
            }
        });

        // Add buttons to actions panel
        actionsPanel.add(browseButton);
        actionsPanel.add(createRecoveryButton);
        actionsPanel.add(useRecoveryButton);
        actionsPanel.add(viewDiagnosticsButton);
        actionsPanel.add(skipButton);

        // Create help link
        JEditorPane helpLink = new JEditorPane();
        helpLink.setContentType("text/html");
        helpLink.setText("<html><a href='#'>Need help with cross-platform workspace loading?</a></html>");
        helpLink.setEditable(false);
        helpLink.setOpaque(false);
        helpLink.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                // Show help dialog
                JOptionPane.showMessageDialog(
                        this,
                        "For help with cross-platform workspace loading, please visit:\n\n"
                        + "https://nmanalyst.org/help/cross-platform-workspaces.html\n\n"
                        + "or contact support at support@nmanalyst.org",
                        "Cross-Platform Workspace Help",
                        JOptionPane.INFORMATION_MESSAGE);
            }
        });

        // Layout components
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(headerLabel, BorderLayout.NORTH);
        topPanel.add(problemLabel, BorderLayout.CENTER);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.add(new JScrollPane(suggestionsPanel), BorderLayout.CENTER);
        centerPanel.add(actionsPanel, BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(centerPanel, BorderLayout.CENTER);
        add(helpLink, BorderLayout.SOUTH);
    }

    /**
     * Saves a path mapping for future use.
     *
     * @param originalPath The original path
     * @param resolvedPath The resolved path
     */
    private void savePathMapping(String originalPath, String resolvedPath) {
        try {
            DefaultPathConfigurationProvider configProvider = Lookup.getDefault()
                    .lookup(DefaultPathConfigurationProvider.class);

            if (configProvider != null) {
                boolean isWindows = System.getProperty("os.name").toLowerCase().startsWith("windows");

                if (isWindows) {
                    configProvider.addWindowsToMacOSMapping(originalPath, resolvedPath);
                } else {
                    configProvider.addMacOSToWindowsMapping(originalPath, resolvedPath);
                }

                // Also add the directory as a base directory
                File dir = new File(resolvedPath).getParentFile();
                if (dir != null && dir.exists() && dir.isDirectory()) {
                    configProvider.addCustomBaseDirectory(dir);
                }
            }
        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Shows the path resolution dialog.
     *
     * @param structureName The name of the structure
     * @param originalPath The original path that failed to resolve
     * @param fileType The type of file (e.g., "nma", "corr")
     * @return The selected file, or null if the user chose to skip
     */
    public static File showDialog(String structureName, String originalPath, String fileType) {
        PathResolutionDialog dialog = new PathResolutionDialog(structureName, originalPath, fileType);

        DialogDescriptor descriptor = new DialogDescriptor(
                dialog,
                "Path Resolution Required",
                true,
                DialogDescriptor.DEFAULT_OPTION,
                null,
                null);

        descriptor.setClosingOptions(new Object[]{});

        Dialog dlg = DialogDisplayer.getDefault().createDialog(descriptor);
        dlg.setVisible(true);

        return dialog.selectedFile;
    }
}
