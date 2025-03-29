package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;

import java.io.File;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Utility class for handling path sanitization and normalization. This handles
 * edge cases where paths may contain special characters, different
 * normalization forms, or other platform-specific issues.
 */
public class PathSanitizer {

    private static final Log LOG = new Log(Functions.class);

    /**
     * Sanitizes a file path to ensure proper cross-platform compatibility.
     *
     * @param path The path to sanitize
     * @return The sanitized path
     */
    public static String sanitizePath(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }

        try {
            // Check for concatenated paths (Windows + macOS)
            if (path.contains(":\\") && path.contains("/")) {
                LOG.warn("Detected concatenated path: " + path);

                // The path could be in several formats:
                // 1. /some/unix/path/C:\windows\path
                // 2. C:\windows\path/some/unix/addition
                if (path.matches(".*[A-Za-z]:\\\\.*")) {
                    // Extract the Windows part (assumes it starts with drive letter)
                    int driveLetterIndex = path.indexOf(":\\");
                    if (driveLetterIndex >= 1) {
                        // Look for the start of the Windows path (drive letter)
                        int windowsPathStart = driveLetterIndex - 1;

                        // Ensure it's a valid drive letter
                        char driveLetter = path.charAt(windowsPathStart);
                        if (Character.isLetter(driveLetter)) {
                            // Use just the Windows path part
                            path = path.substring(windowsPathStart);
                            LOG.info("Extracted Windows path: " + path);
                        }
                    }
                }
            }

            // Use platform-specific path separators
            boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
            if (isWindows) {
                path = path.replace('/', '\\');
            } else {
                path = path.replace('\\', '/');
            }

            return path;
        } catch (Exception e) {
            LOG.warn("Error sanitizing path: " + e.getMessage());
            return path;
        }
    }

    /**
     * Sanitizes a filename to ensure it doesn't contain path separators.
     *
     * @param filename The filename to sanitize
     * @return The sanitized filename
     */
    public static String sanitizeFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return filename;
        }

        try {
            // Replace any path separators in the filename with underscores
            filename = filename.replace('\\', '_').replace('/', '_');
            return filename;
        } catch (Exception e) {
            LOG.warn("Error sanitizing filename: " + e.getMessage(), e);
            return filename;
        }
    }

    /**
     * Checks if the current OS is Windows.
     */
    public static boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    /**
     * Normalizes a file path for cross-platform compatibility.
     *
     * @param file The file to normalize
     * @return The normalized file
     */
    public static File normalizePath(File file) {
        if (file == null) {
            return null;
        }

        try {
            Path path = file.toPath().normalize();
            return path.toFile();
        } catch (Exception e) {
            LOG.warn("Error normalizing path: " + e.getMessage());
            return file;
        }
    }

    /**
     * Generates alternative path variations to try if the original path fails.
     *
     * @param originalPath The original path
     * @return List of alternative paths to try
     */
    public static List<File> generateAlternativePaths(File originalPath) {
        if (originalPath == null) {
            return Collections.EMPTY_LIST;
        }

        String pathStr = originalPath.getAbsolutePath();

        try {
            // Create variants with different normalization forms
            String nfcNormalized = Normalizer.normalize(pathStr, Normalizer.Form.NFC);
            String nfdNormalized = Normalizer.normalize(pathStr, Normalizer.Form.NFD);

            // Try with/without trailing slash
            String withTrailingSlash = pathStr + (isWindowsOS() ? "\\" : "/");
            String withoutTrailingSlash = pathStr.endsWith(isWindowsOS() ? "\\" : "/")
                    ? pathStr.substring(0, pathStr.length() - 1) : pathStr;

            // Build list of alternatives
            return Arrays.asList(
                    new File(nfcNormalized),
                    new File(nfdNormalized),
                    new File(withTrailingSlash),
                    new File(withoutTrailingSlash)
            );
        } catch (Exception e) {
            LOG.warn("Error generating alternative paths: " + e.getMessage());
            return Arrays.asList(originalPath);
        }
    }

}
