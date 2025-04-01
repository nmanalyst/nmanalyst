package cz.caver.nma.util;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.StorableNMAResult;
import cz.caver.nma.StorableNMAResultWithEmbeddedData;

import cz.caver.nma.gui.PathMappingConfigurationPanel;
import cz.caver.nma.gui.PathResolutionDialog;
import cz.caver.nma.model.NMAResult;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.prefs.Preferences;
import java.util.stream.Stream;
import org.openide.util.Lookup;

/**
 * Central manager for cross-platform workspace functionality. This class
 * coordinates the various components involved in workspace loading and saving,
 * providing a unified interface for cross-platform compatibility.
 */
public class CrossPlatformWorkspaceManager {

    private static final Log LOG = new Log(Functions.class);
    private static CrossPlatformWorkspaceManager instance;

    // Configuration options
    private boolean useEmbeddedData = false;
    private boolean enableInteractiveResolution = true;
    private boolean enableAutomaticRecalculation = false;
    private boolean collectDiagnosticData = true;

    // Resolution statistics
    private final Map<String, ResolutionStats> resolutionStats = new HashMap<>();

    private final PathConfigurationProvider configProvider = Lookup.getDefault().lookup(PathConfigurationProvider.class);

    // Singleton access
    public static synchronized CrossPlatformWorkspaceManager getInstance() {
        if (instance == null) {
            instance = new CrossPlatformWorkspaceManager();
        }
        return instance;
    }

    /**
     * Class for tracking path resolution statistics.
     */
    private static class ResolutionStats {

        int totalResolutionAttempts = 0;
        int successfulResolutions = 0;
        int failedResolutions = 0;
        boolean embeddedDataUsed = false;
        boolean resourceStorageUsed = false;
        boolean recoveryDirUsed = false;
        boolean interactiveResolutionUsed = false;
        boolean recalculationUsed = false;
        boolean deepSearchUsed = false;
    }

    private CrossPlatformWorkspaceManager() {
        loadPreferences();
    }

    /**
     * Prepares a structure result for cross-platform workspace saving.
     *
     * @param structure The structure being processed
     * @param nmaResult The NMA result to prepare
     * @return A workspace-ready result object
     */
    public Object prepareForSave(Structure structure, NMAResult nmaResult) {
        if (structure == null || nmaResult == null) {
            return null;
        }

        LOG.info("Preparing NMA result for cross-platform save: " + structure.getName());

        try {
            // Get the path resolver
            PathResolver pathResolver = PathResolverFactory.getInstance();

            if (useEmbeddedData) {
                // Create StorableNMAResult with embedded data
                StorableNMAResultWithEmbeddedData result = new StorableNMAResultWithEmbeddedData(nmaResult, true);

                // Add relative path information
                if (pathResolver != null && result.computationDirectory != null) {
                    result.relativeComputationPath = pathResolver.createRelativePath(result.computationDirectory);
                    LOG.info("Created relative path for " + structure.getName() + ": " + result.relativeComputationPath);
                }

                return result;
            } else {
                // Create standard StorableNMAResult
                StorableNMAResult result = new StorableNMAResult(nmaResult);

                // Add relative path information
                if (pathResolver != null && result.computationDirectory != null) {
                    result.relativeComputationPath = pathResolver.createRelativePath(result.computationDirectory);
                    LOG.info("Created relative path for " + structure.getName() + ": " + result.relativeComputationPath);
                }

                return result;
            }
        } catch (Exception e) {
            LOG.error("Error preparing NMA result for save: " + e.getMessage());
            return new StorableNMAResult(nmaResult); // Fallback to basic StorableNMAResult
        }
    }

