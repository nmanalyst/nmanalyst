package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;

import java.io.File;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Utility class for handling path sanitization and normalization. This handles
 * edge cases where paths may contain special characters, different
 * normalization forms, or other platform-specific issues.
 */
public class PathSanitizer {

    private static final Log LOG = new Log(Functions.class);

    private static final Pattern NON_ASCII = Pattern.compile("[^\\p{ASCII}]");
    private static final Pattern UNSAFE_CHARS = Pattern.compile("[\\\\/:*?\"<>|]");

    /**
     * Sanitizes a file path to handle platform-specific issues.
     *
     * @param path The path to sanitize
     * @return The sanitized path
     */
    public static String sanitizePath(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }

        try {
            // Normalize Unicode characters
            String normalized = Normalizer.normalize(path, Normalizer.Form.NFC);

            // Handle long paths on Windows (prefixing with \\?\)
            if (isWindowsOS() && normalized.length() > 250 && !normalized.startsWith("\\\\?\\")) {
                if (normalized.startsWith("\\\\")) {
                    // UNC path \\server\share -> \\?\UNC\server\share
                    normalized = "\\\\?\\UNC\\" + normalized.substring(2);
                } else {
                    normalized = "\\\\?\\" + normalized;
                }
            }

            return normalized;
        } catch (Exception e) {
            LOG.warn("Error sanitizing path: " + e.getMessage());
            return path;
        }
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

    /**
     * Checks if the current OS is Windows.
     */
    private static boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }
}
