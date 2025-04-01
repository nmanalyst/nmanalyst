package com.caversoft.loader.util;

import com.caversoft.log.Log;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Utility class for path and filename sanitization to ensure cross-platform
 * compatibility.
 */
public class PathSanitizer {

    private static Log LOG = new Log(PathSanitizer.class);
    private static final String SAFE_REPLACEMENT = "_";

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
            // Fix concatenated paths (e.g., "/Users/name/C:\path")
            if (containsConcatenatedPath(path)) {
                path = extractDominantPath(path);
                LOG.info("Processed concatenated path to: " + path);
            }

            // Normalize based on current OS
            boolean isWindows = isWindowsOS();
            if (isWindows) {
                // For Windows, ensure backslashes
                path = path.replace('/', '\\');
            } else {
                // For macOS/Unix, ensure forward slashes
                path = path.replace('\\', '/');
            }

            // Normalize the path (removes redundant separators, resolves ".." etc.)
            try {
                Path normalized = Paths.get(path).normalize();
                return normalized.toString();
            } catch (InvalidPathException e) {
                // Path might contain invalid characters - sanitize manually
                LOG.warn("Could not normalize path: " + path + ". Using sanitized version.");
                return cleanPathManually(path);
            }
        } catch (Exception e) {
            LOG.warn("Error sanitizing path: " + e.getMessage());
            return path;
        }
    }

    private static String cleanPathManually(String path) {
        // Replace invalid characters with underscores
        String cleaned = path.replaceAll("[\\*\\?\\\"<>\\|]", "_");

        // Remove redundant separators
        char separator = isWindowsOS() ? '\\' : '/';
        StringBuilder sb = new StringBuilder();
        boolean lastWasSeparator = false;

        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (c == '\\' || c == '/') {
                if (!lastWasSeparator) {
                    sb.append(separator);
                    lastWasSeparator = true;
                }
            } else {
                sb.append(c);
                lastWasSeparator = false;
            }
        }

        return sb.toString();
    }

    /**
     * Creates a workspace-friendly filename that removes path components and
     * ensures cross-platform compatibility.
     *
     * @param filename The filename to sanitize
     * @return Sanitized filename safe for workspace storage
     */
    public static String sanitizeWorkspaceFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return filename;
        }

        // First extract just the filename part if it contains path separators
        if (filename.contains("/") || filename.contains("\\")) {
            try {
                Path path = Paths.get(filename);
                filename = path.getFileName().toString();
            } catch (InvalidPathException e) {
                // If we can't parse it as a path, try to extract the last part manually
                int lastSeparator = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
                if (lastSeparator >= 0 && lastSeparator < filename.length() - 1) {
                    filename = filename.substring(lastSeparator + 1);
                }
            }
        }

        // Now sanitize the filename itself
        return sanitizeFilename(filename);
    }

    /**
     * Checks if a path contains concatenated Windows and Unix paths
     */
    private static boolean containsConcatenatedPaths(String path) {
        // Look for patterns like "/path/to/C:" or "/path/to/C:\"
        return path.matches(".*[/][^/]*[A-Za-z]:\\\\.*")
                || path.matches(".*[/][^/]*[A-Za-z]:[\\\\/].*");
    }

    /**
     * Extracts the dominant path from a concatenated path
     */
    public static String extractDominantPath(String path) {
        LOG.warn("Detected concatenated path: " + path);

        // First extract the filename from the path
        String filename = null;
        int lastSlashPos = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        if (lastSlashPos >= 0 && lastSlashPos < path.length() - 1) {
            filename = path.substring(lastSlashPos + 1);
        }

        boolean isWindows = isWindowsOS();

        // Look for Windows path pattern
        int driveIndex = path.indexOf(":\\");
        if (driveIndex >= 1) {
            // Check if it's a valid drive letter
            char driveLetter = path.charAt(driveIndex - 1);
            if (Character.isLetter(driveLetter)) {
                // Extract just the Windows part
                String windowsPath = path.substring(driveIndex - 1);
                LOG.info("Extracted Windows path component: " + windowsPath);

                // If we're on Windows, prefer Windows path
                if (isWindows) {
                    return windowsPath; // Already includes filename
                }

                // On non-Windows, only return Windows path if no Unix path exists
                if (!path.startsWith("/")) {
                    return windowsPath; // Already includes filename
                }
            }
        }

        // If it's a Unix path, or we're on Unix-like OS
        if (path.startsWith("/")) {
            // Look for end of Unix path (where Windows path might start)
            int windowsStart = path.indexOf(":\\");
            if (windowsStart > 0) {
                String unixPath = path.substring(0, windowsStart - 1);
                LOG.info("Extracted Unix path component: " + unixPath);

                // If we extracted a filename earlier, append it to the path
                if (filename != null && !unixPath.endsWith("/" + filename)) {
                    if (!unixPath.endsWith("/")) {
                        unixPath += "/";
                    }
                    unixPath += filename;
                }

                return unixPath;
            } else {
                // No Windows path found, use the entire path
                return path; // Already includes filename
            }
        }

        // Default: return the original path if no pattern is matched
        return path;
    }

    /**
     * Determines if a path is from a foreign platform.
     */
    public static boolean isForeignPlatformPath(String path) {
        boolean isWindows = isWindowsOS();

        // On Windows, detect macOS/Unix paths
        if (isWindows && path.startsWith("/")) {
            return true;
        }

        // On macOS/Unix, detect Windows paths
        if (!isWindows && path.matches("^[A-Za-z]:\\\\.*")) {
            return true;
        }

        return false;
    }

    /**
     * Sanitizes a filename to ensure it doesn't contain path separators or
     * other problematic characters.
     *
     * @param filename The filename to sanitize
     * @return The sanitized filename
     */
    public static String sanitizeFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return filename;
        }

        try {
            // Replace all path separators and other problematic characters
            String sanitized = filename
                    .replace('\\', SAFE_REPLACEMENT.charAt(0))
                    .replace('/', SAFE_REPLACEMENT.charAt(0))
                    .replace(':', SAFE_REPLACEMENT.charAt(0))
                    .replace('*', SAFE_REPLACEMENT.charAt(0))
                    .replace('?', SAFE_REPLACEMENT.charAt(0))
                    .replace('"', SAFE_REPLACEMENT.charAt(0))
                    .replace('<', SAFE_REPLACEMENT.charAt(0))
                    .replace('>', SAFE_REPLACEMENT.charAt(0))
                    .replace('|', SAFE_REPLACEMENT.charAt(0));

            // Ensure we don't create overly long filenames
            if (sanitized.length() > 200) {
                sanitized = sanitized.substring(0, 200);
            }

            return sanitized;
        } catch (Exception e) {
            LOG.warn("Error sanitizing filename: " + e.getMessage(), e);
            return filename;
        }
    }

    /**
     * Creates a clean, properly formatted output path for saving workspace
     * data.
     *
     * @param baseDir The base directory
     * @param structureName The structure name
     * @param timestamp The timestamp string
     * @return A clean output path
     */
    public static File createCleanOutputPath(File baseDir, String structureName, String timestamp) {
        // Sanitize structure name
        String cleanStructureName = sanitizeFilename(structureName);

        // Create a simple, flat directory structure
        String dirName = "nmanalyst_" + timestamp + "_" + cleanStructureName;

        // Combine with base directory using proper platform separators
        File outputDir = new File(baseDir, dirName);
        return outputDir;
    }

    /**
     * Normalizes and simplifies complex paths.
     *
     * @param path The complex path to simplify
     * @return A simplified path
     */
    public static String simplifyPath(String path) {
        try {
            Path normalized = Paths.get(path).normalize();
            return normalized.toString();
        } catch (Exception e) {
            LOG.warn("Could not simplify path: " + path, e);
            return path;
        }
    }

    /**
     * Checks if the current OS is Windows.
     */
    public static boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    /**
     * Checks if a path contains concatenated Windows and Unix paths
     *
     * @param path The path to check
     * @return true if the path appears to contain concatenated paths
     */
    public static boolean containsConcatenatedPath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }

        // Look for patterns like "/path/to/C:" or "/path/to/C:\"
        return path.matches(".*[/][^/]*[A-Za-z]:\\\\.*")
                || path.matches(".*[/][^/]*[A-Za-z]:[\\\\/].*");
    }
}
