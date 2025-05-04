/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import com.caversoft.loader.TrajectoryPlaceholderRegistry;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.workspace.ExtraDataSourceRegistry;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceStateListener;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 * Enhanced listener that manages trajectory data during workspace save/load
 * operations. This implementation creates temporary placeholder files to
 * prevent NoSuchFileException during workspace saving and restores the original
 * state afterward.
 */
public class EnhancedTrajectoryWorkspaceListener implements WorkspaceDataListener, WorkspaceStateListener {

    private static final String TRAJECTORY_MANIFEST_SUFFIX = "-manifest.txt"; // Use suffix
    private static final String TRAJECTORY_MANIFEST = "trajectory-manifest.txt";
    private static final Log LOG = new Log(EnhancedTrajectoryWorkspaceListener.class);
    private static final int BATCH_SIZE = 500; // For large trajectory processing

    // Thread safety and state management
    private final Object lockObject = new Object();
    private volatile boolean isProcessing = false;

    // Maps to store original state and temporary files (thread-safe versions)
    private final Map<Structure, List<File>> originalSourcesMap = new ConcurrentHashMap<>();
    private final List<File> temporaryPlaceholderFiles = new ArrayList<>();
    private File tempRootDir = null;

    /**
     * Get NMAController - use lazy initialization to avoid circular dependency
     */
    private NMAController getNMAController() {
        return Lookup.getDefault().lookup(NMAController.class);
    }

    /**
     * Get StructureController - use lazy initialization to avoid circular
     * dependency
     */
    private StructureController getStructureController() {
        return Lookup.getDefault().lookup(StructureController.class);
    }

    /**
     * Get WorkspaceController - use lazy initialization to avoid circular
     * dependency
     */
    private WorkspaceController getWorkspaceController() {
        return Lookup.getDefault().lookup(WorkspaceController.class);
    }

    @Override
    public void onWorkspaceSaveStarted() {
        // DO NOT modify structure sources here.
        // Optional: Clear any state leftover from previous saves if necessary.
        LOG.info("Workspace save started (EnhancedTrajectoryWorkspaceListener). No state modification performed.");
        originalSourcesMap.clear(); // Clear if it was used only temporarily before
    }

    @Override
    public void onWorkspaceSaveFinished() {
        // Nothing to restore or clean up here anymore regarding sources
        LOG.info("Workspace save finished (EnhancedTrajectoryWorkspaceListener).");
        originalSourcesMap.clear(); // Clear if map was used
    }

    /**
     * Check available disk space before creating temporary files
     */
    private boolean checkDiskSpace(Structure structure, File tempDir) {
        // Get required space (rough estimate)
        long requiredSpace = structure.getSources().size() * 1024; // Assume 1KB per file

        // Get available space
        long availableSpace = tempDir.getFreeSpace();

        if (availableSpace < requiredSpace) {
            LOG.error("Insufficient disk space for trajectory placeholders: "
                    + "required=" + requiredSpace + ", available=" + availableSpace);
            return false;
        }

        return true;
    }

    /**
     * Backs up the original sources list for a structure
     */
    private void backupOriginalSources(Structure structure) {
        // Create a deep copy of the original sources list
        List<File> originalSources = new ArrayList<>(structure.getSources());
        originalSourcesMap.put(structure, originalSources);

        LOG.debug("Backed up " + originalSources.size() + " source files for " + structure.getName());
    }

