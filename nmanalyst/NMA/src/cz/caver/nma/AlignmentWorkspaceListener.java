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
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceStateListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Workspace listener that handles saving and loading of Mustang structural
 * alignment files. This ensures alignment data is embedded within the workspace
 * archive for portability.
 */
@ServiceProvider(service = WorkspaceDataListener.class)
public class AlignmentWorkspaceListener implements WorkspaceDataListener, WorkspaceStateListener {

    private static final Log LOG = new Log(AlignmentWorkspaceListener.class);
    private static final String ALIGNMENT_MANIFEST = "alignment-manifest.txt";

    // Expected Mustang output files
    private static final String[] MUSTANG_FILE_SUFFIXES = {
        ".afasta", // Alignment file
        ".pdb", // Aligned structures PDB
        ".rms_rot" // RMSD and rotation matrices
    };

    private NMAController getNMAController() {
        return Lookup.getDefault().lookup(NMAController.class);
    }

    private WorkspaceController getWorkspaceController() {
        return Lookup.getDefault().lookup(WorkspaceController.class);
    }

    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception {
        LOG.info("AlignmentWorkspaceListener.saveExtraData called. saveInputData=" + saveInputData);

        List<List<File>> result = new ArrayList<>();
        NMAController nmaController = getNMAController();

        if (nmaController == null) {
            LOG.error("Cannot save alignment data: NMAController not available.");
            return result;
        }

        // Get the Mustang wrapper with alignment results
        Map.Entry<List<Structure>, MustangWrapper> mustangEntry = nmaController.getMustangWrapperMapByStructList();
        if (mustangEntry == null || mustangEntry.getValue() == null) {
            LOG.info("No structural alignment data to save.");
            return result;
        }

        MustangWrapper mustangWrapper = mustangEntry.getValue();
        File outputFile = mustangWrapper.getOutputFile();

        if (outputFile == null) {
            LOG.warn("Mustang output file path is null.");
            return result;
        }

        // outputFile is the base path (e.g., .../session_xxx/testMustang)
        // The actual files have extensions appended
        File mustangDir = outputFile.getParentFile();
        String baseFileName = outputFile.getName();

        // Verify that at least one Mustang output file exists
        boolean hasAlignmentFiles = false;
        for (String suffix : MUSTANG_FILE_SUFFIXES) {
            File mustangFile = new File(mustangDir, baseFileName + suffix);
            if (mustangFile.exists()) {
                hasAlignmentFiles = true;
                break;
            }
        }

        if (!hasAlignmentFiles) {
            LOG.warn("No Mustang alignment files found in: " + mustangDir.getAbsolutePath());
            return result;
        }

        LOG.info("Saving Mustang alignment files from: " + mustangDir.getAbsolutePath());
        LOG.info("Base filename: " + baseFileName);

        // Collect all Mustang output files
        List<File> alignmentFiles = new ArrayList<>();

        for (String suffix : MUSTANG_FILE_SUFFIXES) {
            File mustangFile = new File(mustangDir, baseFileName + suffix);
            if (mustangFile.exists()) {
                LOG.info("Found Mustang file: " + mustangFile.getName());
                alignmentFiles.add(mustangFile);
            } else {
                LOG.warn("Expected Mustang file not found: " + mustangFile.getName());
            }
        }

        if (alignmentFiles.isEmpty()) {
            LOG.warn("No Mustang alignment files found to save.");
            return result;
        }

        // Create a manifest file with metadata
        try {
            File manifestFile = createAlignmentManifest(mustangEntry.getKey(), baseFileName);
            alignmentFiles.add(0, manifestFile); // Add manifest as first file
            LOG.info("Created alignment manifest: " + manifestFile.getAbsolutePath());
        } catch (IOException e) {
            LOG.error("Failed to create alignment manifest", e);
        }

        // Return the list of files to be saved
        result.add(alignmentFiles);
        LOG.info("Prepared " + alignmentFiles.size() + " alignment files for workspace save.");

        return result;
    }

    private File createAlignmentManifest(List<Structure> structures, String baseFileName) throws IOException {
        File manifestFile = File.createTempFile("alignment-", "-manifest.txt");
        manifestFile.deleteOnExit();

        List<String> lines = new ArrayList<>();
        lines.add("# Mustang Structural Alignment Manifest");
        lines.add("BASE_FILENAME=" + baseFileName);
        lines.add("STRUCTURE_COUNT=" + structures.size());
        lines.add("SAVE_TIMESTAMP=" + System.currentTimeMillis());
        lines.add("");
        lines.add("# Aligned structures (in order):");

        for (int i = 0; i < structures.size(); i++) {
            Structure struct = structures.get(i);
            lines.add("STRUCTURE_" + i + "=" + struct.getName());
        }

        Files.write(manifestFile.toPath(), lines);
        return manifestFile;
    }

    /**
     * Recursively finds the manifest file in the directory structure. Expected
     * structure: AlignmentWorkspaceListener/0/Temp/manifest.txt
     */
    private File findManifestFile(File directory) {
        LOG.info("Searching for manifest file starting from: " + directory.getAbsolutePath());

        // First, check if manifest is in the current directory
        File[] files = directory.listFiles((dir, name)
                -> name.endsWith("-manifest.txt") || name.equals(ALIGNMENT_MANIFEST)
        );

        if (files != null && files.length > 0) {
            LOG.info("Found manifest file: " + files[0].getAbsolutePath());
            return files[0];
        }

        // If not found, search in subdirectories (up to 2 levels deep)
        return findManifestRecursive(directory, 0, 2);
    }

