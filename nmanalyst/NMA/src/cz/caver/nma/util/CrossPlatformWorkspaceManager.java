package cz.caver.nma.util;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.StorableNMAResult;
import cz.caver.nma.StorableNMAResultWithEmbeddedData;

import cz.caver.nma.gui.PathMappingConfigurationPanel;
import cz.caver.nma.gui.PathResolutionDialog;
import cz.caver.nma.model.NMAResult;
import cz.caver.workspace.WorkspaceController;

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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.prefs.Preferences;
import java.util.stream.Stream;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;
import cz.caver.workspace.impl.StructureDirectoryRegistry;
import java.util.Collections;
import org.openide.util.lookup.ServiceProviders;

/**
 * Central manager for cross-platform workspace functionality. This class
 * coordinates the various components involved in workspace loading and saving,
 * providing a unified interface for cross-platform compatibility.
 */
@ServiceProviders({
    @ServiceProvider(service = CrossPlatformWorkspaceManager.class), // Register under its own class
    @ServiceProvider(service = StructureDirectoryRegistry.class) // Register under the interface
})
public class CrossPlatformWorkspaceManager implements StructureDirectoryRegistry {

    private static final Log LOG = new Log(CrossPlatformWorkspaceManager.class);

    /**
     * The folder under the CAVER home folder that holds the CAVER 3 configuration and each structure's
     * timestamped result folders, the name the tunnel module's Caver3 class gives it; NMA's own copy, so that
     * NMA builds these paths without importing CAVER's class.
     */
    public static final String CAVER_3_DIR = "caver3";

    /**
     * The folder {@code name} inside {@code parent}, created with any folder missing on the way; the workspace save
     * puts each structure's NMA result files in it. NMA's own replacement for CAVER's FileOperations.safeSub.
     *
     * @throws IllegalStateException when the folder is not there after the attempt (a name the file system refuses,
     * a file of that name in the way, no permission), so that the save stops here and not at its first write into it
     */
    public static File subfolder(File parent, String name) {
        File folder = new File(parent, name);
        folder.mkdirs();
        if (!folder.isDirectory()) {
            throw new IllegalStateException("Could not make the folder " + folder + " for the NMA results of the workspace");
        }
        return folder;
    }

    private static CrossPlatformWorkspaceManager instance;

    // Configuration options
    private boolean useEmbeddedData = false;
    private boolean enableInteractiveResolution = true;
    private boolean enableAutomaticRecalculation = false;
    private boolean collectDiagnosticData = true;

    // Resolution statistics
    private final Map<String, ResolutionStats> resolutionStats = new HashMap<>();

    private final PathConfigurationProvider configProvider = Lookup.getDefault().lookup(PathConfigurationProvider.class);

    // Add these fields to store registered locations
    private final Map<String, File> registeredStructureDirectories = new ConcurrentHashMap<>();
    private String currentWorkspaceTimestamp = null;

