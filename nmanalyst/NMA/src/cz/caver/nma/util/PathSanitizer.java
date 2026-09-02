package cz.caver.nma.util;

import com.caversoft.log.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility class for path and filename sanitization to ensure cross-platform
 * compatibility.
 */
public class PathSanitizer {

    private static final Log LOG_NMA = new Log(PathSanitizer.class);
    private static final String SAFE_REPLACEMENT = "_";

    // Cache for PDB file paths to avoid redundant searches
    private static final Map<String, File> pdbFileCache = new ConcurrentHashMap<>();

    // Pattern to detect concatenated paths (Unix path + Windows path)
    private static final Pattern CONCAT_PATH_PATTERN
            = Pattern.compile("^(/[^:]+?)/([A-Za-z]:\\\\.*|[A-Za-z]:/.*)$");

    // Pattern to detect Windows absolute paths
    private static final Pattern WINDOWS_PATH_PATTERN
            = Pattern.compile("^[A-Za-z]:[/\\\\].*");

    /**
     * Sanitize potentially concatenated or malformed paths
     */
    public static String sanitizePath(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }

        LOG_NMA.debug("Sanitizing path: " + path);

        // Check for concatenated paths
        Matcher matcher = CONCAT_PATH_PATTERN.matcher(path);
        if (matcher.matches()) {
            String unixPart = matcher.group(1);
            String windowsPart = matcher.group(2);

            LOG_NMA.info("Detected concatenated path. Unix part: " + unixPart + "Windows part: "
                    + windowsPart);

            // On Unix-like systems, prefer the Unix part
            // On Windows, prefer the Windows part
            String os = System.getProperty("os.name").toLowerCase();
            if (os.startsWith("windows")) {
                return normalizeWindowsPath(windowsPart);
            } else {
                return normalizeUnixPath(unixPart);
            }
        }

        // Check if it's a Windows path on a Unix system
        if (!isWindows() && WINDOWS_PATH_PATTERN.matcher(path).matches()) {
            LOG_NMA.warn("Windows path detected on non-Windows system: " + path);
            // Convert to Unix-style path (remove drive letter)
            if (path.length() > 2 && path.charAt(1) == ':') {
                path = path.substring(2).replace('\\', '/');
                LOG_NMA.info("Converted to Unix path: " + path);
            }
        }

