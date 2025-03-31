package com.caversoft.core.utilities.file;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;

/**
 * ZIP utilities that employ {@link ZipInputStream} and {@link ZipOutputStream}.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public final class ZipUtils {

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

        zipFiles(zip, folder, files);
    }

    /**
     * Archives files to ZIP. Files can be absolute or relative. The files will
     * be compressed.
     *
     * @param zip
     * @param folder
     * @param files
     *
     * @throws IOException if archiving fails
     */
    public static void zipFiles(File zipFile, File baseDir, Set<File> files) throws IOException {
        zipFiles(zipFile, baseDir, files, true);
    }

    /**
     * Zips specific files with better cross-platform path handling.
     *
     * @param zipFile The output zip file
     * @param baseDir The base directory for relative path calculation
     * @param files The files to include in the zip
     * @param compressed Whether to compress the files
     * @throws IOException If an I/O error occurs
     */
    public static void zipFiles(File zipFile, File baseDir, Set<File> files, boolean compressed) throws IOException {
        // Ensure the parent directory exists
        File parent = zipFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zipFile))) {
            Path basePath = baseDir.toPath();

            for (File file : files) {
                if (!file.exists() || !file.isFile()) {
                    continue;
                }

                try {
                    // Create platform-independent path for zip entry
                    Path filePath = file.toPath();
                    String entryPath;

                    if (filePath.startsWith(basePath)) {
                        // Calculate relative path
                        Path relativePath = basePath.relativize(filePath);
                        // Store with forward slashes for cross-platform compatibility
                        entryPath = relativePath.toString().replace('\\', '/');
                    } else {
                        // If not under base directory, use just the filename
                        entryPath = file.getName();
                    }

                    // Create and configure zip entry
                    ZipEntry ze = new ZipEntry(entryPath);
                    ze.setMethod(compressed ? ZipEntry.DEFLATED : ZipEntry.STORED);

                    if (!compressed) {
                        // For STORED method, we need to pre-calculate size and CRC
                        ze.setSize(file.length());
                        ze.setCrc(calculateCrc32(file));
                    }

                    zos.putNextEntry(ze);

                    // Copy file contents to zip
                    Files.copy(file.toPath(), zos);
                    zos.closeEntry();
                } catch (Exception e) {
                    //LOG.warn("Error adding file to zip: " + file.getAbsolutePath() + " - " + e.getMessage());
                    // Continue with other files
                }
            }
        }
    }

    /**
     * Calculates CRC32 checksum for a file.
     */
    private static long calculateCrc32(File file) throws IOException {
        try (InputStream is = new FileInputStream(file)) {
            CRC32 crc = new CRC32();
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                crc.update(buffer, 0, bytesRead);
            }
            return crc.getValue();
        }
    }

    /**
     * Unzip it.
     *
     * @param zipFile input zip file
     * @param output zip file output folder
     */
    public static void unzip(File zip, File folder) throws IOException {
        // Create output directory is not exists
        if (!folder.exists()) {
            folder.mkdir();
        }
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry ze = zis.getNextEntry();
            // Unzip all entries
            while (ze != null) {
                File newFile = new File(folder, ze.getName());
                // Create all non existing folders else you will hit
                // FileNotFoundException for compressed folder
                new File(newFile.getParent()).mkdirs();
                try (FileOutputStream fos = new FileOutputStream(newFile)) {
                    IOUtils.copy(zis, fos);
                }
                ze = zis.getNextEntry();
            }
            zis.closeEntry();
        }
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