    /**
     * Resolves a file path from a StorableNMAResult during workspace loading.
     *
     * @param structure The structure being processed
     * @param storableResult The stored result from workspace
     * @param fileType The type of file to resolve
     * @return The resolved file path
     */
    public Optional<File> resolveFilePath(Structure structure, StorableNMAResult storableResult, String fileType) {
        if (structure == null || storableResult == null) {
            return Optional.empty();
        }

        String structureName = structure.getName();
        LOG.info("Resolving " + fileType + " file path for " + structureName);

        // Start resolution statistics
        ResolutionStats stats = resolutionStats.computeIfAbsent(structureName, k -> new ResolutionStats());
        stats.totalResolutionAttempts++;

        // PRIORITIZE: First try relative path resolution if available
        if (storableResult.relativeComputationPath != null && !storableResult.relativeComputationPath.isEmpty()) {
            try {
                // Get base directories
                List<File> baseDirs = getStandardBaseDirectories();

                // Try to resolve from relative path
                for (File baseDir : baseDirs) {
                    if (!baseDir.exists()) {
                        continue;
                    }

                    // Convert relative path to current OS format
                    String osPath = PathSanitizer.isWindowsOS()
                            ? storableResult.relativeComputationPath.replace('/', '\\')
                            : storableResult.relativeComputationPath.replace('\\', '/');

                    File resolvedDir = new File(baseDir, osPath);
                    File dataFile = new File(resolvedDir, structureName + "_" + fileType + ".dat");

                    if (dataFile.exists()) {
                        LOG.info("Successfully resolved file via relative path: " + dataFile.getAbsolutePath());
                        return Optional.of(dataFile);
                    }
                }
            } catch (Exception e) {
                LOG.error("Error extracting embedded data: " + e.getMessage());
            }
        }

        // 2. Try to resolve the computation directory
        File computationDir = null;
        if (storableResult.computationDirectory != null) {
            // Use the enhanced getResolvedComputationDirectory method
            computationDir = storableResult.getResolvedComputationDirectory(structureName);

            if (computationDir != null && computationDir.exists()) {
                // Look for the data file in the computation directory
                File dataFile = new File(computationDir, structureName + "_" + fileType + ".dat");
                if (dataFile.exists()) {
                    LOG.info("Found file in resolved computation directory: " + dataFile.getAbsolutePath());
                    stats.successfulResolutions++;
                    return Optional.of(dataFile);
                }
            }
        }

        // 3. Try the PathResolver for platform-specific resolution
        PathResolver pathResolver = PathResolverFactory.getInstance();
        if (pathResolver == null) {
            LOG.warn("PathResolver not available");
        } else {
            File originalFile = computationDir != null
                    ? new File(computationDir, structureName + "_" + fileType + ".dat")
                    : null;

            Optional<File> resolvedFile = pathResolver.resolveFilePath(
                    originalFile,
                    storableResult.relativeComputationPath,
                    fileType,
                    structureName
            );

            if (resolvedFile.isPresent()) {
                File file = resolvedFile.get();

                // Verify that the resolved file is valid
                if (file.isDirectory()) {
                    // We got a directory instead of a file - try to find the actual file
                    File correctedFile = new File(file, structureName + "_" + fileType + ".dat");
                    if (correctedFile.exists()) {
                        LOG.info("Corrected directory to file: " + correctedFile.getAbsolutePath());
                        return Optional.of(correctedFile);
                    } else {
                        LOG.warn("Resolved to directory but file not found: " + correctedFile.getAbsolutePath());
                    }
                }

                // Also check if file exists and has content
                if (file.exists() && file.isFile() && file.length() > 0) {
                    LOG.info("Verified file exists with content: " + file.getAbsolutePath());
                    return resolvedFile;
                } else {
                    LOG.warn("File does not exist or is empty: " + file.getAbsolutePath());
                }
            }
        }

        // 4. Try ResourceManager as fallback
        Optional<File> resourceFile = ResourceManager.findResourceByType(structureName, fileType);
        if (resourceFile.isPresent()) {
            LOG.info("Found resource in platform-agnostic storage for " + structureName);
            stats.resourceStorageUsed = true;
            return resourceFile;
        }

        // 5. Finally, try a fast, prioritized deep search with timeout
        try {
            Optional<File> foundFile = findDataFileWithTimeout(structureName, fileType, 15); // 15 second timeout
            if (foundFile.isPresent()) {
                LOG.info("Found file through deep search: " + foundFile.get().getAbsolutePath());
                stats.deepSearchUsed = true;
                return foundFile;
            }
        } catch (Exception e) {
            LOG.warn("Deep search error: " + e.getMessage());
        }

        // Resolution failed
        stats.failedResolutions++;
        LOG.warn("Failed to resolve " + fileType + " file for " + structureName);

        // Check if the file is essential and handle interactive resolution if needed
        if (enableInteractiveResolution) {
            return handleResolutionFailure(structure, storableResult, fileType);
        }

        return Optional.empty();
    }