    /**
     * Creates temporary placeholder files for each source in a trajectory
     * structure and replaces the structure's sources list with these temporary
     * files
     */
    public void createTemporaryPlaceholders(Structure structure, File tempRootDir) throws IOException {
        List<File> originalSources = structure.getSources();
        List<File> temporaryFiles = new ArrayList<>();

        // Create a structure-specific directory
        File structureTempDir = new File(tempRootDir, structure.getName() + "_placeholders");
        structureTempDir.mkdirs();

        // Register the source pattern for later reconstruction
        if (!originalSources.isEmpty()) {
            TrajectoryPlaceholderRegistry.getInstance().registerSourcePattern(
                    structure.getName(),
                    originalSources.get(0).getAbsolutePath()
            );
        }

        // Handle large trajectories with batch processing
        if (originalSources.size() > BATCH_SIZE) {
            LOG.info("Large trajectory detected for " + structure.getName() + " with "
                    + originalSources.size() + " snapshots - using batch processing");

            int totalBatches = (originalSources.size() + BATCH_SIZE - 1) / BATCH_SIZE;

            for (int batch = 0; batch < totalBatches; batch++) {
                int start = batch * BATCH_SIZE;
                int end = Math.min((batch + 1) * BATCH_SIZE, originalSources.size());

                LOG.debug("Processing batch " + (batch + 1) + "/" + totalBatches
                        + " (files " + start + " to " + (end - 1) + ")");

                processBatchOfSources(originalSources.subList(start, end),
                        temporaryFiles, structureTempDir);
            }
        } else {
            // Standard processing for normal-sized trajectories
            processBatchOfSources(originalSources, temporaryFiles, structureTempDir);
        }

        // Replace structure's sources with the temporary files
        structure.setSources(temporaryFiles);
        LOG.debug("Replaced " + originalSources.size() + " source files with marked placeholders");
    }

    /**
     * Process a batch of source files
     */
    private void processBatchOfSources(List<File> sources, List<File> temporaryFiles, File tempDir)
            throws IOException {
        for (File source : sources) {
            // Create placeholder only
            File tempFile = new File(tempDir, source.getName());

            // Create minimal placeholder file with marker
            tempFile.createNewFile();
            TrajectoryPlaceholderRegistry.getInstance().markAsPlaceholder(tempFile);

            // Add to tracking lists
            temporaryFiles.add(tempFile);
            temporaryPlaceholderFiles.add(tempFile);
        }
    }

