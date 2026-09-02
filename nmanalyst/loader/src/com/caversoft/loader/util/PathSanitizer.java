package com.caversoft.loader.util;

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

/**
 * Utility class for path and filename sanitization to ensure cross-platform
 * compatibility.
 */
public class PathSanitizer {

    private static Log LOG = new Log(PathSanitizer.class);
    private static final String SAFE_REPLACEMENT = "_";

    // Cache for PDB file paths to avoid redundant searches
    private static final Map<String, File> pdbFileCache = new ConcurrentHashMap<>();

    /**
     * Extracts a clean structure name from a filename or path. Handles common
     * naming patterns like "1bvy_A.pdb" -> "1BVY"
     *
     * @param input The filename or path to extract from
     * @return The extracted structure name
     */
    public static String extractStructureName(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }

        // First, extract just the filename if it's a path
        String filename = input;
        if (input.contains("/") || input.contains("\\")) {
            try {
                Path path = Paths.get(input);
                filename = path.getFileName().toString();
            } catch (InvalidPathException e) {
                // Manual extraction if Path fails
                int lastSeparator = Math.max(input.lastIndexOf('/'), input.lastIndexOf('\\'));
                if (lastSeparator >= 0 && lastSeparator < input.length() - 1) {
                    filename = input.substring(lastSeparator + 1);
                }
            }
        }

        // Remove extension
        int dotIndex = filename.lastIndexOf('.');
        String base = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;

        // Remove common suffixes and clean up
        base = removeChainIdentifiers(base);

        // If it looks like a PDB code, return uppercase
        if (isProbablePdbCode(base)) {
            return base.toUpperCase();
        }

        // For other cases, extract the main identifier
        // Handle patterns like "struct_v2_final" -> "struct"
        String[] parts = base.split("[_-]");
        if (parts.length > 0 && parts[0].length() >= 3) {
            return parts[0].toUpperCase();
        }