    /**
     * Returns standard base directories for path resolution.
     */
    private List<File> getStandardBaseDirectories() {
        List<File> baseDirs = new ArrayList<>();

        // Add primary directories from configuration
        if (configProvider != null) {
            baseDirs.addAll(configProvider.getStandardBaseDirectories());
        }

        // Add default fallback directories
        if (PathSanitizer.isWindowsOS()) {
            // Windows standard directories
            for (String drive : new String[]{"C:", "D:"}) {
                baseDirs.add(new File(drive + "\\Users\\" + System.getProperty("user.name")));
                baseDirs.add(new File(drive + "\\Users\\" + System.getProperty("user.name") + "\\nmanalyst"));
                baseDirs.add(new File(drive + "\\nmanalyst"));
            }
        } else {
            // macOS standard directories
            baseDirs.add(new File("/Users/" + System.getProperty("user.name")));
            baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/nmanalyst"));
            baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
        }

        return baseDirs;
    }

    /**
     * Creates a temporary directory for file operations.
     *
     * @param prefix The directory name prefix
     * @return The created temporary directory
     * @throws IOException If the directory could not be created
     */
    private File createTempDirectory(String prefix) throws IOException {
        File tempDir = new File(System.getProperty("java.io.tmpdir"));
        Path dirPath = tempDir.toPath();

        // Ensure the directory exists
        Files.createDirectories(dirPath);

        // Create the temporary directory with the given prefix
        return Files.createTempDirectory(dirPath, prefix).toFile();
    }

    /**
     * Performs a prioritized deep search with timeout.
     */
    private Optional<File> findDataFileWithTimeout(String structureName, String fileType, int timeoutSeconds) {
        // Sanitize structure name for safe searching
        String cleanName = PathSanitizer.sanitizeFilename(structureName);

        // Prioritized search locations
        List<File> searchDirectories = new ArrayList<>();

        // 1. First check nmanalyst/caver3 directory - most likely location
        File userHome = new File(System.getProperty("user.home"));
        File caver3Dir = new File(userHome, "nmanalyst/caver3");
        searchDirectories.add(caver3Dir);

        // 2. Then check platform-specific common locations
        if (PathSanitizer.isWindowsOS()) {
            searchDirectories.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            searchDirectories.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
        }

        // 3. Add other potential locations
        searchDirectories.add(new File(userHome, "nmanalyst"));
        searchDirectories.add(new File(userHome, "Documents/nmanalyst"));

        // Set up a timeout for the search
        final long endTime = System.currentTimeMillis() + (timeoutSeconds * 1000L);

        // Try each directory in order of priority
        for (File dir : searchDirectories) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            try {
                // Use more efficient search with proper timeout
                AtomicBoolean timeoutReached = new AtomicBoolean(false);

                // First try to find in direct subdirectories (faster)
                Optional<File> found = Files.list(dir.toPath())
                        .filter(p -> p.toFile().isDirectory()
                        && (p.getFileName().toString().contains(cleanName)
                        || p.getFileName().toString().contains("out_")))
                        .flatMap(p -> {
                            // Check for timeout
                            if (System.currentTimeMillis() > endTime) {
                                timeoutReached.set(true);
                                return Stream.empty();
                            }

                            // Look for the target file
                            File targetFile = new File(p.toFile(), cleanName + "_" + fileType + ".dat");
                            if (targetFile.exists()) {
                                return Stream.of(targetFile);
                            }

                            // Also check one level deeper for timestamp directories
                            try {
                                return Files.list(p)
                                        .filter(sp -> sp.toFile().isDirectory())
                                        .map(sp -> new File(sp.toFile(), cleanName + "_" + fileType + ".dat"))
                                        .filter(File::exists)
                                        .findFirst()
                                        .map(Stream::of)
                                        .orElse(Stream.empty());
                            } catch (IOException e) {
                                return Stream.empty();
                            }
                        })
                        .findFirst();

                if (found.isPresent() || timeoutReached.get()) {
                    return found;
                }
            } catch (IOException e) {
                LOG.warn("Error searching directory " + dir.getAbsolutePath() + ": " + e.getMessage());
            }
        }