        return path;
    }

    /**
     * Extract filename from any path format
     */
    public static String extractFileName(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }

        // Handle both separators
        int lastSlash = path.lastIndexOf('/');
        int lastBackslash = path.lastIndexOf('\\');
        int lastSeparator = Math.max(lastSlash, lastBackslash);

        if (lastSeparator >= 0 && lastSeparator < path.length() - 1) {
            return path.substring(lastSeparator + 1);
        }

        return path;
    }

    private static String normalizeWindowsPath(String path) {
        return path.replace('/', '\\');
    }

    private static String normalizeUnixPath(String path) {
        return path.replace('\\', '/');
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().startsWith("windows");
    }

    /**
     * Normalizes a structure name to a consistent case format for improved
     * cross-platform compatibility. This helps ensure that case differences
     * don't prevent file resolution.
     *
     * @param structureName The structure name to normalize
     * @return The normalized structure name
     */
    public static String normalizeStructureName(String structureName) {
        if (structureName == null || structureName.isEmpty()) {
            return structureName;
        }

        // Convert to lowercase for consistent matching
        String normalized = structureName.toLowerCase();

        // Remove any special characters that might be problematic
        normalized = normalized.replaceAll("[^a-z0-9_-]", "_");

        return normalized;
    }

    /**
     * Generates case variations of a filename to try when searching. This helps
     * bridge the gap between case-sensitive and case-insensitive file systems.
     *
     * @param baseFilename The base filename to generate variations for
     * @return An array of filename variations to try
     */
    public static String[] generateCaseVariations(String baseFilename) {
        if (baseFilename == null || baseFilename.isEmpty()) {
            return new String[]{baseFilename};
        }

        // Generate common case variations
        return new String[]{
            baseFilename, // Original
            baseFilename.toLowerCase(), // All lowercase
            baseFilename.toUpperCase(), // All uppercase
            toTitleCase(baseFilename), // Title case
            toFirstUpperRestLower(baseFilename) // First char upper, rest lower
        };
    }

    /**
     * Converts a string to title case (first letter of each word capitalized).
     */
    private static String toTitleCase(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        StringBuilder titleCase = new StringBuilder();
        boolean nextTitleCase = true;

        for (char c : input.toCharArray()) {
            if (Character.isSpaceChar(c) || c == '_' || c == '-') {
                nextTitleCase = true;
                titleCase.append(c);
            } else if (nextTitleCase) {
                titleCase.append(Character.toUpperCase(c));
                nextTitleCase = false;
            } else {
                titleCase.append(Character.toLowerCase(c));
            }
        }

        return titleCase.toString();
    }

    /**
     * Converts a string to have the first character uppercase and the rest
     * lowercase.
     */
    private static String toFirstUpperRestLower(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        return Character.toUpperCase(input.charAt(0))
                + (input.length() > 1 ? input.substring(1).toLowerCase() : "");
    }

    /**
     * Handles special characters in structure names that could affect file
     * paths.
     */
    public static String handleSpecialCharacters(String structureName) {
        if (structureName == null || structureName.isEmpty()) {
            return structureName;
        }

        // Replace problematic characters with safe alternatives
        String handled = structureName;

        // Replace brackets and parentheses which are common in some PDB naming schemes
        handled = handled.replace('(', '_').replace(')', '_')
                .replace('[', '_').replace(']', '_')
                .replace('{', '_').replace('}', '_');

        // Replace other problematic characters
        handled = handled.replace('\'', '_').replace('\"', '_')
                .replace('<', '_').replace('>', '_')
                .replace('*', '_').replace('?', '_')
                .replace(':', '_').replace(';', '_')
                .replace('&', '_').replace('%', '_');

        // Handle consecutive special characters
        while (handled.contains("__")) {
            handled = handled.replace("__", "_");
        }

        return handled;
    }

    /**
     * Caches a found PDB file to avoid redundant searches.
     */
    public static void cachePdbFilePath(String structureName, File pdbFile) {
        if (structureName != null && !structureName.isEmpty() && pdbFile != null && pdbFile.exists()) {
            pdbFileCache.put(normalizeStructureName(structureName), pdbFile);
        }
    }

    /**
     * Retrieves a cached PDB file path.
     */
    public static File getCachedPdbFilePath(String structureName) {
        if (structureName == null || structureName.isEmpty()) {
            return null;
        }

        File cachedFile = pdbFileCache.get(normalizeStructureName(structureName));
        if (cachedFile != null && cachedFile.exists()) {
            return cachedFile;
        }

        return null;
    }

    /**
     * Verifies file readability and handles permission issues.
     */
    public static boolean canAccessFile(File file) {
        if (file == null || !file.exists()) {
            return false;
        }

        // Check if we can read the file
        if (!file.canRead()) {
            LOG_NMA.warn("File exists but cannot be read (permission issue): " + file.getAbsolutePath());
            return false;
        }

        // Check for file lock issues (basic check)
        try (FileInputStream ignored = new FileInputStream(file)) {
            // If we can open it for reading, it's not locked
            return true;
        } catch (IOException e) {
            LOG_NMA.warn("File exists but is locked or cannot be accessed: " + file.getAbsolutePath());
            return false;
        }
    }

    public static boolean containsConcatenatedPath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }

        // Look for patterns like "/path/to/C:" or "/path/to/C:\"
        return path.matches(".*[/][^/]*[A-Za-z]:\\\\.*")
                || path.matches(".*[/][^/]*[A-Za-z]:[\\\\/].*");
    }

    public static boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().startsWith("windows");
    }

    /**
     * Improved method for handling concatenated paths from different platforms.
     * This handles the case where Windows and macOS paths are mixed together.
     */
    public static String extractDominantPath(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }

        LOG_NMA.info("Processing concatenated path: " + path);

        // Look for the most obvious case: macOS path + Windows path
        int windowsPathStart = path.indexOf("C:\\");
        if (windowsPathStart > 0) {
            // Extract just the Windows part if we're on Windows
            if (isWindowsOS()) {
                String windowsPath = path.substring(windowsPathStart);
                LOG_NMA.info("Extracted Windows path: " + windowsPath);
                return windowsPath;
            } // Otherwise, keep macOS path and transform Windows path
            else {
                // Check if there's a forward slash before the Windows path
                int lastSlashBeforeWindows = path.lastIndexOf('/', windowsPathStart);
                if (lastSlashBeforeWindows >= 0) {
                    String macPath = path.substring(0, lastSlashBeforeWindows);

                    // Extract structure name and timestamp from Windows path
                    String windowsPart = path.substring(windowsPathStart);
                    String[] parts = windowsPart.split("\\\\");

                    // Look for the part containing both structure name and timestamp
                    String structureWithTimestamp = null;
                    for (String part : parts) {
                        if (part.contains("_2025")) {
                            structureWithTimestamp = part;
                            break;
                        }
                    }

                    AtomicReference<String> structureName = new AtomicReference();

                    // If we found a timestamped directory, use it
                    if (structureWithTimestamp != null) {
                        LOG_NMA.info("Found Windows timestamped directory: " + structureWithTimestamp);

                        // Extract just structure name (before timestamp)
                        int timestampIndex = structureWithTimestamp.indexOf("_2025");
                        if (timestampIndex > 0) {
                            structureName.set(structureWithTimestamp.substring(0, timestampIndex));
                        }

                        // Now look for matching directories in macOS path
                        if (structureName.get() != null) {
                            try {
                                File macDir = new File(macPath);
                                if (macDir.exists() && macDir.isDirectory()) {
                                    // Look for a directory containing the structure name and a timestamp
                                    File[] subdirs = macDir.listFiles(file
                                            -> file.isDirectory()
                                            && file.getName().startsWith(structureName.get() + "_")
                                            && file.getName().contains("_2025"));

                                    if (subdirs != null && subdirs.length > 0) {
                                        // Use the most recent one
                                        File newestDir = subdirs[0];
                                        for (File dir : subdirs) {
                                            if (dir.lastModified() > newestDir.lastModified()) {
                                                newestDir = dir;
                                            }
                                        }

                                        String finalPath = macPath + "/" + newestDir.getName();
                                        LOG_NMA.info("Using matched macOS timestamped directory: " + finalPath);
                                        return finalPath;
                                    }
                                }
                            } catch (Exception e) {
                                LOG_NMA.warn("Error searching for matching timestamp directory: " + e.getMessage());
                            }
                        }
                    }

                    // If we couldn't find a matching timestamped directory, try appending caver3/structure_name
                    if (structureName.get() != null) {
                        if (macPath.endsWith("/caver3") || macPath.endsWith("\\caver3")) {
                            // Path already includes caver3, just need to find the structure dir
                            File[] potentialDirs = new File[]{
                                new File(macPath, structureName.get()),
                                new File(macPath, structureName.get() + "_latest"),
                                new File(macPath)
                            };

                            for (File dir : potentialDirs) {
                                if (dir.exists() && dir.isDirectory()) {
                                    LOG_NMA.info("Using macOS path: " + dir.getAbsolutePath());
                                    return dir.getAbsolutePath();
                                }
                            }
                        }

                        // Try adding caver3/structure_name
                        String macCaver3Path = macPath + "/caver3";
                        File caver3Dir = new File(macCaver3Path);
                        if (caver3Dir.exists() && caver3Dir.isDirectory()) {
                            LOG_NMA.info("Using macOS caver3 path: " + macCaver3Path);
                            return macCaver3Path;
                        }
                    }

                    // Last resort - just use the macOS part
                    LOG_NMA.info("Falling back to macOS path: " + macPath);
                    return macPath;
                }
            }
        }

        // Handle the case of Windows path + macOS path
        int macPathStart = path.indexOf("/Users/");
        if (macPathStart > 0) {
            if (!isWindowsOS()) {
                String macPath = path.substring(macPathStart);
                LOG_NMA.info("Extracted macOS path: " + macPath);
                return macPath;
            } else {
                // Extract Windows path before the macOS path
                String windowsPath = path.substring(0, macPathStart);
                LOG_NMA.info("Extracted Windows path: " + windowsPath);
                return windowsPath;
            }
        }

        // Default fallback - use the original method's approach
        if (isWindowsOS()) {
            if (path.matches(".*[/][^/]*[A-Za-z]:\\\\.*")) {
                int driveIndex = path.lastIndexOf(":\\");
                if (driveIndex >= 2) {
                    int startIndex = path.lastIndexOf('/', driveIndex) + 1;
                    if (startIndex > 0 && startIndex < driveIndex) {
                        String windowsPath = path.substring(startIndex);
                        LOG_NMA.info("Extracted Windows path with original method: " + windowsPath);
                        return windowsPath;
                    }
                }
            }
        } else {
            // On non-Windows, prefer Unix path if it exists
            if (path.startsWith("/")) {
                int windowsStart = path.indexOf(":\\");
                if (windowsStart > 0) {
                    String unixPath = path.substring(0, path.lastIndexOf('/', windowsStart));
                    LOG_NMA.info("Extracted Unix path with original method: " + unixPath);
                    return unixPath;
                }
            }
        }

        // If all else fails, return the original
        LOG_NMA.warn("Could not extract dominant path from: " + path);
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
            LOG_NMA.warn("Error sanitizing filename: " + e.getMessage(), e);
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
            LOG_NMA.warn("Could not simplify path: " + path, e);
            return path;
        }
    }
}
