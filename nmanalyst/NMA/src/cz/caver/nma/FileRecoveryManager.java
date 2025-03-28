/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.util.PathSanitizer;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.prefs.Preferences;
import org.openide.util.NbPreferences;

/**
 *
 * @author Pierre
 */
public class FileRecoveryManager {

    private static final Log LOG = new Log(Functions.class);

    /**
     * Recovers a file when path resolution fails by searching known locations
     * and creating a recovery directory if needed.
     *
     * @param structureName The structure name
     * @param fileType The file type (e.g., "nma", "corr")
     * @return The recovered file, or null if recovery failed
     */
    public static File recoverFile(String structureName, String fileType) {
        LOG.info("Attempting to recover " + fileType + " file for " + structureName);

        // First check recovery directory
        File recoveryDir = new File(System.getProperty("user.home"), "nmanalyst_recovery/" + structureName);
        if (!recoveryDir.exists()) {
            recoveryDir.mkdirs();
        }

        File recoveryFile = new File(recoveryDir, structureName + "_" + fileType + ".dat");

        // If recovery file already exists, use it
        if (recoveryFile.exists()) {
            LOG.info("Found existing recovery file: " + recoveryFile.getAbsolutePath());
            return recoveryFile;
        }

        // Search for file in standard locations
        Optional<File> foundFile = searchInStandardLocations(structureName, fileType);
        if (foundFile.isPresent()) {
            try {
                // Copy the found file to recovery directory
                Files.copy(foundFile.get().toPath(), recoveryFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                LOG.info("Copied file to recovery location: " + recoveryFile.getAbsolutePath());
                return recoveryFile;
            } catch (IOException e) {
                LOG.error("Error copying file to recovery location: " + e.getMessage(), e);
            }

            // Return the original found file if copy fails
            return foundFile.get();
        }

        // Create readme file if it doesn't exist yet
        File readmeFile = new File(recoveryDir, "README.txt");
        if (!readmeFile.exists()) {
            try (PrintWriter writer = new PrintWriter(readmeFile)) {
                writer.println("Recovery directory for " + structureName);
                writer.println("==================================");
                writer.println();
                writer.println("Place the following files in this directory:");
                writer.println("- " + structureName + "_nma.dat - Normal modes data");
                writer.println("- " + structureName + "_corr.dat - Correlation data");
                writer.println();
                writer.println("Then restart the application and reload the workspace.");
            } catch (Exception e) {
                LOG.error("Error creating readme file: " + e.getMessage(), e);
            }
        }

        // Recovery failed
        LOG.warn("Failed to recover file for " + structureName);
        return null;
    }

    /**
     * Searches for files in standard locations.
     */
    private static Optional<File> searchInStandardLocations(String structureName, String fileType) {
        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);
        String cleanFileType = PathSanitizer.sanitizeFilename(fileType);
        String expectedFilename = cleanStructureName + "_" + cleanFileType + ".dat";

        // Check standard locations
        List<File> standardDirs = new ArrayList<>();

        // Add nmanalyst directory
        standardDirs.add(new File(System.getProperty("user.home"), "nmanalyst/caver3"));

        // Caver directory from preferences if available
        try {
            Preferences prefs = NbPreferences.forModule(CrossPlatformWorkspaceModule.class);
            String caverHome = prefs.get("CAVER_HOME_DIR", null);
            if (caverHome != null && !caverHome.isEmpty()) {
                standardDirs.add(new File(caverHome));
            }
        } catch (Exception e) {
            LOG.warn("Error accessing preferences: " + e.getMessage(), e);
        }

        // Check each standard directory recursively
        for (File dir : standardDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            // Direct file check
            File directFile = new File(dir, expectedFilename);
            if (directFile.exists()) {
                return Optional.of(directFile);
            }

            // Check subdirectories
            Optional<File> found = findFileRecursively(dir, expectedFilename);
            if (found.isPresent()) {
                return found;
            }
        }

        return Optional.empty();
    }

    /**
     * Recursively searches for a file in a directory.
     */
    private static Optional<File> findFileRecursively(File directory, String filename) {
        if (!directory.exists() || !directory.isDirectory()) {
            return Optional.empty();
        }

        // Check direct match
        File directMatch = new File(directory, filename);
        if (directMatch.exists()) {
            return Optional.of(directMatch);
        }

        // Check subdirectories up to a reasonable depth
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                // Handle problematic filenames with backslashes
                String subdirName = subdir.getName();
                if (subdirName.contains("\\")) {
                    File problematicFile = new File(subdir.getParent(), subdirName + "/" + filename);
                    if (problematicFile.exists()) {
                        return Optional.of(problematicFile);
                    }
                }

                // Recursively check subdirectories
                Optional<File> found = findFileRecursively(subdir, filename);
                if (found.isPresent()) {
                    return found;
                }
            }
        }

        return Optional.empty();
    }
}