        return Optional.empty();
    }

    /**
     * Handles a path resolution failure with various fallback strategies.
     *
     * @param structure The structure being processed
     * @param storableResult The stored result from workspace
     * @param fileType The type of file to resolve
     * @return The resolved file path, or empty if resolution failed
     */
    private Optional<File> handleResolutionFailure(Structure structure, StorableNMAResult storableResult, String fileType) {
        String structureName = structure.getName();
        LOG.warn("Failed to resolve " + fileType + " file path for " + structureName);

        ResolutionStats stats = resolutionStats.get(structureName);
        stats.failedResolutions++;

        // Try platform-agnostic resource storage
        Optional<File> resourceFile = ResourceManager.findResourceByType(structureName, fileType);
        if (resourceFile.isPresent()) {
            LOG.info("Found resource in platform-agnostic storage for " + structureName);
            stats.resourceStorageUsed = true;
            return resourceFile;
        }

        // Try recovery directories
        File recoveryDir = new File(System.getProperty("user.home"), "nmanalyst_recovery/" + structureName);
        if (recoveryDir.exists()) {
            File recoveryFile = new File(recoveryDir, structureName + "_" + fileType + ".dat");
            if (recoveryFile.exists()) {
                LOG.info("Found " + fileType + " file in recovery directory for " + structureName);
                stats.recoveryDirUsed = true;
                return Optional.of(recoveryFile);
            }
        }

        // Interactive resolution if enabled
        if (enableInteractiveResolution) {
            // Show dialog on EDT
            final AtomicBoolean dialogShown = new AtomicBoolean(false);
            final File[] selectedFile = new File[1];

            try {
                SwingUtilities.invokeAndWait(() -> {
                    selectedFile[0] = PathResolutionDialog.showDialog(
                            structureName,
                            storableResult.computationDirectory != null
                                    ? storableResult.computationDirectory.getAbsolutePath() : "Unknown",
                            fileType
                    );
                    dialogShown.set(true);
                });
            } catch (Exception e) {
                LOG.error("Error showing path resolution dialog: " + e.getMessage());
                dialogShown.set(false);
            }

            if (dialogShown.get() && selectedFile[0] != null) {
                LOG.info("User selected file: " + selectedFile[0].getAbsolutePath());
                stats.interactiveResolutionUsed = true;
                return Optional.of(selectedFile[0]);
            }
        }

        // Automatic recalculation if enabled
        if (enableAutomaticRecalculation && "nma".equals(fileType)) {
            // Confirm recalculation
            final AtomicBoolean recalculate = new AtomicBoolean(false);

            try {
                SwingUtilities.invokeAndWait(() -> {
                    recalculate.set(WorkspaceRecalculationHandler.confirmRecalculation(
                            structureName, "normal modes"));
                });
            } catch (Exception e) {
                LOG.error("Error showing recalculation confirmation: " + e.getMessage());
                recalculate.set(false);
            }

            if (recalculate.get()) {
                LOG.info("Starting automatic recalculation for " + structureName);
                stats.recalculationUsed = true;

                // Start recalculation in background
                CompletableFuture<NMAResult> future = WorkspaceRecalculationHandler.recalculateNormalModes(structure);

                // Show progress dialog
                try {
                    SwingUtilities.invokeAndWait(() -> {
                        WorkspaceRecalculationHandler.showRecalculationProgress(
                                "Recalculating normal modes for " + structureName, future);
                    });
                } catch (Exception e) {
                    LOG.error("Error showing recalculation progress: " + e.getMessage());
                }

                try {
                    // Wait for recalculation to complete
                    NMAResult result = future.get();
                    if (result != null && result.getComputationDirectory() != null) {
                        File recalculatedFile = new File(result.getComputationDirectory(),
                                structureName + "_" + fileType + ".dat");
                        if (recalculatedFile.exists()) {
                            LOG.info("Successfully recalculated " + fileType + " for " + structureName);
                            return Optional.of(recalculatedFile);
                        }
                    }
                } catch (Exception e) {
                    LOG.error("Error recalculating " + fileType + " for " + structureName + ": " + e.getMessage());
                }
            }
        }

        // All resolution strategies failed
        if (collectDiagnosticData) {
            PathDiagnostics.recordAttempt(
                    storableResult.computationDirectory != null
                            ? storableResult.computationDirectory.getAbsolutePath() : "Unknown",
                    Optional.empty(),
                    false,
                    structureName,
                    "All Strategies"
            );
        }

        return Optional.empty();
    }

    /**
     * Shows the path mapping configuration dialog.
     */
    public void showPathMappingConfiguration() {
        SwingUtilities.invokeLater(PathMappingConfigurationPanel::showDialog);
    }

    /**
     * Shows workspace diagnostics information.
     */
    public void showDiagnostics() {
        if (!collectDiagnosticData) {
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(
                        null,
                        "Diagnostic data collection is disabled.",
                        "Diagnostics",
                        JOptionPane.INFORMATION_MESSAGE);
            });
            return;
        }

        SwingUtilities.invokeLater(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("Cross-Platform Workspace Diagnostics\n\n");

            // Overall statistics
            sb.append("Resolution Statistics:\n");
            int totalStructures = resolutionStats.size();
            int totalAttempts = resolutionStats.values().stream()
                    .mapToInt(s -> s.totalResolutionAttempts)
                    .sum();
            int totalSuccesses = resolutionStats.values().stream()
                    .mapToInt(s -> s.successfulResolutions)
                    .sum();
            int totalFailures = resolutionStats.values().stream()
                    .mapToInt(s -> s.failedResolutions)
                    .sum();

            sb.append("Structures: ").append(totalStructures).append("\n");
            sb.append("Total Attempts: ").append(totalAttempts).append("\n");
            sb.append("Successful: ").append(totalSuccesses)
                    .append(" (").append(totalAttempts > 0 ? (totalSuccesses * 100 / totalAttempts) : 0).append("%)\n");
            sb.append("Failed: ").append(totalFailures)
                    .append(" (").append(totalAttempts > 0 ? (totalFailures * 100 / totalAttempts) : 0).append("%)\n\n");

            // Resolution method statistics
            int embeddedDataCount = (int) resolutionStats.values().stream()
                    .filter(s -> s.embeddedDataUsed)
                    .count();
            int resourceStorageCount = (int) resolutionStats.values().stream()
                    .filter(s -> s.resourceStorageUsed)
                    .count();
            int recoveryDirCount = (int) resolutionStats.values().stream()
                    .filter(s -> s.recoveryDirUsed)
                    .count();
            int interactiveCount = (int) resolutionStats.values().stream()
                    .filter(s -> s.interactiveResolutionUsed)
                    .count();
            int recalculationCount = (int) resolutionStats.values().stream()
                    .filter(s -> s.recalculationUsed)
                    .count();

            sb.append("Resolution Methods Used:\n");
            sb.append("Embedded Data: ").append(embeddedDataCount).append("\n");
            sb.append("Resource Storage: ").append(resourceStorageCount).append("\n");
            sb.append("Recovery Directory: ").append(recoveryDirCount).append("\n");
            sb.append("Interactive Resolution: ").append(interactiveCount).append("\n");
            sb.append("Automatic Recalculation: ").append(recalculationCount).append("\n\n");

            // Per-structure details
            sb.append("Per-Structure Details:\n");
            resolutionStats.forEach((structure, stats) -> {
                sb.append(structure).append(": ")
                        .append(stats.successfulResolutions).append(" successful, ")
                        .append(stats.failedResolutions).append(" failed\n");
            });

            // Show in dialog
            JTextArea textArea = new JTextArea(sb.toString());
            textArea.setEditable(false);

            JScrollPane scrollPane = new JScrollPane(textArea);
            scrollPane.setPreferredSize(new java.awt.Dimension(600, 400));

            JOptionPane.showMessageDialog(
                    null,
                    scrollPane,
                    "Cross-Platform Workspace Diagnostics",
                    JOptionPane.INFORMATION_MESSAGE);

            // Offer to export diagnostics
            int exportOption = JOptionPane.showConfirmDialog(
                    null,
                    "Would you like to export detailed diagnostics to a file?",
                    "Export Diagnostics",
                    JOptionPane.YES_NO_OPTION);

            if (exportOption == JOptionPane.YES_OPTION) {
                JFileChooser fileChooser = new JFileChooser();
                fileChooser.setDialogTitle("Save Diagnostics");
                fileChooser.setSelectedFile(new File("nmanalyst_diagnostics.txt"));

                if (fileChooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) {
                    File outputFile = fileChooser.getSelectedFile();
                    if (PathDiagnostics.exportDiagnostics(outputFile)) {
                        JOptionPane.showMessageDialog(
                                null,
                                "Diagnostics exported to: " + outputFile.getAbsolutePath(),
                                "Export Successful",
                                JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(
                                null,
                                "Failed to export diagnostics.",
                                "Export Failed",
                                JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        });
    }

    /**
     * Exports a workspace diagnostics report.
     *
     * @param file The file to export to
     * @return True if export was successful
     */
    public boolean exportDiagnostics(File file) {
        return PathDiagnostics.exportDiagnostics(file);
    }

    /**
     * Enables or disables the use of embedded data in workspaces.
     *
     * @param enabled Whether embedded data should be used
     */
    public void setUseEmbeddedData(boolean enabled) {
        this.useEmbeddedData = enabled;
        savePreferences();
    }

    /**
     * Enables or disables interactive resolution for path resolution failures.
     *
     * @param enabled Whether interactive resolution should be used
     */
    public void setEnableInteractiveResolution(boolean enabled) {
        this.enableInteractiveResolution = enabled;
        savePreferences();
    }

    /**
     * Enables or disables automatic recalculation for path resolution failures.
     *
     * @param enabled Whether automatic recalculation should be used
     */
    public void setEnableAutomaticRecalculation(boolean enabled) {
        this.enableAutomaticRecalculation = enabled;
        savePreferences();
    }

    /**
     * Enables or disables the collection of diagnostic data.
     *
     * @param enabled Whether diagnostic data should be collected
     */
    public void setCollectDiagnosticData(boolean enabled) {
        this.collectDiagnosticData = enabled;
        savePreferences();
    }

    /**
     * Loads configuration preferences.
     */
    private void loadPreferences() {
        Preferences prefs = Preferences.userNodeForPackage(CrossPlatformWorkspaceManager.class);
        useEmbeddedData = prefs.getBoolean("useEmbeddedData", false);
        enableInteractiveResolution = prefs.getBoolean("enableInteractiveResolution", true);
        enableAutomaticRecalculation = prefs.getBoolean("enableAutomaticRecalculation", false);
        collectDiagnosticData = prefs.getBoolean("collectDiagnosticData", true);
    }

    /**
     * Saves configuration preferences.
     */
    private void savePreferences() {
        Preferences prefs = Preferences.userNodeForPackage(CrossPlatformWorkspaceManager.class);
        prefs.putBoolean("useEmbeddedData", useEmbeddedData);
        prefs.putBoolean("enableInteractiveResolution", enableInteractiveResolution);
        prefs.putBoolean("enableAutomaticRecalculation", enableAutomaticRecalculation);
        prefs.putBoolean("collectDiagnosticData", collectDiagnosticData);
    }
}