    // Singleton access
    // Make getInstance() slightly more robust if needed
    public static synchronized CrossPlatformWorkspaceManager getInstance() {
        if (instance == null) {
            // Prefer lookup if available to ensure consistency with NB platform services
            instance = Lookup.getDefault().lookup(CrossPlatformWorkspaceManager.class);
            if (instance == null) {
                // Fallback to creating if lookup fails (shouldn't happen if @ServiceProvider is correct)
                LOG.warn("CrossPlatformWorkspaceManager not found via Lookup, creating new instance.");
                instance = new CrossPlatformWorkspaceManager();
            }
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

    public CrossPlatformWorkspaceManager() {
        loadPreferences();
    }

    // --- Implementation of StructureDirectoryRegistry ---
    @Override
    public synchronized void registerStructureDirectories(Map<String, File> structureDirs, String timestamp) {
        registeredStructureDirectories.clear(); // Clear previous registrations
        if (structureDirs != null) {
            registeredStructureDirectories.putAll(structureDirs);
        }
        this.currentWorkspaceTimestamp = timestamp;
        LOG.info("Registered " + (structureDirs != null ? structureDirs.size() : 0)
                + " structure directories with timestamp " + timestamp);
        // Log the actual paths for debugging
        if (structureDirs != null) {
            structureDirs.forEach((name, dir) -> LOG.info("  Registered: " + name + " -> " + dir.getAbsolutePath()));
        }
    }

    // --- End of Implementation ---
    // Add a getter for the timestamp if needed elsewhere
    public String getCurrentWorkspaceTimestamp() {
        return currentWorkspaceTimestamp;
    }

    /**
     * Helper method to get the count of registered directories for logging.
     *
     * @return The number of registered structure directories.
     */
    public synchronized int getRegisteredStructureDirectoriesCount() {
        return registeredStructureDirectories.size();
    }

    /**
     * Provides direct access to the registered directories map, primarily for
     * debugging or advanced scenarios. Use with caution, do not modify the
     * returned map directly.
     *
     * @return An unmodifiable view of the registered directories.
     */
    public synchronized Map<String, File> getRegisteredStructureDirectories() {
        return Collections.unmodifiableMap(registeredStructureDirectories);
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
     * @param fileType The type of file to resolve (e.g., "nma", "corr")
     * @return The resolved file path
     */
    public Optional<File> resolveFilePath(Structure structure, StorableNMAResult storableResult, String fileType) {
        if (structure == null || storableResult == null || fileType == null) {
            LOG.warn("resolveFilePath called with null parameters. Structure: " + structure + ", Result: " + storableResult + ", FileType: " + fileType);
            return Optional.empty();
        }

        String structureName = structure.getName();
        LOG.info("Resolving '" + fileType + "' file path for structure '" + structureName + "'");

        // ===== START: NEW PRIORITY CHECKS =====
        // CRITICAL NEW STEP 1: Check registered structure directories from THIS workspace load FIRST
        if (!registeredStructureDirectories.isEmpty() && registeredStructureDirectories.containsKey(structureName)) {
            File structureDir = registeredStructureDirectories.get(structureName);
            if (structureDir != null && structureDir.exists() && structureDir.isDirectory()) {
                // Construct the expected file path within the registered directory
                String expectedFilename = structureName + "_" + fileType + ".dat";
                File targetFile = new File(structureDir, expectedFilename);

                LOG.debug("Checking registered structure directory: " + targetFile.getAbsolutePath());
                if (targetFile.exists() && targetFile.isFile() && targetFile.length() > 0) {
                    LOG.info("Found file in registered structure directory (High Priority): " + targetFile.getAbsolutePath());
                    // Ensure associated sphere file also exists if needed
                    if (fileType.endsWith("-nma")) { // Check for both "nma" and "combine-nma", etc.
                        File sphereFile = new File(targetFile.getAbsolutePath() + ".sphere");
                        if (!sphereFile.exists()) {
                            LOG.warn("Data file found in registered dir, but sphere file is missing: " + sphereFile.getAbsolutePath());
                            // Proceed anyway, validation happens later
                        }
                    }
                    return Optional.of(targetFile);
                } else {
                    LOG.debug("File not found at registered path: " + targetFile.getAbsolutePath());
                }
            } else {
                LOG.warn("Registered directory for " + structureName + " is invalid or null: " + structureDir);
            }
        } else {
            LOG.debug("Structure '" + structureName + "' not found in registered directories or registry is empty.");
        }

        // CRITICAL NEW STEP 2: Check the PERMANENT <caver3>/<struct>_<timestamp> location directly
        // This is where the file SHOULD be after transfer.
        if (currentWorkspaceTimestamp != null) {
            File caver3Dir = null;
            try {
                // Attempt to get caver_home reliably
                String caverHomePath = (String) Lookup.getDefault().lookup(Configuration.class)
                        .getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                if (caverHomePath != null) {
                    caver3Dir = new File(new File(caverHomePath), CAVER_3_DIR);
                } else {
                    LOG.warn("CAVER_HOME_DIR configuration parameter not found!");
                    // Fallback to user home based path (less reliable)
                    caver3Dir = new File(System.getProperty("user.home"), "nmanalyst/" + CAVER_3_DIR);
                }

                if (caver3Dir != null) {
                    File timestampedDir = new File(caver3Dir, structureName + "_" + currentWorkspaceTimestamp);
                    String expectedFilename = structureName + "_" + fileType + ".dat";
                    File targetFile = new File(timestampedDir, expectedFilename);

                    LOG.debug("Checking permanent timestamped directory: " + targetFile.getAbsolutePath());
                    if (targetFile.exists() && targetFile.isFile() && targetFile.length() > 0) {
                        LOG.info("Found file in permanent timestamped directory (High Priority): " + targetFile.getAbsolutePath());
                        return Optional.of(targetFile);
                    } else {
                        LOG.debug("File not found at permanent timestamped path: " + targetFile.getAbsolutePath());
                    }
                }
            } catch (Exception e) {
                LOG.error("Error determining caver3 directory path", e);
            }
        } else {
            LOG.debug("Current workspace timestamp is null, skipping permanent timestamped directory check.");
        }
        // ===== END: NEW PRIORITY CHECKS =====

        // Start resolution statistics (keep existing logic)
        ResolutionStats stats = resolutionStats.computeIfAbsent(structureName, k -> new ResolutionStats());
        stats.totalResolutionAttempts++;

        // PRIORITIZE: Try relative path resolution if available (kept from original)
        if (storableResult.relativeComputationPath != null && !storableResult.relativeComputationPath.isEmpty() && !"__ABSOLUTE_PATH__".equals(storableResult.relativeComputationPath)) {
            LOG.debug("Attempting resolution via relative path: " + storableResult.relativeComputationPath);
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
                    // Construct expected filename consistently
                    String expectedFilename = structureName + "_" + fileType + ".dat";
                    File dataFile = new File(resolvedDir, expectedFilename);

                    LOG.debug("Checking relative path location: " + dataFile.getAbsolutePath());
                    if (dataFile.exists() && dataFile.isFile() && dataFile.length() > 0) {
                        LOG.info("Successfully resolved file via relative path: " + dataFile.getAbsolutePath());
                        stats.successfulResolutions++; // Assuming relative path success counts
                        return Optional.of(dataFile);
                    }
                }
            } catch (Exception e) {
                LOG.error("Error resolving relative path: " + e.getMessage(), e);
            }
        }

        // 2. Try to resolve the computation directory
        LOG.debug("Attempting resolution via original computation directory.");
        File computationDir = null;
        if (storableResult.computationDirectory != null) {
            // Use the enhanced getResolvedComputationDirectory method
            computationDir = storableResult.getResolvedComputationDirectory(structureName); // Assumes this method handles path issues

            if (computationDir != null && computationDir.exists()) {
                String expectedFilename = structureName + "_" + fileType + ".dat";
                File dataFile = new File(computationDir, expectedFilename);
                LOG.debug("Checking original computation directory: " + dataFile.getAbsolutePath());
                if (dataFile.exists() && dataFile.isFile() && dataFile.length() > 0) {
                    LOG.info("Found file in resolved original computation directory: " + dataFile.getAbsolutePath());
                    stats.successfulResolutions++;
                    return Optional.of(dataFile);
                } else if (computationDir.getName().equals(structureName + "_" + fileType + ".dat") && computationDir.isFile()) {
                    // Handle case where computationDirectory *is* the file path itself
                    LOG.info("Original computation directory IS the file: " + computationDir.getAbsolutePath());
                    stats.successfulResolutions++;
                    return Optional.of(computationDir);
                }
            } else {
                LOG.debug("Resolved original computation directory does not exist or is invalid: " + computationDir);
            }
        } else {
            LOG.debug("Original computation directory in StorableNMAResult is null.");
        }

        // 3. Try the PathResolver for platform-specific resolution
        LOG.debug("Attempting resolution via PathResolver transformation.");
        PathResolver pathResolver = PathResolverFactory.getInstance();
        if (pathResolver != null) {
            // Pass the *original* computation directory path (if available) or construct one
            File originalFileForResolver = (storableResult.computationDirectory != null)
                    ? new File(storableResult.computationDirectory, structureName + "_" + fileType + ".dat")
                    : null; // Or potentially construct from storableResult fields if computationDirectory is unreliable

            Optional<File> resolvedFile = pathResolver.resolveFilePath(
                    originalFileForResolver,
                    storableResult.relativeComputationPath,
                    fileType,
                    structureName
            );

            if (resolvedFile.isPresent()) {
                // ... (existing verification for directory vs file, size > 0)
                File file = resolvedFile.get();
                if (file.exists() && file.isFile() && file.length() > 0) {
                    LOG.info("PathResolver successfully resolved and verified file: " + file.getAbsolutePath());
                    stats.successfulResolutions++; // Count resolver success
                    return resolvedFile;
                } else {
                    LOG.warn("PathResolver returned a file, but it's invalid (doesn't exist, is dir, or empty): " + file.getAbsolutePath());
                }
            } else {
                LOG.debug("PathResolver did not find a match.");
            }
        } else {
            LOG.warn("PathResolver instance is not available.");
        }

        // Try ResourceManager (keep existing logic)
        LOG.debug("Attempting resolution via ResourceManager.");
        Optional<File> resourceFile = ResourceManager.findResourceByType(structureName, fileType);
        if (resourceFile.isPresent()) {
            // ... (existing ResourceManager logic) ...
            LOG.info("Found resource in platform-agnostic storage for " + structureName);
            stats.resourceStorageUsed = true;
            stats.successfulResolutions++; // Count resource manager success
            return resourceFile;
        }

        // Try fast, prioritized deep search (keep existing logic, now lower priority)
        LOG.debug("Attempting resolution via deep search.");
        try {
            Optional<File> foundFile = findDataFileWithTimeout(structureName, fileType, 15); // 15 second timeout
            if (foundFile.isPresent()) {
                LOG.info("Found file through deep search: " + foundFile.get().getAbsolutePath());
                stats.deepSearchUsed = true;
                stats.successfulResolutions++; // Count deep search success
                return foundFile;
            }
        } catch (Exception e) {
            LOG.warn("Deep search error: " + e.getMessage());
        }

        // Check workspace temporary directory (keep existing logic, lowest priority fallback)
        LOG.debug("Attempting resolution via workspace temporary directory.");
        // ... (existing logic checking WorkspaceController's temp folder) ...
        File workspaceTempDir = Lookup.getDefault().lookup(WorkspaceController.class).getTempFolder();
        if (workspaceTempDir != null && workspaceTempDir.exists()) {
            // Check inside the 'data' subdir of the temp extraction folder
            File tempDataDir = new File(workspaceTempDir, "data");
            if (tempDataDir.exists() && tempDataDir.isDirectory()) {
                // Check inside the structure-specific subdir within 'data'
                File tempStructureDir = new File(tempDataDir, structureName);
                if (tempStructureDir.exists() && tempStructureDir.isDirectory()) {
                    String expectedFilename = structureName + "_" + fileType + ".dat";
                    File dataFile = new File(tempStructureDir, expectedFilename);
                    LOG.debug("Checking fallback temp location: " + dataFile.getAbsolutePath());
                    if (dataFile.exists() && dataFile.isFile() && dataFile.length() > 0) {
                        LOG.warn("Found file in workspace temporary directory (Fallback): " + dataFile.getAbsolutePath());
                        // This indicates the transfer likely failed, but we found the file.
                        stats.successfulResolutions++; // Count temp fallback success
                        return Optional.of(dataFile);
                    }
                }
            }
        }

        // Resolution failed - return empty (keep existing logic)
        stats.failedResolutions++;
        LOG.error("Failed to resolve '" + fileType + "' file for structure '" + structureName + "' using all strategies.");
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
