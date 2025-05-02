package com.caversoft.core.utilities.file;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.FileUtils;

/**
 * ZIP utilities that employ {@link ZipInputStream} and {@link ZipOutputStream}.
 * Enhanced to properly handle directory structures and maintain cross-platform
 * path compatibility.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class ZipUtils {

    private static final int BUFFER_SIZE = 8192;

    /**
     * Archives folder to a ZIP and includes all files in directory specified.
     * The files will be compressed.
     *
     * @param zip
     * @param folder
     *
     * @throws IOException
     */
    public static void zipFolder(File zip, File folder) throws IOException {
        zipFolder(zip, folder, Collections.<File>emptySet());
    }

    /**
     * Archives folder to a ZIP and includes all files in directory specified.
     *
     * @param zip
     * @param folder
     * @param compressed
     *
     * @throws IOException
     */
    public static void zipFolder(File zip, File folder, boolean compressed) throws IOException {
        zipFolder(zip, folder, Collections.<File>emptySet(), compressed);
    }

    /**
     * Archives folder to a ZIP and includes only files in the directories
     * specified by {@code folderFilter}. The files will be compressed.
     *
     * @param zip
     * @param folder
     * @param folderFilter include only those subfulders. Must not be null.
     *
     * @throws IOException
     */
    public static void zipFolder(File zip, File folder, Set<File> folderFilter)
            throws IOException {

        zipFolder(zip, folder, folderFilter, true);
    }

    /**
     * Archives folder to a ZIP and includes only files in the directories
     * specified by {@code folderFilter}.
     *
     * @param zip
     * @param folder
     * @param folderFilter include only those subfulders. Must not be null.
     * @param compressed whether compression will be used
     *
     * @throws IOException
     */
    public static void zipFolder(File zip, File folder, Set<File> folderFilter, boolean compressed)
            throws IOException {

        Set<File> files = new HashSet<>();

        if (!folderFilter.isEmpty()) {
            for (File subFolder : folderFilter) {
                Collection<File> subFiles = FileUtils.listFiles(subFolder, null, true);
                files.addAll(subFiles);
            }
        } else {
            Collection<File> subFiles = FileUtils.listFiles(folder, null, true);
            files.addAll(subFiles);
        }

        zipFiles(zip, folder, files, compressed);
    }

    /**
     * Archives files to ZIP. Files can be absolute or relative. The files will
     * be compressed. Directories will be recursively included.
     *
     * @param zip Output zip file
     * @param folder Base folder for relative paths
     * @param files Set of files/directories to include
     *
     * @throws IOException if archiving fails
     */
    public static void zipFiles(File zip, File folder, Set<File> files)
            throws IOException {

        zipFiles(zip, folder, files, true);
    }

    /**
     * Archives files to ZIP. Files can be absolute or relative. Enhanced to
     * properly handle directories and maintain cross-platform compatibility.
     *
     * @param zip Output zip file
     * @param folder Base folder for relative paths
     * @param files Set of files/directories to include
     * @param compressed Whether to use compression
     *
     * @throws IOException if archiving fails
     */
    public static void zipFiles(File zip, File folder, Set<File> files, boolean compressed)
            throws IOException {

        // Ensure zip file's parent directory exists
        File parent = zip.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip))) {
            Path folderPath = folder.toPath();

            // Track processed files to avoid duplicates
            Set<String> processedEntries = new HashSet<>();

            for (File fileOrDir : files) {
                if (!fileOrDir.exists()) {
                    continue; // Skip non-existent files
                }

                if (fileOrDir.isFile()) {
                    // Handle single file
                    addFileToZip(fileOrDir, folderPath, zos, compressed, processedEntries);
                } else if (fileOrDir.isDirectory()) {
                    // Handle directory: first check if it's a ZIP archive itself
                    if (isZipFile(fileOrDir)) {
                        // Handle ZIP file with special name (like 'extra')
                        addFileToZip(fileOrDir, folderPath, zos, compressed, processedEntries);
                    } else {
                        // Handle regular directory - recursively add all contents
                        addDirectoryToZip(fileOrDir, folderPath, zos, compressed, processedEntries);
                    }
                }
            }
        }
    }

    /**
     * Adds a file to the ZIP output stream.
     *
     * @param file File to add
     * @param basePath Base path for creating relative paths
     * @param zos ZIP output stream
     * @param compressed Whether to use compression
     * @param processedEntries Set of already processed entry paths to avoid
     * duplicates
     * @throws IOException If an I/O error occurs
     */
    private static void addFileToZip(File file, Path basePath, ZipOutputStream zos,
            boolean compressed, Set<String> processedEntries) throws IOException {
        // Create path for ZIP entry (relative to base path)
        String entryPath;
        if (file.toPath().startsWith(basePath)) {
            // File is under the base directory - use relative path
            Path relativePath = basePath.relativize(file.toPath());
            entryPath = relativePath.toString().replace('\\', '/'); // Ensure forward slashes for cross-platform
        } else {
            // File is outside the base directory - use just the filename
            entryPath = file.getName();
        }

        // Skip if this entry path was already processed
        if (processedEntries.contains(entryPath)) {
            return;
        }

        // Add to processed set
        processedEntries.add(entryPath);

        // Create ZIP entry
        ZipEntry ze = new ZipEntry(entryPath);
        ze.setMethod(compressed ? ZipEntry.DEFLATED : ZipEntry.STORED);

        if (!compressed) {
            // For STORED method, we need to pre-calculate size and CRC
            ze.setSize(file.length());
            ze.setCrc(calculateCrc32(file));
        }

        // Add entry and copy file content
        zos.putNextEntry(ze);
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                zos.write(buffer, 0, bytesRead);
            }
        }
        zos.closeEntry();
    }

    /**
     * Recursively adds a directory and its contents to the ZIP.
     *
     * @param directory Directory to add
     * @param basePath Base path for creating relative paths
     * @param zos ZIP output stream
     * @param compressed Whether to use compression
     * @param processedEntries Set of already processed entry paths to avoid
     * duplicates
     * @throws IOException If an I/O error occurs
     */
    private static void addDirectoryToZip(File directory, Path basePath, ZipOutputStream zos,
            boolean compressed, Set<String> processedEntries) throws IOException {
        // First, check if this directory contains a zip file (like nma_data_*.zip)
        File[] zipFiles = directory.listFiles((dir, name) -> name.endsWith(".zip"));
        if (zipFiles != null && zipFiles.length > 0) {
            for (File zipFile : zipFiles) {
                // For ZIP files within directories, we need to extract and add their contents
                addZipContentsToZip(zipFile, basePath, zos, compressed, processedEntries);
            }
        }

        // Then add all other files in the directory
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && !file.getName().endsWith(".zip")) {
                    // Regular file
                    addFileToZip(file, basePath, zos, compressed, processedEntries);
                } else if (file.isDirectory()) {
                    // Subdirectory - recurse
                    addDirectoryToZip(file, basePath, zos, compressed, processedEntries);
                }
            }
        }
    }

    /**
     * Extracts and adds contents of a ZIP file to the output ZIP. This ensures
     * we don't have "zip within zip" which can cause issues with path
     * resolution.
     *
     * @param zipFile ZIP file to extract and add
     * @param basePath Base path for creating relative paths
     * @param zos ZIP output stream
     * @param compressed Whether to use compression
     * @param processedEntries Set of already processed entry paths to avoid
     * duplicates
     * @throws IOException If an I/O error occurs
     */
    private static void addZipContentsToZip(File zipFile, Path basePath, ZipOutputStream zos,
            boolean compressed, Set<String> processedEntries) throws IOException {
        // Create a prefix for entries from this ZIP file
        // This helps maintain the structure while avoiding duplicates
        String entryPrefix = "";
        if (zipFile.toPath().startsWith(basePath)) {
            Path relativePath = basePath.relativize(zipFile.toPath().getParent());
            if (!relativePath.toString().isEmpty()) {
                entryPrefix = relativePath.toString().replace('\\', '/') + "/";
            }
        }

        // Extract and add each entry from the ZIP file
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();
                String fullEntryPath = entryPrefix + entryName;

                // Skip if this entry was already processed (handles duplicates)
                if (processedEntries.contains(fullEntryPath)) {
                    continue;
                }

                // Add to processed set
                processedEntries.add(fullEntryPath);

                // Create new entry in output ZIP
                ZipEntry newEntry = new ZipEntry(fullEntryPath);
                newEntry.setMethod(compressed ? ZipEntry.DEFLATED : ZipEntry.STORED);

                zos.putNextEntry(newEntry);

                // Copy entry content
                byte[] buffer = new byte[BUFFER_SIZE];
                int bytesRead;
                while ((bytesRead = zis.read(buffer)) != -1) {
                    zos.write(buffer, 0, bytesRead);
                }

                zos.closeEntry();
                zis.closeEntry();
            }
        }
    }

    /**
     * Calculates CRC32 checksum for a file.
     *
     * @param file File to calculate CRC for
     * @return CRC32 checksum
     * @throws IOException If an I/O error occurs
     */
    private static long calculateCrc32(File file) throws IOException {
        CRC32 crc = new CRC32();
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                crc.update(buffer, 0, bytesRead);
            }
        }
        return crc.getValue();
    }

    /**
     * Checks if a file is a ZIP archive based on content, even if it doesn't
     * have a .zip extension.
     *
     * @param file File to check
     * @return true if the file is a ZIP archive
     */
    private static boolean isZipFile(File file) {
        if (!file.isFile()) {
            return false;
        }

        // Check file signature (first 4 bytes)
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] signature = new byte[4];
            if (fis.read(signature) == 4) {
                // ZIP file signature: 50 4B 03 04
                return signature[0] == 0x50
                        && signature[1] == 0x4B
                        && signature[2] == 0x03
                        && signature[3] == 0x04;
            }
        } catch (IOException e) {
            // If we can't read the file, assume it's not a ZIP
            return false;
        }

        return false;
    }

    /**
     * Unzips a file to a specified folder. Extracts the archive contents
     * directly into the target folder, preserving the internal structure.
     * Removed internal timestamping logic; timestamping should be handled
     * externally after extraction if needed (e.g., by WorkspaceController).
     *
     * @param zip Input zip file.
     * @param folder Output folder where the contents will be extracted.
     * @param timestamp (REMOVED/IGNORED) This parameter is no longer used
     * internally. Pass null or any value. Timestamping is handled elsewhere.
     * @throws IOException If extraction fails.
     */
    public static void unzip(File zip, File folder) throws IOException {
        // Create output directory if it doesn't exist
        if (!folder.exists()) {
            if (!folder.mkdirs()) {
                throw new IOException("Failed to create output directory: " + folder.getAbsolutePath());
            }
        }

        // --- REMOVED timestamp generation and map initialization ---
        // String dirTimestamp = timestamp != null ? timestamp : generateTimestamp();
        // Map<String, String> extractedDataFiles = new HashMap<>();
        // Map<String, File> structureDirs = new HashMap<>();
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry ze = zis.getNextEntry();

            while (ze != null) {
                String entryName = ze.getName();
                // Normalize path separators for cross-platform compatibility ALWAYS
                entryName = entryName.replace('\\', '/');

                // Construct the target file path RELATIVE to the output 'folder'
                File targetFile = new File(folder, entryName);

                // --- REMOVED logic for isRootFile and timestamped structureDirs ---
                // boolean isRootFile = isWorkspaceRootFile(entryName);
                // ... complex logic involving structureDirs.computeIfAbsent ...
                // Security check to prevent Zip Slip vulnerability
                // Use canonical paths for robust checking
                String canonicalDestinationDir = folder.getCanonicalPath();
                String canonicalEntryPath = targetFile.getCanonicalPath();

                // Ensure the extracted file path starts with the destination directory path
                // Add File.separator to prevent partial matches (e.g. /tmp/dest matching /tmp/destination)
                if (!canonicalEntryPath.startsWith(canonicalDestinationDir + File.separator) && !canonicalEntryPath.equals(canonicalDestinationDir)) {
                    // Handle edge case where target is exactly the destination dir (e.g., extracting a single dir)
                    throw new IOException("Security Error: Entry is outside of the target directory: " + entryName);
                }

                if (ze.isDirectory()) {
                    // Create the directory. Use mkdirs() for parent directories.
                    if (!targetFile.exists()) {
                        if (!targetFile.mkdirs()) {
                            throw new IOException("Failed to create directory: " + targetFile.getAbsolutePath());
                        }
                    }
                } else {
                    // It's a file, ensure parent directory exists first
                    File parent = targetFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        if (!parent.mkdirs()) {
                            throw new IOException("Failed to create parent directory: " + parent.getAbsolutePath());
                        }
                    }

                    // Extract file content
                    try (FileOutputStream fos = new FileOutputStream(targetFile)) {
                        byte[] buffer = new byte[BUFFER_SIZE]; // Use constant
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }

                    // --- REMOVED checksum generation/storage - should be handled by caller if needed ---
                    // if (entryName.endsWith("-nma.dat") || entryName.endsWith("-nma.dat.sphere")) { ... }
                }

                zis.closeEntry();
                ze = zis.getNextEntry();
            }

            // --- REMOVED validation logic - should be handled by caller ---
            // validateExtractedFiles(extractedDataFiles);
        }
    }

    /**
     * Generates a consistent timestamp for workspace operations.
     *
     * @return A formatted timestamp string (yyyyMMddHHmmss)
     */
    public static String generateTimestamp() {
        return new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
    }

    /**
     * Determines if a file should be extracted to the root of the workspace.
     */
    private static boolean isWorkspaceRootFile(String entryName) {
        // Files that should be at the root of the extracted workspace
        String[] rootFiles = {
            "state", "state-meta", "data", "extra"
        };

        // Normalize the entry name to just the filename
        String fileName = new File(entryName).getName();

        // Check if it matches any of the root files
        for (String rootFile : rootFiles) {
            if (fileName.equals(rootFile)) {
                return true;
            }
        }

        // If the file is not in a subdirectory, assume it's a root file
        return !entryName.contains("/") && !entryName.contains("\\");
    }

    /**
     * Extracts the structure name from a file path in a cross-platform manner.
     */
    private static String extractStructureName(String path) {
        // Normalize path separators
        String normalizedPath = path.replace('\\', '/');

        // Extract filename from path
        String fileName = normalizedPath.contains("/")
                ? normalizedPath.substring(normalizedPath.lastIndexOf('/') + 1)
                : normalizedPath;

        // Try to get structure name from the filename
        if (fileName.contains("_")) {
            return fileName.substring(0, fileName.indexOf('_'));
        } else if (fileName.contains("-")) {
            return fileName.substring(0, fileName.indexOf('-'));
        }

        // Try to extract from directory name
        if (normalizedPath.contains("/")) {
            String dirPath = normalizedPath.substring(0, normalizedPath.lastIndexOf('/'));
            if (dirPath.contains("/")) {
                String dirName = dirPath.substring(dirPath.lastIndexOf('/') + 1);
                if (!dirName.isEmpty() && !dirName.contains("_")) {
                    return dirName;
                }
            }
        }

        return null;
    }

    /**
     * Validates extracted data files and their corresponding sphere files. Uses
     * checksum validation for file integrity checks.
     *
     * @param extractedDataFiles Map of data file paths (key: entry name, value:
     * file path)
     */
    private static void validateExtractedFiles(Map<String, String> extractedDataFiles) {
        // Create collections for data and sphere files
        Map<String, File> dataFiles = new HashMap<>();
        Map<String, File> sphereFiles = new HashMap<>();

        // First collect all data files and try to find their sphere files
        for (Map.Entry<String, String> entry : extractedDataFiles.entrySet()) {
            String entryName = entry.getKey();
            String dataFilePath = entry.getValue();
            File dataFile = new File(dataFilePath);

            if (dataFile.exists()) {
                dataFiles.put(entryName, dataFile);

                // Look for corresponding sphere file
                File sphereFile = new File(dataFilePath + ".sphere");
                if (sphereFile.exists()) {
                    sphereFiles.put(entryName + ".sphere", sphereFile);
                } else {
                    System.out.println("Warning: Missing sphere file for: " + dataFilePath);
                }
            }
        }

        // If we found any pairs, validate them
        if (!dataFiles.isEmpty() && !sphereFiles.isEmpty()) {
            validateDataAndSphereFiles(dataFiles, sphereFiles);
        }
    }

    /**
     * Validates that data files have corresponding sphere files.
     */
    private static void validateDataAndSphereFiles(Map<String, File> dataFiles, Map<String, File> sphereFiles) {
        for (Map.Entry<String, File> entry : dataFiles.entrySet()) {
            String dataFileName = entry.getKey();
            File dataFile = entry.getValue();
            String expectedSphereFileName = dataFileName + ".sphere";

            if (!sphereFiles.containsKey(expectedSphereFileName)) {
                System.out.println("ERROR: Missing sphere file for data file: " + dataFileName);
            } else {
                // Verify sphere file with the data file
                File sphereFile = sphereFiles.get(expectedSphereFileName);
                if (!validateDataSphereFilePair(dataFile, sphereFile)) {
                    System.out.println("ERROR: Data and sphere file pair validation failed for: " + dataFileName);
                }
            }
        }
    }

    /**
     * Validates a data-sphere file pair using checksums and metadata.
     */
    private static boolean validateDataSphereFilePair(File dataFile, File sphereFile) {
        // Basic file existence check
        if (!dataFile.exists() || !sphereFile.exists()) {
            return false;
        }

        try {
            // Check that both files have valid size
            if (dataFile.length() == 0 || sphereFile.length() == 0) {
                return false;
            }

            // Verify checksums exist
            String dataChecksum = readFileChecksum(dataFile);
            String sphereChecksum = readFileChecksum(sphereFile);

            if (dataChecksum == null || sphereChecksum == null) {
                // Generate checksums if they don't exist
                dataChecksum = generateFileChecksum(dataFile);
                sphereChecksum = generateFileChecksum(sphereFile);

                // Store them for future validation
                storeFileChecksum(dataFile, dataChecksum);
                storeFileChecksum(sphereFile, sphereChecksum);

                return true; // New checksums generated, consider valid for now
            }

            // Verify checksums match stored values
            String currentDataChecksum = generateFileChecksum(dataFile);
            String currentSphereChecksum = generateFileChecksum(sphereFile);

            return dataChecksum.equals(currentDataChecksum)
                    && sphereChecksum.equals(currentSphereChecksum);
        } catch (Exception e) {
            System.out.println("Error validating data-sphere pair: " + e.getMessage());
            return false;
        }
    }

    /**
     * Generates a checksum for a file.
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
     * Stores a checksum for a file in an adjacent metadata file.
     */
    private static void storeFileChecksum(File file, String checksum) throws IOException {
        File metadataFile = new File(file.getAbsolutePath() + ".meta");

        try (FileWriter writer = new FileWriter(metadataFile)) {
            writer.write("checksum=" + checksum + "\n");
            writer.write("timestamp=" + new Date().getTime() + "\n");
        }
    }

    /**
     * Reads a stored checksum for a file.
     */
    private static String readFileChecksum(File file) {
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
            System.out.println("Error reading checksum: " + e.getMessage());
        }

        return null;
    }

    /**
     * Traverse a directory and get path for all files. Filter if needed.
     *
     * @param root root directory
     * @param file file or directory
     * @param folderFilter
     */
    @Deprecated
    public static Set<Path> getIncludedFilePaths(Path root, File file, Set<String> folderFilter) {
        return getIncludedFilePaths(root, file, folderFilter, 0);
    }

    @Deprecated
    private static Set<Path> getIncludedFilePaths(Path root, File file, Set<String> folderFilter, int depth) {
        Set<Path> paths = new HashSet<>();
        // Add file only
        if (file.isFile() && depth != 1) {
            Path relative = root.relativize(file.toPath());
            paths.add(relative);
        } else if (file.isDirectory() && (folderFilter == null || folderFilter.contains(file.getPath()) || depth != 1)) {
            for (String childFileName : file.list()) {
                Set<Path> included = getIncludedFilePaths(root, new File(file, childFileName), folderFilter, depth + 1);
                paths.addAll(included);
            }
        }
        return paths;
    }
}