    /**
     * Recursively delete a directory
     */
    private void deleteDirectory(File directory) throws IOException {
        if (directory.exists()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        deleteDirectory(file);
                    } else {
                        Files.delete(file.toPath());
                    }
                }
            }
            Files.delete(directory.toPath());
        }
    }

    /**
     * Cleans up all temporary placeholder files
     */
    private void cleanupTemporaryFiles() {
        List<File> failedDeletions = new ArrayList<>();

        for (File file : temporaryPlaceholderFiles) {
            try {
                if (file.exists()) {
                    if (!file.delete()) {
                        // Handle files that couldn't be deleted
                        failedDeletions.add(file);
                        LOG.warn("Could not delete temporary file: " + file.getAbsolutePath());
                    } else {
                        LOG.debug("Deleted temporary file: " + file.getAbsolutePath());
                    }
                }
            } catch (Exception e) {
                failedDeletions.add(file);
                LOG.warn("Failed to delete temporary file: " + file.getAbsolutePath(), e);
            }
        }

        // Schedule delayed cleanup for files that couldn't be deleted immediately
        if (!failedDeletions.isEmpty()) {
            LOG.warn("Scheduling delayed cleanup for " + failedDeletions.size() + " files");
            scheduleDelayedCleanup(failedDeletions);
        }

        temporaryPlaceholderFiles.removeAll(failedDeletions);
    }

    /**
     * Schedule delayed cleanup for files that couldn't be deleted immediately
     */
    private void scheduleDelayedCleanup(final List<File> files) {
        Thread cleanupThread = new Thread(() -> {
            try {
                // Wait briefly to allow file handles to be released
                Thread.sleep(2000);

                for (File file : files) {
                    try {
                        if (file.exists() && file.delete()) {
                            LOG.debug("Delayed cleanup succeeded for: " + file.getAbsolutePath());
                        }
                    } catch (Exception e) {
                        LOG.warn("Delayed cleanup failed for: " + file.getAbsolutePath());
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        cleanupThread.setName("DelayedTrajectoryCleanup");
        cleanupThread.setDaemon(true);
        cleanupThread.start();
    }

    // Helper to determine if a structure is currently treated as a placeholder trajectory
    private boolean isPlaceholderTrajectory(Structure s) {
        if (s == null || !s.isDynamic()) {
            return false;
        }
        List<File> sources = s.getSources();
        // Check if sources look like placeholders AND if registered in the placeholder registry
        return sources != null && !sources.isEmpty()
                && sources.stream().anyMatch(f -> f != null && TrajectoryPlaceholderRegistry.getInstance().isPlaceholder(f));
        // Or use a dedicated flag if set on the Structure object: return s.isPlaceholder();
    }

    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) {
        LOG.info("EnhancedTrajectoryWorkspaceListener.saveExtraData called. saveInputData=" + saveInputData);

        List<List<File>> result = new ArrayList<>();
        NMAController nmaController = getNMAController();
        StructureController structureController = getStructureController();
        TrajectoryPlaceholderRegistry placeholderRegistry = TrajectoryPlaceholderRegistry.getInstance(); // Get registry

        if (nmaController == null || structureController == null) {
            LOG.error("Cannot save extra trajectory data: Controllers not available.");
            return result;
        }

        // Iterate through ALL structures known to the controller
        List<Structure> allStructures = structureController.getStructures();
        if (allStructures.isEmpty()) {
            LOG.debug("No structures found to process for extra data.");
            return result;
        }

        LOG.info("Checking " + allStructures.size() + " structures for placeholder trajectory manifests.");

        for (Structure structure : allStructures) {
            if (structure == null) {
                continue; // Safety check
            }
            String structureName = structure.getName();

            // Determine if THIS structure is a placeholder trajectory
            // Use a reliable method - check the registry AND/OR a potential flag on Structure object
            boolean isPlaceholder = placeholderRegistry.isPlaceholderStructure(structureName); // Need method in registry
            // Or: boolean isPlaceholder = structure.isPlaceholderTrajectory(); // If flag exists

            if (isPlaceholder) {
                LOG.info("Generating trajectory manifest for placeholder structure: [" + structureName + "]");
                try {
                    // Create a temporary manifest file
                    File manifestFile = File.createTempFile("trajectory-" + structureName + "-", TRAJECTORY_MANIFEST_SUFFIX);
                    manifestFile.deleteOnExit();
                    LOG.debug("  Manifest target file: " + manifestFile.getAbsolutePath());

                    // --- Get ORIGINAL PDB Path RELIABLY ---
                    // Ask the TrajectoryPlaceholderRegistry for the PDB it has registered for this name
                    File originalPdbFile = placeholderRegistry.getOriginalPdbFile(structureName);

                    try (BufferedWriter writer = new BufferedWriter(new FileWriter(manifestFile))) {
                        writer.write("# Trajectory manifest for " + structureName + "\n");
                        writer.write("STRUCTURE_NAME=" + structureName + "\n");

                        if (originalPdbFile != null && originalPdbFile.exists()) {
                            writer.write("ORIGINAL_PDB_PATH=" + originalPdbFile.getAbsolutePath() + "\n");
                            LOG.debug("  Manifest: Added ORIGINAL_PDB_PATH=" + originalPdbFile.getAbsolutePath());
                        } else {
                            LOG.error("  Manifest Generation Error: Cannot find registered original PDB for placeholder [" + structureName + "].");
                            writer.write("ORIGINAL_PDB_PATH=MISSING_OR_NOT_REGISTERED\n");
                        }

                        // --- Get Trajectory Parameters RELIABLY ---
                        // Get parameters associated *specifically with this structure* from NMAController
                        ModeTrajectory modeTraj = nmaController.getLatestActiveModeTrajectoryByStruct(structure);
                        if (modeTraj != null) {
                            writer.write("AMPLITUDE=" + modeTraj.getAmplitude() + "\n");
                            // Add other relevant parameters like mode index, steps, range etc.
                            // writer.write("MODE_INDEX=" + modeTraj.getModeIndex() + "\n");
                            // writer.write("STEPS=" + modeTraj.getSteps() + "\n");
                            LOG.debug("  Manifest: Added trajectory parameters for [" + structureName + "]");
                        } else {
                            LOG.error("  Manifest Generation Error: Could not retrieve ModeTrajectory state for [" + structureName + "].");
                        }

                        // --- Get Conceptual Placeholder Filenames RELIABLY ---
                        // Ask the TrajectoryPlaceholderRegistry for the list associated with this name
                        List<File> placeholderFiles = placeholderRegistry.getPlaceholderFiles(structureName);
                        writer.write("# Conceptual Placeholder Sources (" + (placeholderFiles != null ? placeholderFiles.size() : 0) + ")\n");
                        if (placeholderFiles != null && !placeholderFiles.isEmpty()) {
                            for (File sourcePlaceholder : placeholderFiles) {
                                // Write ONLY the filename
                                writer.write("PLACEHOLDER_SOURCE=" + sourcePlaceholder.getName() + "\n");
                            }
                            LOG.debug("  Manifest: Added " + placeholderFiles.size() + " PLACEHOLDER_SOURCE filenames retrieved from registry for [" + structureName + "].");
                        } else {
                            LOG.error("  Manifest Generation Error: Could not retrieve placeholder filenames from registry for [" + structureName + "].");
                        }

                        writer.write("\n# Additional metadata\n");
                        writer.write("SAVE_TIMESTAMP=" + System.currentTimeMillis() + "\n");
                    }

                    // Collect files for this structure's extra data list
                    List<File> filesForThisStructure = new ArrayList<>();
                    filesForThisStructure.add(manifestFile);
                    // Optionally add the original PDB if saveInputData is true
                    if (saveInputData && originalPdbFile != null && originalPdbFile.exists()) {
                        LOG.debug("  Adding original PDB [" + originalPdbFile.getName() + "] to save list for [" + structureName + "].");
                        filesForThisStructure.add(originalPdbFile);
                    }
                    result.add(filesForThisStructure);
                    LOG.info("Created manifest and collected files for placeholder structure [" + structureName + "]");

                } catch (Exception e) {
                    LOG.error("Error creating trajectory manifest for placeholder structure [" + structureName + "]", e);
                }
            } else {
                LOG.debug("Structure [" + structureName + "] is not a placeholder trajectory. No manifest generated by this listener.");
                // Ensure an empty list is added to maintain index correspondence if LoaderController relies on it
                // Though ideally, the workspace save/load mechanism should handle optional data listeners better.
                // result.add(new ArrayList<>()); // Add empty list only if index matching is strictly needed later
            }
        } // End loop over structures
        return result;
    }

    /**
     * Find the original source file for a structure (not a placeholder)
     *
     * @param structure The structure to find the source for
     * @return The original source file or null if not found
     */
    private File findOriginalSourceFile(Structure structure) {
        // First check backup sources from onWorkspaceSaveStarted
        List<File> originalSources = originalSourcesMap.get(structure);
        if (originalSources != null && !originalSources.isEmpty()) {
            // First source is usually the original PDB
            return originalSources.get(0);
        }

        // Check if any source matches the structure's name (base PDB file)
        String structureName = structure.getName();
        for (File source : structure.getSources()) {
            if (source.getName().startsWith(structureName + ".")
                    || source.getName().equals(structureName + ".pdb")) {
                return source;
            }
        }

        // Check source filename from structure
        String sourceFileName = structure.getSourceFileName();
        if (sourceFileName != null && !sourceFileName.isEmpty()) {
            File parent = structure.getSources().isEmpty() ? null
                    : structure.getSources().get(0).getParentFile();
            if (parent != null) {
                File candidate = new File(parent, sourceFileName);
                if (candidate.exists()) {
                    return candidate;
                }
            }
        }

        // Fallback to first source
        return structure.getSources().isEmpty() ? null : structure.getSources().get(0);
    }

    // loadExtraData needs refinement to use the PARSED manifest data correctly
    @Override
    public void loadExtraData(File enhancedTrajectoryListenerExtraDir) throws Exception {
        LOG.info("EnhancedTrajectoryWorkspaceListener.loadExtraData: Processing extra data from: " + enhancedTrajectoryListenerExtraDir.getAbsolutePath());

        List<File> manifestFiles = findManifestFilesRecursively(enhancedTrajectoryListenerExtraDir);
        if (manifestFiles.isEmpty()) {
            LOG.debug("No trajectory manifests found.");
            return;
        }
        LOG.info("Found " + manifestFiles.size() + " trajectory manifests");

        TrajectoryPlaceholderRegistry placeholderRegistry = TrajectoryPlaceholderRegistry.getInstance();
        ExtraDataSourceRegistry loaderRegistry = Lookup.getDefault().lookup(ExtraDataSourceRegistry.class); // Get Loader's registry

        for (File manifestFile : manifestFiles) {
            LOG.debug("Parsing manifest file: " + manifestFile.getAbsolutePath());
            try {
                Map<String, String> properties = parseManifestFile(manifestFile);
                String structureName = properties.get("STRUCTURE_NAME");

                if (structureName != null) {
                    LOG.info("Processing manifest for structure: [" + structureName + "]");

                    // 1. Register Conceptual Placeholders from Manifest
                    List<String> placeholderNames = extractPlaceholderNames(properties);
                    if (!placeholderNames.isEmpty()) {
                        List<File> placeholderFiles = placeholderNames.stream().map(File::new).collect(Collectors.toList());
                        placeholderRegistry.registerPlaceholderFiles(structureName, placeholderFiles);
                        LOG.debug("Registered " + placeholderFiles.size() + " conceptual placeholder filenames for [" + structureName + "] from manifest.");
                    }

                    // 2. Find and Register the *Actual* PDB file (potentially packaged with manifest)
                    String originalPdbPathStr = properties.get("ORIGINAL_PDB_PATH");
                    File actualPdbFile = null;
                    if (originalPdbPathStr != null && !originalPdbPathStr.equals("MISSING_OR_NOT_REGISTERED")) {
                        File expectedPdbName = new File(originalPdbPathStr); // Use it mainly for the name
                        File pdbAlongsideManifest = new File(manifestFile.getParentFile(), expectedPdbName.getName());

                        if (pdbAlongsideManifest.exists() && pdbAlongsideManifest.isFile()) {
                            LOG.info("Found PDB file [" + pdbAlongsideManifest.getName() + "] alongside manifest for [" + structureName + "].");
                            actualPdbFile = pdbAlongsideManifest;
                        } else {
                            LOG.warn("PDB path found in manifest [" + originalPdbPathStr + "] but file not found alongside manifest for [" + structureName + "]. LoaderController registry MUST have the correct path.");
                            // Attempt to find it in the LoaderController registry just in case
                            Optional<File> loaderRegOpt = (loaderRegistry != null) ? loaderRegistry.getRegisteredExtraSource(structureName) : Optional.empty();
                            if (loaderRegOpt.isPresent()) {
                                actualPdbFile = loaderRegOpt.get();
                                LOG.warn("Using PDB file from LoaderController registry as fallback: " + actualPdbFile.getAbsolutePath());
                            }
                        }
                    }

                    if (actualPdbFile != null) {
                        placeholderRegistry.registerPdbFile(structureName, actualPdbFile);
                        // Ensure it's also in the LoaderController's registry if not already there
                        if (loaderRegistry != null && loaderRegistry.getRegisteredExtraSource(structureName).orElse(null) == null) {
                            LOG.info("Registering PDB found via manifest into LoaderController's ExtraDataSourceRegistry.");
                            loaderRegistry.registerExtraSources(Collections.singletonMap(structureName, actualPdbFile));
                        }
                    } else {
                        LOG.error("CRITICAL: Could not identify the original PDB file for placeholder structure [" + structureName + "] from manifest or Loader registry.");
                    }

                    // 3. Register other parameters (Amplitude, Mode Index, etc.) with TrajectoryPlaceholderRegistry
                    String amplitudeStr = properties.get("AMPLITUDE");
                    if (amplitudeStr != null) {
                        try {
                            placeholderRegistry.registerAmplitude(structureName, Float.parseFloat(amplitudeStr));
                        } catch (NumberFormatException e) {
                            LOG.warn("Could not parse AMPLITUDE from manifest for [" + structureName + "]");
                        }
                    }
                    // Register other params like MODE_INDEX, STEPS if they exist in manifest/registry

                } else {
                    LOG.warn("Manifest missing STRUCTURE_NAME: " + manifestFile.getAbsolutePath());
                }
            } catch (Exception e) {
                LOG.error("Error processing trajectory manifest: " + manifestFile.getAbsolutePath(), e);
            }
        }
        LOG.info("EnhancedTrajectoryWorkspaceListener.loadExtraData finished.");
    }

    // Helper to extract conceptual placeholder filenames from parsed manifest properties
    private List<String> extractPlaceholderNames(Map<String, String> properties) {
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            // Assuming manifest uses PLACEHOLDER_SOURCE=filename.pdb-amp format
            if ("PLACEHOLDER_SOURCE".equals(entry.getKey())) {
                names.add(entry.getValue()); // Add the filename stored in the value
            }
        }
        // Old format might have used SOURCE=absolute_path
        if (names.isEmpty() && properties.containsKey("SOURCE_PATHS")) {
            String[] paths = properties.get("SOURCE_PATHS").split("\\|");
            for (String path : paths) {
                if (!path.trim().isEmpty()) {
                    names.add(new File(path.trim()).getName()); // Extract just the name
                }
            }
        }
        return names;
    }

    /**
     * Recursively search for manifest files in directory structure
     */
    private List<File> findManifestFilesRecursively(File directory) {
        List<File> manifestFiles = new ArrayList<>();
        if (directory == null || !directory.isDirectory()) {
            return manifestFiles;
        }

        // Get all files in this directory
        File[] files = directory.listFiles();
        if (files == null) {
            return manifestFiles;
        }

        // Check each file/directory
        for (File file : files) {
            if (file.isDirectory()) {
                // Recursively search subdirectories
                manifestFiles.addAll(findManifestFilesRecursively(file));
            } else if (file.getName().equals(TRAJECTORY_MANIFEST)
                    || file.getName().endsWith("-manifest.txt")) {
                manifestFiles.add(file);
                LOG.debug("Found manifest file: " + file.getAbsolutePath());
            }
        }

        return manifestFiles;
    }

    /**
     * Parse a manifest file into a properties map
     */
    private Map<String, String> parseManifestFile(File manifestFile) throws IOException {
        Map<String, String> properties = new HashMap<>();
        List<String> lines = Files.readAllLines(manifestFile.toPath());

        List<String> sourceLines = new ArrayList<>();
        boolean inSourceSection = false;

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                if (line.startsWith("# Source patterns")) {
                    inSourceSection = true;
                } else if (line.startsWith("# Additional")) {
                    inSourceSection = false;
                }
                continue;
            }

            int equalPos = line.indexOf('=');
            if (equalPos > 0) {
                String key = line.substring(0, equalPos);
                String value = line.substring(equalPos + 1);

                if (key.equals("SOURCE") && inSourceSection) {
                    sourceLines.add(value);
                } else {
                    properties.put(key, value);
                }
            }
        }

        // Store all sources as a single joined string
        if (!sourceLines.isEmpty()) {
            properties.put("SOURCE_PATHS", String.join("|", sourceLines));
        }

        return properties;
    }

    @Override
    public void onWorkspaceLoadStarted() {
        // Initialize placeholder registry at the very beginning of workspace loading
        synchronized (lockObject) {
            LOG.info("Workspace load started - initializing trajectory placeholder registry");
            TrajectoryPlaceholderRegistry.getInstance().clear();
        }
    }

    @Override
    public void onWorkspaceLoadFinished() {
        // Nothing specific needed here
    }
}