    /**
     * Recursively searches for manifest file in subdirectories.
     */
    private File findManifestRecursive(File directory, int currentDepth, int maxDepth) {
        if (currentDepth >= maxDepth) {
            return null;
        }

        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs == null) {
            return null;
        }

        for (File subdir : subdirs) {
            LOG.debug("Checking subdirectory: " + subdir.getName());

            // Check for manifest in this subdirectory
            File[] manifestFiles = subdir.listFiles((dir, name)
                    -> name.endsWith("-manifest.txt") || name.equals(ALIGNMENT_MANIFEST)
            );

            if (manifestFiles != null && manifestFiles.length > 0) {
                LOG.info("Found manifest file at depth " + (currentDepth + 1) + ": " + manifestFiles[0].getAbsolutePath());
                return manifestFiles[0];
            }

            // Recurse deeper
            File found = findManifestRecursive(subdir, currentDepth + 1, maxDepth);
            if (found != null) {
                return found;
            }
        }

        return null;
    }

    /**
     * Updated loadExtraData method that handles the nested directory structure.
     */
    @Override
    public void loadExtraData(File directory) throws Exception {
        LOG.info("AlignmentWorkspaceListener.loadExtraData: Processing directory: " + directory.getAbsolutePath());

        if (!directory.exists() || !directory.isDirectory()) {
            LOG.warn("Alignment extra data directory does not exist or is not a directory.");
            return;
        }

        NMAController nmaController = getNMAController();
        if (nmaController == null) {
            LOG.error("Cannot load alignment data: NMAController not available.");
            return;
        }

        // Find the manifest file (now searches recursively)
        File manifestFile = findManifestFile(directory);
        if (manifestFile == null) {
            LOG.warn("No alignment manifest found in: " + directory.getAbsolutePath());
            return;
        }

        // The alignment files should be in the same directory as the manifest
        File alignmentFilesDir = manifestFile.getParentFile();
        LOG.info("Alignment files directory: " + alignmentFilesDir.getAbsolutePath());

        // Parse manifest to get base filename
        String baseFileName = parseBaseFileName(manifestFile);
        if (baseFileName == null) {
            LOG.error("Could not parse base filename from manifest.");
            return;
        }

        LOG.info("Loading alignment files with base name: " + baseFileName);

        // Create a temporary directory for the alignment files
        WorkspaceController workspaceController = getWorkspaceController();
        File tempAlignmentDir = workspaceController.createTempDirectory("alignment_" + baseFileName);

        // Copy all Mustang files from the directory containing the manifest
        boolean allFilesCopied = true;
        for (String suffix : MUSTANG_FILE_SUFFIXES) {
            File sourceFile = new File(alignmentFilesDir, baseFileName + suffix);
            if (sourceFile.exists()) {
                File destFile = new File(tempAlignmentDir, baseFileName + suffix);
                try {
                    Files.copy(sourceFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    LOG.info("Copied alignment file: " + sourceFile.getName() + " to " + destFile.getAbsolutePath());
                } catch (IOException e) {
                    LOG.error("Failed to copy alignment file: " + sourceFile.getName(), e);
                    allFilesCopied = false;
                }
            } else {
                LOG.warn("Expected alignment file not found: " + sourceFile.getAbsolutePath());
                allFilesCopied = false;
            }
        }

        // Also copy the manifest file for reference
        try {
            File destManifest = new File(tempAlignmentDir, manifestFile.getName());
            Files.copy(manifestFile.toPath(), destManifest.toPath(), StandardCopyOption.REPLACE_EXISTING);
            LOG.info("Copied manifest file: " + manifestFile.getName());
        } catch (IOException e) {
            LOG.warn("Failed to copy manifest file (non-critical): " + e.getMessage());
        }

        if (allFilesCopied) {
            // Register the alignment directory with NMAController
            nmaController.setLoadedAlignmentDirectory(tempAlignmentDir);
            LOG.info("Successfully loaded alignment files to: " + tempAlignmentDir.getAbsolutePath());
        } else {
            LOG.error("Not all alignment files could be loaded.");
            throw new IOException("Failed to load all required alignment files from workspace");
        }
    }

    private String parseBaseFileName(File manifestFile) {
        try {
            List<String> lines = Files.readAllLines(manifestFile.toPath());
            for (String line : lines) {
                if (line.startsWith("BASE_FILENAME=")) {
                    return line.substring("BASE_FILENAME=".length()).trim();
                }
            }
        } catch (IOException e) {
            LOG.error("Error reading manifest file", e);
        }
        return null;
    }

    @Override
    public void onWorkspaceSaveStarted() {
        LOG.info("Workspace save started (AlignmentWorkspaceListener)");
    }

    @Override
    public void onWorkspaceSaveFinished() {
        LOG.info("Workspace save finished (AlignmentWorkspaceListener)");
    }

    @Override
    public void onWorkspaceLoadStarted() {
        LOG.info("Workspace load started (AlignmentWorkspaceListener)");
    }

    @Override
    public void onWorkspaceLoadFinished() {
        LOG.info("Workspace load finished (AlignmentWorkspaceListener)");
    }
}
