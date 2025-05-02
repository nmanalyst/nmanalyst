package cz.caver.workspace.impl;

import com.caversoft.log.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.vecmath.Vector4f;

/**
 * Utility class for validating workspace files and recovering missing paired
 * files.
 */
public class FileValidationUtility {

    private static final Log LOG = new Log(FileValidationUtility.class);

    // Common patterns for paired files
    private static final Pattern NMA_FILE_PATTERN = Pattern.compile(".*_(.+)-nma\\.dat$");
    private static final String SPHERE_EXTENSION = ".sphere";

    /**
     * Finds a sphere file for a given data file with validation but without
     * copying or recovery attempts.
     *
     * @param datFile The data file
     * @return The corresponding sphere file or null if not found
     */
    public static File findSphereFile(File datFile) {
        if (datFile == null || !datFile.exists()) {
            LOG.warn("Data file does not exist: " + (datFile != null ? datFile.getAbsolutePath() : "null"));
            return null;
        }

        LOG.info("Looking for sphere file for: " + datFile.getAbsolutePath());

        // Direct approach - look for file with .sphere extension
        File directSphereFile = new File(datFile.getAbsolutePath() + ".sphere");
        if (directSphereFile.exists()) {
            if (validateDataSphereFilePair(datFile, directSphereFile)) {
                LOG.info("Found and validated sphere file: " + directSphereFile.getAbsolutePath());
                return directSphereFile;
            } else {
                LOG.warn("Found sphere file failed validation: " + directSphereFile.getAbsolutePath());
            }
        }

        // Extract structure name and file type for better searching
        String fileName = datFile.getName();
        String structureName = extractStructureName(fileName);
        String fileType = null;

        // Try to determine file type
        if (fileName.contains("_single") || fileName.contains("-single")) {
            fileType = "single";
        } else if (fileName.contains("_combine") || fileName.contains("-combine")) {
            fileType = "combine";
        }

        // Look in the same directory for variant naming
        File parentDir = datFile.getParentFile();
        if (parentDir != null && parentDir.exists()) {
            File[] files = parentDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isFile() && file.getName().contains("sphere")
                            && file.getName().contains(structureName)
                            && (fileType == null || file.getName().contains(fileType))) {

                        if (validateDataSphereFilePair(datFile, file)) {
                            LOG.info("Found and validated sphere file with alternate naming: " + file.getAbsolutePath());
                            return file;
                        }
                    }
                }
            }
        }

        // Look in sibling timestamp directories (without copying)
        File grandparentDir = parentDir != null ? parentDir.getParentFile() : null;
        if (grandparentDir != null && grandparentDir.exists()) {
            // Find all timestamp directories for this structure
            File[] timestampDirs = grandparentDir.listFiles(file
                    -> file.isDirectory() && file.getName().startsWith(structureName + "_"));

            if (timestampDirs != null) {
                // Sort by timestamp (newest first) for freshest data
                Arrays.sort(timestampDirs, (f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()));

                for (File tsDir : timestampDirs) {
                    if (tsDir.equals(parentDir)) {
                        continue; // Skip current directory
                    }
                    // Look for matching sphere file in this timestamp directory
                    File sphereInTs = new File(tsDir, fileName + ".sphere");
                    if (sphereInTs.exists() && validateDataSphereFilePair(datFile, sphereInTs)) {
                        LOG.info("Found and validated sphere file in timestamp directory: " + sphereInTs.getAbsolutePath());
                        return sphereInTs;
                    }
                }
            }
        }

        LOG.warn("Could not find valid sphere file for: " + datFile.getAbsolutePath());
        return null;
    }

    /**
     * Extracts the structure name from a filename in a cross-platform way.
     */
    private static String extractStructureName(String fileName) {
        // Process patterns like "1bn6_single-nma.dat"
        int underscoreIndex = fileName.indexOf('_');
        if (underscoreIndex > 0) {
            return fileName.substring(0, underscoreIndex);
        }

        // Process patterns like "1bn6-nma.dat"
        int dashIndex = fileName.indexOf('-');
        if (dashIndex > 0) {
            return fileName.substring(0, dashIndex);
        }

        return fileName;
    }

    /**
     * Validates a data file and sphere file pair using checksums and content
     * verification. This is a comprehensive validation that ensures the sphere
     * file is appropriate for the data file.
     */
    public static boolean validateDataSphereFilePair(File dataFile, File sphereFile) {
        if (dataFile == null || sphereFile == null || !dataFile.exists() || !sphereFile.exists()) {
            return false;
        }

        try {
            // 1. Basic file size check
            if (dataFile.length() == 0 || sphereFile.length() == 0) {
                LOG.warn("Empty file found during validation");
                return false;
            }

            // 2. Check naming consistency
            String dataFileName = dataFile.getName();
            String sphereFileName = sphereFile.getName();
            String expectedSphereFileName = dataFileName + ".sphere";

            // If names don't match, perform deeper validation
            if (!sphereFileName.equals(expectedSphereFileName)) {
                // Extract structure names and compare
                String dataStructureName = extractStructureName(dataFileName);
                String sphereStructureName = extractStructureName(sphereFileName);

                if (!dataStructureName.equals(sphereStructureName)) {
                    LOG.warn("Structure name mismatch in file pair");
                    return false;
                }

                // Check file types match (single/combine)
                String dataFileType = null;
                String sphereFileType = null;

                if (dataFileName.contains("_single") || dataFileName.contains("-single")) {
                    dataFileType = "single";
                } else if (dataFileName.contains("_combine") || dataFileName.contains("-combine")) {
                    dataFileType = "combine";
                }

                if (sphereFileName.contains("_single") || sphereFileName.contains("-single")) {
                    sphereFileType = "single";
                } else if (sphereFileName.contains("_combine") || sphereFileName.contains("-combine")) {
                    sphereFileType = "combine";
                }

                if (dataFileType != null && sphereFileType != null && !dataFileType.equals(sphereFileType)) {
                    LOG.warn("File type mismatch (single/combine) in file pair");
                    return false;
                }
            }

            // 3. Check for metadata files and checksums
            String dataChecksum = readStoredChecksum(dataFile);
            String sphereChecksum = readStoredChecksum(sphereFile);

            if (dataChecksum != null && sphereChecksum != null) {
                // Verify current checksums match stored ones
                String currentDataChecksum = generateFileChecksum(dataFile);
                String currentSphereChecksum = generateFileChecksum(sphereFile);

                if (!dataChecksum.equals(currentDataChecksum) || !sphereChecksum.equals(currentSphereChecksum)) {
                    LOG.warn("Checksum validation failed for file pair");
                    return false;
                }
            }

            // 4. Content validation - check sphere file format
            boolean validSphere = validateSphereFileContent(sphereFile);
            if (!validSphere) {
                LOG.warn("Sphere file content validation failed");
                return false;
            }

            return true;
        } catch (Exception e) {
            LOG.warn("Error during file pair validation: " + e.getMessage());
            return false;
        }
    }

    /**
     * Validates sphere file content by checking for expected structures.
     */
    private static boolean validateSphereFileContent(File sphereFile) {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(sphereFile))) {
            // Try to read at least one Vector4f object - we don't actually need the vector,
            // just verifying it can be read as the correct type
            Object obj = ois.readObject();
            return obj instanceof Vector4f;
        } catch (IOException | ClassNotFoundException e) {
            LOG.warn("Sphere file content validation error: " + e.getMessage());
            return false;
        }
    }

    /**
     * Generates a checksum for a file using a cross-platform approach.
     */
    private static String generateFileChecksum(File file) throws IOException {
        try (InputStream fis = new FileInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;

            while ((read = fis.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }

            byte[] hash = digest.digest();
            StringBuilder hexString = new StringBuilder();

            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("Checksum algorithm not available", e);
        }
    }

    /**
     * Reads the stored checksum for a file.
     */
    private static String readStoredChecksum(File file) {
        File metadataFile = new File(file.getAbsolutePath() + ".meta");
        if (!metadataFile.exists()) {
            return null;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(metadataFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("checksum=")) {
                    return line.substring("checksum=".length());
                }
            }
        } catch (IOException e) {
            LOG.warn("Error reading checksum: " + e.getMessage());
        }

        return null;
    }

    /**
     * Validates that all .dat files have corresponding .sphere files in the
     * target directory. Returns a list of missing sphere files.
     *
     * @param directory Directory to validate
     * @return List of missing sphere files that should exist
     */
    public static List<File> findMissingSphereFiles(File directory) {
        LOG.info("Validating paired files in directory: " + directory.getAbsolutePath());
        List<File> missingFiles = new ArrayList<>();
        Map<String, File> datFiles = new HashMap<>();

        if (!directory.exists() || !directory.isDirectory()) {
            LOG.warn("Directory does not exist: " + directory.getAbsolutePath());
            return missingFiles;
        }

        // First, collect all .dat files that should have .sphere files
        File[] files = directory.listFiles();
        if (files == null) {
            LOG.warn("No files found in directory: " + directory.getAbsolutePath());
            return missingFiles;
        }

        for (File file : files) {
            if (file.isFile() && file.getName().endsWith("-nma.dat")) {
                LOG.debug("Found NMA data file: " + file.getName());
                datFiles.put(file.getAbsolutePath(), file);
            }
        }

        // Now check for each .dat file if its .sphere file exists
        for (Map.Entry<String, File> entry : datFiles.entrySet()) {
            File datFile = entry.getValue();
            File sphereFile = new File(datFile.getAbsolutePath() + SPHERE_EXTENSION);

            if (!sphereFile.exists()) {
                LOG.warn("Missing sphere file for: " + datFile.getName());
                missingFiles.add(sphereFile);
            } else {
                LOG.debug("Found corresponding sphere file: " + sphereFile.getName());
            }
        }

        LOG.info("Found " + missingFiles.size() + " missing sphere files in " + directory.getAbsolutePath());
        return missingFiles;
    }

    /**
     * Attempts to recover missing sphere files from the original workspace
     * archive.
     *
     * @param missingFiles List of missing sphere files
     * @param workspaceTempDir Temporary directory containing extracted
     * workspace
     * @param targetDir Directory where files should be recovered to
     * @return Number of successfully recovered files
     */
    public static int recoverMissingFiles(List<File> missingFiles, File workspaceTempDir, File targetDir) {
        LOG.info("Attempting to recover " + missingFiles.size() + " missing files");
        int recoveredCount = 0;

        if (workspaceTempDir == null || !workspaceTempDir.exists()) {
            LOG.warn("Workspace temp directory does not exist");
            return 0;
        }

        // Try to find missing files in the workspace temp directory
        for (File missingFile : missingFiles) {
            String fileName = missingFile.getName();

            // Search for the file in the temp directory structure
            try {
                List<File> foundFiles = findFileByName(workspaceTempDir, fileName);

                if (!foundFiles.isEmpty()) {
                    // Found the file, copy it to the target location
                    File sourceFile = foundFiles.get(0);
                    LOG.info("Found missing file in workspace archive: " + sourceFile.getAbsolutePath());

                    try {
                        Files.copy(sourceFile.toPath(), missingFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        LOG.info("Successfully recovered file: " + missingFile.getAbsolutePath());
                        recoveredCount++;
                    } catch (IOException e) {
                        LOG.error("Failed to copy recovered file: " + e.getMessage(), e);
                    }
                } else {
                    LOG.warn("Could not find missing file in workspace archive: " + fileName);
                }
            } catch (IOException e) {
                LOG.error("Error searching for file: " + e.getMessage(), e);
            }
        }

        LOG.info("Successfully recovered " + recoveredCount + " of " + missingFiles.size() + " missing files");
        return recoveredCount;
    }

    /**
     * Finds a file by name in a directory tree.
     *
     * @param rootDir Root directory to start search
     * @param fileName Name of file to find
     * @return List of matching files found
     */
    private static List<File> findFileByName(File rootDir, String fileName) throws IOException {
        List<File> results = new ArrayList<>();

        Files.find(rootDir.toPath(),
                10, // Max search depth 
                (path, attr) -> path.getFileName().toString().equals(fileName) && attr.isRegularFile())
                .forEach(path -> results.add(path.toFile()));

        return results;
    }
}