        return base.toUpperCase();
    }

    /**
     * Checks if a string looks like a PDB code. PDB codes are 4 characters long
     * and start with a digit (1-9).
     *
     * @param code The string to check
     * @return true if it matches PDB code pattern
     */
    public static boolean isProbablePdbCode(String code) {
        if (code == null || code.length() != 4) {
            return false;
        }

        // PDB codes: first character is digit 1-9, rest are alphanumeric
        char firstChar = code.charAt(0);
        if (!Character.isDigit(firstChar) || firstChar == '0') {
            return false;
        }

        // Rest should be alphanumeric
        for (int i = 1; i < 4; i++) {
            char c = code.charAt(i);
            if (!Character.isLetterOrDigit(c)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Removes common chain identifiers from structure names. Handles patterns
     * like: - "1bvy_A" -> "1bvy" - "1bvy_chain_A" -> "1bvy" - "1bvy-A" ->
     * "1bvy" - "1bvy_chainA" -> "1bvy"
     *
     * @param structureName The structure name to clean
     * @return The structure name without chain identifiers
     */
    public static String removeChainIdentifiers(String structureName) {
        if (structureName == null || structureName.isEmpty()) {
            return structureName;
        }

        // Pattern 1: Remove "_A", "_B", etc. at the end (case insensitive)
        String cleaned = structureName.replaceAll("(?i)[_-][a-z]$", "");

        // Pattern 2: Remove "_chain_A", "_chain_B", etc. (case insensitive)
        cleaned = cleaned.replaceAll("(?i)[_-]chain[_-]?[a-z]$", "");

        // Pattern 3: Remove "_chainA", "_chainB", etc. (case insensitive)
        cleaned = cleaned.replaceAll("(?i)[_-]chain[a-z]$", "");

        // Pattern 4: Remove numerical chain identifiers like "_1", "_2"
        cleaned = cleaned.replaceAll("[_-]\\d$", "");

        // Pattern 5: Remove combined patterns like "_A_1", "_B_2"
        cleaned = cleaned.replaceAll("(?i)[_-][a-z][_-]?\\d$", "");

        return cleaned;
    }

    /**
     * Normalizes a structure name to ensure consistent formatting. This is an
     * overloaded version that combines extraction and normalization.
     *
     * @param structureName The structure name to normalize
     * @return The normalized structure name in uppercase
     */
    public static String normalizeStructureName(String structureName) {
        if (structureName == null || structureName.isEmpty()) {
            return structureName;
        }

        // First extract the structure name if needed
        String extracted = extractStructureName(structureName);

        // Remove any special characters that might be problematic
        extracted = extracted.replaceAll("[^a-z0-9_-]", "_");

        // Ensure consistent uppercase formatting
        return extracted.toUpperCase();
    }

    /**
     * Generates common filename variations for a structure name. Useful for
     * flexible file lookups.
     *
     * @param structureName The base structure name
     * @return A set of possible filename variations
     */
    public static java.util.Set<String> generateStructureNameVariations(String structureName) {
        java.util.Set<String> variations = new java.util.HashSet<>();

        if (structureName == null || structureName.isEmpty()) {
            return variations;
        }

        // Add original
        variations.add(structureName);

        // Add case variations
        variations.add(structureName.toLowerCase());
        variations.add(structureName.toUpperCase());

        // Add common chain suffixes
        String lower = structureName.toLowerCase();
        String upper = structureName.toUpperCase();

        // Common patterns with chains
        for (String chain : new String[]{"A", "B", "C", "a", "b", "c"}) {
            variations.add(lower + "_" + chain);
            variations.add(upper + "_" + chain);
            variations.add(lower + "-" + chain);
            variations.add(lower + "_chain_" + chain);
            variations.add(lower + "_chain" + chain);
        }

        // If it looks like it already has a chain, try without it
        String cleaned = removeChainIdentifiers(structureName);
        if (!cleaned.equals(structureName)) {
            variations.add(cleaned);
            variations.add(cleaned.toLowerCase());
            variations.add(cleaned.toUpperCase());
        }

        return variations;
    }

    /**
     * Sanitizes a file path to ensure proper cross-platform compatibility.
     */
    public static String sanitizePath(String path) {
        if (path == null || path.isEmpty()) {
            return path;
        }

        try {
            // Fix concatenated paths (e.g., "/Users/name/C:\path")
            if (containsConcatenatedPath(path)) {
                // Extract dominant path based on current OS
                path = extractDominantPath(path);
                LOG.info("Processed concatenated path to: " + path);
            }

            // Ensure platform-appropriate separators
            boolean isWindows = isWindowsOS();
            if (isWindows) {
                path = path.replace('/', '\\');
            } else {
                path = path.replace('\\', '/');
            }

            // Normalize the path (removes redundant separators, resolves ".." etc.)
            try {
                Path normalized = Paths.get(path).normalize();
                return normalized.toString();
            } catch (InvalidPathException e) {
                // Path might contain characters invalid for the current OS
                // Just return sanitized path without normalization
                LOG.warn("Could not normalize path: " + path + ". Using sanitized version.");
                return path;
            }
        } catch (Exception e) {
            LOG.warn("Error sanitizing path: " + e.getMessage());
            return path;
        }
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
            LOG.warn("File exists but cannot be read (permission issue): " + file.getAbsolutePath());
            return false;
        }

        // Check for file lock issues (basic check)
        try (FileInputStream ignored = new FileInputStream(file)) {
            // If we can open it for reading, it's not locked
            return true;
        } catch (IOException e) {
            LOG.warn("File exists but is locked or cannot be accessed: " + file.getAbsolutePath());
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

        LOG.info("Processing concatenated path: " + path);

        // Look for the most obvious case: macOS path + Windows path
        int windowsPathStart = path.indexOf("C:\\");
        if (windowsPathStart > 0) {
            // Extract just the Windows part if we're on Windows
            if (isWindowsOS()) {
                String windowsPath = path.substring(windowsPathStart);
                LOG.info("Extracted Windows path: " + windowsPath);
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
                        LOG.info("Found Windows timestamped directory: " + structureWithTimestamp);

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
                                        LOG.info("Using matched macOS timestamped directory: " + finalPath);
                                        return finalPath;
                                    }
                                }
                            } catch (Exception e) {
                                LOG.warn("Error searching for matching timestamp directory: " + e.getMessage());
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
                                    LOG.info("Using macOS path: " + dir.getAbsolutePath());
                                    return dir.getAbsolutePath();
                                }
                            }
                        }

                        // Try adding caver3/structure_name
                        String macCaver3Path = macPath + "/caver3";
                        File caver3Dir = new File(macCaver3Path);
                        if (caver3Dir.exists() && caver3Dir.isDirectory()) {
                            LOG.info("Using macOS caver3 path: " + macCaver3Path);
                            return macCaver3Path;
                        }
                    }

                    // Last resort - just use the macOS part
                    LOG.info("Falling back to macOS path: " + macPath);
                    return macPath;
                }
            }
        }

        // Handle the case of Windows path + macOS path
        int macPathStart = path.indexOf("/Users/");
        if (macPathStart > 0) {
            if (!isWindowsOS()) {
                String macPath = path.substring(macPathStart);
                LOG.info("Extracted macOS path: " + macPath);
                return macPath;
            } else {
                // Extract Windows path before the macOS path
                String windowsPath = path.substring(0, macPathStart);
                LOG.info("Extracted Windows path: " + windowsPath);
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
                        LOG.info("Extracted Windows path with original method: " + windowsPath);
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
                    LOG.info("Extracted Unix path with original method: " + unixPath);
                    return unixPath;
                }
            }
        }

        // If all else fails, return the original
        LOG.warn("Could not extract dominant path from: " + path);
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
}
