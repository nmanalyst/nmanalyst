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

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceStateListener;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.openide.util.Lookup;

/**
 * Enhanced listener that manages trajectory data during workspace save/load operations.
 * This implementation creates temporary placeholder files to prevent NoSuchFileException
 * during workspace saving and restores the original state afterward.
 */
public class EnhancedTrajectoryWorkspaceListener implements WorkspaceDataListener, WorkspaceStateListener {
    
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
     * Get StructureController - use lazy initialization to avoid circular dependency
     */
    private StructureController getStructureController() {
        return Lookup.getDefault().lookup(StructureController.class);
    }
    
    /**
     * Get WorkspaceController - use lazy initialization to avoid circular dependency
     */
    private WorkspaceController getWorkspaceController() {
        return Lookup.getDefault().lookup(WorkspaceController.class);
    }

    /**
     * Called when workspace save is started. This is where we create temporary 
     * placeholder files and back up original sources.
     */
    @Override
    public void onWorkspaceSaveStarted() {
        synchronized (lockObject) {
            if (isProcessing) {
                LOG.warn("Save operation already in progress - skipping duplicate call");
                return;
            }
            
            isProcessing = true;
            try {
                LOG.info("Workspace save started - preparing trajectory data");
                
                // Get controllers
                StructureController structureController = getStructureController();
                NMAController nmaController = getNMAController();
                
                // Find structures with trajectories
                List<Structure> structuresWithTrajectories = structureController.getStructures().stream()
                        .filter(s -> s.isDynamic() && s.getSnapshotCount() > 1)
                        .collect(Collectors.toList());
                
                if (structuresWithTrajectories.isEmpty()) {
                    LOG.info("No structures with trajectories found");
                    return;
                }
                
                // Create a root temporary directory
                try {
                    tempRootDir = getWorkspaceController().createTempDirectory("traj_placeholders");
                    LOG.debug("Created temporary directory at: " + tempRootDir.getAbsolutePath());
                } catch (IOException e) {
                    LOG.error("Failed to create temporary directory for trajectory placeholders", e);
                    return;
                }
                
                // Process each structure with a trajectory
                for (Structure structure : structuresWithTrajectories) {
                    try {
                        LOG.info("Processing trajectory for structure: " + structure.getName() + 
                                " with " + structure.getSnapshotCount() + " snapshots");
                        
                        // Check disk space before proceeding
                        if (!checkDiskSpace(structure, tempRootDir)) {
                            LOG.error("Skipping trajectory processing for " + structure.getName() + 
                                    " due to insufficient disk space");
                            continue;
                        }
                        
                        // Backup original sources
                        backupOriginalSources(structure);
                        
                        // Create temporary placeholder files
                        createTemporaryPlaceholders(structure, tempRootDir);
                        
                        LOG.info("Successfully prepared trajectory for: " + structure.getName());
                    } catch (Exception e) {
                        LOG.error("Error preparing trajectory for structure: " + structure.getName(), e);
                        
                        // Try to restore original sources if processing failed
                        if (originalSourcesMap.containsKey(structure)) {
                            structure.setSources(originalSourcesMap.get(structure));
                            LOG.info("Restored original sources after error for: " + structure.getName());
                        }
                    }
                }
            } finally {
                isProcessing = false;
            }
        }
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
            LOG.error("Insufficient disk space for trajectory placeholders: " +
                    "required=" + requiredSpace + ", available=" + availableSpace);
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
     * Creates temporary placeholder files for each source in a trajectory structure
     * and replaces the structure's sources list with these temporary files
     */
    private void createTemporaryPlaceholders(Structure structure, File tempRootDir) throws IOException {
        List<File> originalSources = structure.getSources();
        List<File> temporaryFiles = new ArrayList<>();
        
        // Create a structure-specific directory
        File structureTempDir = new File(tempRootDir, structure.getName() + "_placeholders");
        structureTempDir.mkdirs();
        
        // Handle large trajectories with batch processing
        if (originalSources.size() > BATCH_SIZE) {
            LOG.info("Large trajectory detected for " + structure.getName() + " with " + 
                    originalSources.size() + " snapshots - using batch processing");
                    
            int totalBatches = (originalSources.size() + BATCH_SIZE - 1) / BATCH_SIZE;
            
            for (int batch = 0; batch < totalBatches; batch++) {
                int start = batch * BATCH_SIZE;
                int end = Math.min((batch + 1) * BATCH_SIZE, originalSources.size());
                
                LOG.debug("Processing batch " + (batch + 1) + "/" + totalBatches + 
                        " (files " + start + " to " + (end - 1) + ")");
                
                processBatchOfSources(originalSources.subList(start, end), 
                        temporaryFiles, structureTempDir);
            }
        } else {
            // Standard processing for normal-sized trajectories
            processBatchOfSources(originalSources, temporaryFiles, structureTempDir);
        }
        
        // Replace structure's sources with the temporary files
        structure.setSources(temporaryFiles);
        LOG.debug("Replaced " + originalSources.size() + " source files with temporary placeholders");
    }
    
    /**
     * Process a batch of source files
     */
    private void processBatchOfSources(List<File> sources, List<File> temporaryFiles, File tempDir) 
            throws IOException {
        for (File source : sources) {
            if (source.exists()) {
                // Use existing file if it exists (optimization)
                temporaryFiles.add(source);
                LOG.debug("Using existing file: " + source.getAbsolutePath());
            } else {
                // Create placeholder only for non-existent files
                File tempFile = new File(tempDir, source.getName());
                
                // Create minimal empty file (faster than writing content)
                tempFile.createNewFile();
                
                // Add to our tracking list
                temporaryFiles.add(tempFile);
                temporaryPlaceholderFiles.add(tempFile);
            }
        }
    }

    /**
     * Called when workspace save is finished. This is where we restore original 
     * sources and clean up temporary files.
     */
    @Override
    public void onWorkspaceSaveFinished() {
        synchronized (lockObject) {
            try {
                LOG.info("Workspace save finished - restoring trajectory data");
                
                // Restore original sources for each structure
                for (Map.Entry<Structure, List<File>> entry : originalSourcesMap.entrySet()) {
                    Structure structure = entry.getKey();
                    List<File> originalSources = entry.getValue();
                    
                    // Restore original sources
                    structure.setSources(originalSources);
                    LOG.debug("Restored original sources for: " + structure.getName());
                }
                
                // Clean up temporary files
                cleanupTemporaryFiles();
                
                // Clean up temporary root directory
                if (tempRootDir != null && tempRootDir.exists()) {
                    try {
                        deleteDirectory(tempRootDir);
                        LOG.debug("Deleted temporary directory: " + tempRootDir.getAbsolutePath());
                    } catch (IOException e) {
                        LOG.warn("Failed to delete temporary directory: " + tempRootDir.getAbsolutePath(), e);
                    }
                    tempRootDir = null;
                }
            } finally {
                // Clear our tracking maps
                originalSourcesMap.clear();
            }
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

    /**
     * Save extra data for trajectories when requested by workspace controller
     */
    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) {
        // Get controllers
        NMAController nmaController = getNMAController();
        StructureController structureController = getStructureController();
        
        List<List<File>> result = new ArrayList<>();
        
        // Only process structures with trajectories
        List<Structure> structures = structureController.getStructures().stream()
                .filter(s -> s.isDynamic() && s.getSnapshotCount() > 1)
                .collect(Collectors.toList());
                
        if (structures.isEmpty()) {
            LOG.debug("No structures with trajectories found for extra data");
            return result;
        }
        
        LOG.info("Creating trajectory manifests for " + structures.size() + " structures");
        
        // For each structure with a trajectory, create a manifest file with source pattern
        for (Structure structure : structures) {
            try {
                // Create a temporary manifest file
                File manifestFile = File.createTempFile("trajectory-", "-manifest.txt");
                manifestFile.deleteOnExit();
                
                // Write trajectory information to manifest
                try (BufferedWriter writer = new BufferedWriter(new FileWriter(manifestFile))) {
                    writer.write("# Trajectory manifest for " + structure.getName() + "\n");
                    writer.write("STRUCTURE_NAME=" + structure.getName() + "\n");
                    
                    if (!structure.getSources().isEmpty()) {
                        writer.write("BASE_SOURCE=" + structure.getSources().get(0).getAbsolutePath() + "\n");
                    }
                    
                    writer.write("SNAPSHOT_COUNT=" + structure.getSnapshotCount() + "\n");
                    
                    // Get ModeTrajectory if available
                    ModeTrajectory modeTraj = nmaController.getTopCompModeTrajectory(structure);
                    if (modeTraj != null) {
                        writer.write("AMPLITUDE=" + modeTraj.getAmplitude() + "\n");
                        writer.write("TRAJ_RANGE=" + modeTraj.getTrajRangeNegPos() + "\n");
                        
                        // Write active mode numbers
                        List<Integer> activeModes = nmaController.getActiveTrajectoryModeNumbers(structure);
                        if (activeModes != null && !activeModes.isEmpty()) {
                            writer.write("ACTIVE_MODES=" + String.join(",", 
                                    activeModes.stream()
                                            .map(Object::toString)
                                            .collect(Collectors.toList())) + "\n");
                        }
                    }
                    
                    // Write actual source patterns
                    writer.write("# Source patterns\n");
                    List<File> originalSources = originalSourcesMap.getOrDefault(structure, structure.getSources());
                    for (File source : originalSources) {
                        writer.write("SOURCE=" + source.getAbsolutePath() + "\n");
                    }
                    
                    // Write additional metadata for debugging
                    writer.write("\n# Additional metadata\n");
                    writer.write("SAVE_TIMESTAMP=" + System.currentTimeMillis() + "\n");
                    writer.write("INITIAL_SNAPSHOT_ID=" + nmaController.getActiveInitialStructureSnapshotIdByStruct(structure) + "\n");
                }
                
                // Add to result
                List<File> files = new ArrayList<>();
                files.add(manifestFile);
                result.add(files);
                
                LOG.info("Created trajectory manifest for " + structure.getName());
                
            } catch (IOException e) {
                LOG.error("Error creating trajectory manifest for " + structure.getName(), e);
            }
        }
        
        return result;
    }

    /**
     * Load extra data for trajectories when workspace is loaded
     */
    @Override
    public void loadExtraData(File file) {
        // Trajectory loading is handled by the NMAController.load method through
        // the StorableNMATrajectory class, so we don't need additional processing here
        LOG.debug("Extra trajectory data loading delegated to NMAController");
    }

    @Override
    public void onWorkspaceLoadStarted() {
        // Nothing specific needed here
    }

    @Override
    public void onWorkspaceLoadFinished() {
        // Nothing specific needed here
    }
}