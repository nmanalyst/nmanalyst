package cz.caver.nma.util;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import cz.caver.nma.NMAController;
import cz.caver.workspace.WorkspaceController;
import org.openide.util.Lookup;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Implementation of PathResolver that handles cross-platform path resolution.
 * Supports Windows to macOS and macOS to Windows path conversions.
 */
public class CrossPlatformPathResolver implements PathResolver {

    private static Log LOG = new Log(PathSanitizer.class);
    private static final String WINDOWS_PATH_PREFIX_PATTERN = "^[A-Za-z]:\\\\.*";
    private static final String MACOS_PATH_PREFIX_PATTERN = "^/.*";

    private final PathConfigurationProvider configProvider;

    private final PathResolutionCache cache = new PathResolutionCache();

    public CrossPlatformPathResolver() {
        this.configProvider = Lookup.getDefault().lookup(PathConfigurationProvider.class);
    }

    /**
     * For testing with a mock configuration provider
     */
    public CrossPlatformPathResolver(PathConfigurationProvider configProvider) {
        this.configProvider = configProvider;
    }

    /**
     * Performs a deep search for a file with enhanced error handling and
     * improved case-insensitive matching for structure variations like "2rch_a"
     * vs "2rch_A".
     */
    public Optional<File> deepSearchForFile(String structureName, String fileType) {
        LOG.info("Starting deep search for " + fileType + " files for structure: " + structureName);

        // MODIFICATION: Check import directories first with high priority
        List<File> importDirs = getHighPriorityImportDirectories();
        Optional<File> importResult = searchImportDirectoriesFirst(importDirs, structureName, fileType);
        if (importResult.isPresent()) {
            LOG.info("Found file in import directory: " + importResult.get().getAbsolutePath());
            return importResult;
        }

        // Generate variations of the structure name to try
        String[] structureNameVariations = generateStructureNameVariations(structureName);

        // Start with most likely locations to improve search efficiency
        List<File> searchRoots = Lookup.getDefault().lookup(NMAController.class).getStandardSearchLocations();

        // Add workspace temp directory if available
        WorkspaceController wc = Lookup.getDefault().lookup(WorkspaceController.class);
        if (wc != null) {
            File tempDir = wc.getTempDataFolder();
            if (tempDir != null && NMAnalystPlaces.contains(tempDir) && tempDir.exists()) {
                searchRoots.add(0, tempDir); // Add with high priority
            }
        }

        // Set a reasonable timeout to prevent excessive searching
        long endTime = System.currentTimeMillis() + 15000; // 15 second timeout
        List<File> matches = new ArrayList<>();

        for (File root : NMAnalystPlaces.only(searchRoots)) {
            if (!root.exists() || !root.isDirectory()) {
                continue;
            }

            // Skip problematic directories to avoid permission errors
            if (shouldSkipDirectory(root)) {
                LOG.debug("Skipping problematic directory: " + root.getAbsolutePath());
                continue;
            }

            // Try each variation of the structure name
            for (String nameVariation : structureNameVariations) {
                // Check timeout
                if (System.currentTimeMillis() > endTime) {
                    LOG.warn("Deep search timeout exceeded");
                    break;
                }

                String searchPattern = nameVariation + "_" + fileType + ".dat";

                try {
                    LOG.info("Searching in: " + root.getAbsolutePath() + " for: " + searchPattern);

                    // Use our safer search method with case-insensitive matching
                    findFilesMatchingPatternCaseInsensitive(root, searchPattern, matches, 3, endTime);

                    // If we found matches, return the first one
                    if (!matches.isEmpty()) {
                        LOG.info("Found " + fileType + " file during deep search: " + matches.get(0).getAbsolutePath());
                        return Optional.of(matches.get(0));
                    }
                } catch (Exception e) {
                    LOG.debug("Error searching directory " + root + ": " + e.getMessage());
                }
            }
        }

        // If no match found, return empty
        return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
    }

    /**
     * Recursively finds files matching a pattern with proper error handling and
     * case-insensitive matching.
     */
    private void findFilesMatchingPatternCaseInsensitive(File directory, String pattern,
            List<File> results, int maxDepth, long endTime) {
        if (maxDepth <= 0 || directory == null || !directory.exists() || !directory.isDirectory()
                || System.currentTimeMillis() > endTime) {
            return;
        }

        // Skip system and protected directories
        if (shouldSkipDirectory(directory)) {
            return;
        }

        try {
            // Get directory contents with proper error handling
            File[] contents = directory.listFiles();
            if (contents == null) {
                return;
            }

            // Check files first (faster) with case-insensitive comparison
            for (File file : contents) {
                if (System.currentTimeMillis() > endTime) {
                    return; // Respect timeout
                }

                if (file.isFile() && file.getName().equalsIgnoreCase(pattern)) {
                    results.add(file);
                    return; // Early exit when we find a match
                }
            }

            // Then check subdirectories
            for (File subdir : contents) {
                if (System.currentTimeMillis() > endTime) {
                    return; // Respect timeout
                }

                if (subdir.isDirectory() && !shouldSkipDirectory(subdir)) {
                    findFilesMatchingPatternCaseInsensitive(subdir, pattern, results, maxDepth - 1, endTime);
                    if (!results.isEmpty()) {
                        return; // Early exit if we found a match in a subdirectory
                    }
                }
            }
        } catch (Exception e) {
            // Silently catch any errors (like permission issues) and continue
            LOG.debug("Error accessing directory " + directory.getAbsolutePath() + ": " + e.getMessage());
        }
    }

    /**
     * Generates variations of structure names to search for. Particularly
     * handles the case variations in PDB IDs with chain identifiers.
     */
    private String[] generateStructureNameVariations(String structureName) {
        List<String> variations = new ArrayList<>();

        // Start with the original name
        variations.add(structureName);
        variations.add(structureName.toLowerCase());

        // For PDB structures with chain identifiers (e.g., "2rch_a" vs "2rch_A")
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                // Most common PDB naming convention: lowercase PDB ID, uppercase chain ID
                variations.add(parts[0].toLowerCase() + "_" + parts[1].toUpperCase());

                // Other common variations
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toUpperCase());
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toLowerCase());

                // Handle case where filename might not have underscore
                variations.add(parts[0].toLowerCase() + parts[1].toUpperCase());
                variations.add(parts[0].toUpperCase() + parts[1].toUpperCase());
            }
        }

        // Remove duplicates
        return variations.stream().distinct().toArray(String[]::new);
    }

    /**
     * Resolves a file path across platforms with improved handling of malformed
     * paths.
     *
     * @param originalPath The original file path
     * @param relativePath The relative path for fallback
     * @param fileType The type of file being resolved
     * @param structureName The name of the structure
     * @return The resolved file if successful, empty otherwise
     */
    /**
     * Enhanced resolveFilePath method that better handles cross-platform paths.
     */
    @Override
    public Optional<File> resolveFilePath(File originalPath, String relativePath, String fileType, String structureName) {
        // Log all parameters for debugging
        LOG.info("Resolving file path for: originalPath=" + (originalPath != null ? originalPath.getAbsolutePath() : "null")
                + ", relativePath=" + relativePath
                + ", fileType=" + fileType
                + ", structureName=" + structureName);

        // PRIORITIZE: First try relative path resolution if available
        if (relativePath != null && !relativePath.isEmpty() && !"__ABSOLUTE_PATH__".equals(relativePath)) {
            Optional<File> resolvedFromRelative = resolveFromRelativePath(relativePath, fileType, structureName);
            if (resolvedFromRelative.isPresent() && resolvedFromRelative.get().exists()) {
                LOG.info("Successfully resolved from relative path: " + resolvedFromRelative.get().getAbsolutePath());
                return resolvedFromRelative;
            }
        }

        if (originalPath == null) {
            return Optional.empty();
        }

        // Enhanced handling for concatenated paths
        String pathStr = originalPath.getAbsolutePath();
        if (pathStr.contains("C:\\") && pathStr.contains("/Users/")) {
            LOG.info("Detected complex concatenated path: " + pathStr);
            // Extract timestamp from path if present
            String timestamp = extractTimestampFromPath(pathStr);

            // Get the clean path
            String cleanPath = PathSanitizer.extractDominantPath(pathStr);
            if (!cleanPath.equals(pathStr)) {
                LOG.info("Extracted dominant path: " + cleanPath);
                originalPath = new File(cleanPath);

                // If we have a timestamp, try flexible matching
                if (timestamp != null) {
                    // First check if we have a directory component
                    File parentDir = originalPath;
                    if (!NMAnalystPlaces.contains(parentDir) || !parentDir.exists() || !parentDir.isDirectory()) {
                        parentDir = originalPath.getParentFile();
                    }

                    if (parentDir != null && NMAnalystPlaces.contains(parentDir) && parentDir.exists()) {
                        File timestampDir = findStructureDirectoryWithTimestamp(
                                parentDir, structureName, timestamp);

                        if (timestampDir != null) {
                            // Check for the target file
                            File targetFile = new File(timestampDir, structureName + "_" + fileType + ".dat");
                            if (targetFile.exists()) {
                                LOG.info("Found file in timestamp directory: " + targetFile.getAbsolutePath());
                                return Optional.of(targetFile);
                            }
                        }
                    }
                }
            }

            // If we got a directory instead of a file, add the filename
            if (NMAnalystPlaces.contains(originalPath) && originalPath.exists() && originalPath.isDirectory()) {
                File fileInDir = new File(originalPath, structureName + "_" + fileType + ".dat");
                if (fileInDir.exists()) {
                    LOG.info("Found file in directory: " + fileInDir.getAbsolutePath());
                    return Optional.of(fileInDir);
                }
            }
        } else if (PathSanitizer.containsConcatenatedPath(pathStr)) {
            // Regular concatenated path handling
            String cleanPath = PathSanitizer.extractDominantPath(pathStr);
            originalPath = new File(cleanPath);
            LOG.info("Processed concatenated path to: " + originalPath.getAbsolutePath());

            // Check if this returned just a directory - if so, append the filename
            if (NMAnalystPlaces.contains(originalPath) && originalPath.isDirectory() && fileType != null && structureName != null) {
                originalPath = new File(originalPath, structureName + "_" + fileType + ".dat");
                LOG.info("Added filename to path: " + originalPath.getAbsolutePath());
            }
        }

        // Check if the file exists directly
        if (NMAnalystPlaces.contains(originalPath) && originalPath.exists() && originalPath.isFile()) {
            LOG.info("Found file at processed path: " + originalPath.getAbsolutePath());
            return Optional.of(originalPath);
        }

        // Continue with remaining strategies from original implementation...
        // (Strategy 3: Try path transformation between platforms)
        Optional<File> transformedPath = transformBetweenPlatforms(originalPath);
        if (transformedPath.isPresent()) {
            LOG.info("Resolved file using platform transformation: " + transformedPath.get().getAbsolutePath());
            return transformedPath;
        }

        // Strategy 4: Try common locations with standard naming patterns
        Optional<File> standardFile = findInStandardLocations(structureName, fileType);
        if (standardFile.isPresent()) {
            LOG.info("Found file in standard location: " + standardFile.get().getAbsolutePath());
            return standardFile;
        }

        // Strategy 5: Deep search as a last resort
        Optional<File> deepSearchResult = deepSearchForFile(structureName, fileType);
        if (deepSearchResult.isPresent()) {
            LOG.info("Found file using deep search: " + deepSearchResult.get().getAbsolutePath());
            return deepSearchResult;
        }

        LOG.warn("Failed to resolve file path for: " + originalPath.getAbsolutePath());
        return Optional.empty();
    }

    /**
     * Extracts a timestamp from a file path. Looks for patterns like
     * '20250403080305' in the path.
     */
    private String extractTimestampFromPath(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }

        // Look for timestamp format YYYYMMDDHHMMSS
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d{14})");
        java.util.regex.Matcher matcher = pattern.matcher(path);
        if (matcher.find()) {
            return matcher.group(1);
        }

        // Alternative format: _YYYY(MM)(DD)_
        pattern = java.util.regex.Pattern.compile("_(20\\d{2}\\d{2}\\d{2})\\d*_?");
        matcher = pattern.matcher(path);
        if (matcher.find()) {
            return matcher.group(1);
        }

        // Look for structure_YYYYMMDD pattern
        pattern = java.util.regex.Pattern.compile("_(20\\d{2}\\d{2}\\d{2})");
        matcher = pattern.matcher(path);
        if (matcher.find()) {
            return matcher.group(1);
        }

        return null;
    }

    // Add helper method for resolving from relative path
    private Optional<File> resolveFromRelativePath(String relativePath, String fileType, String structureName) {
        if (relativePath == null || relativePath.isEmpty()) {
            return Optional.empty();
        }

        LOG.info("Attempting to resolve from relative path: " + relativePath + " for " + structureName);

        // Sanitize the structure name for consistent filename
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);

        // Ensure the relative path uses correct separators for current OS
        String normalizedPath = isWindowsOS()
                ? relativePath.replace('/', '\\')
                : relativePath.replace('\\', '/');

        // Try to resolve from standard base directories
        List<File> baseDirs = getStandardBaseDirectories();

        // Add CAVER_HOME specifically
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        String caverHomeStr = (cfg != null)
                ? (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR) : null;
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            File caverHome = new File(caverHomeStr);
            if (!baseDirs.contains(caverHome)) {
                baseDirs.add(0, caverHome); // Add with high priority
            }
        }

        for (File baseDir : NMAnalystPlaces.only(baseDirs)) {
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                continue;
            }

            // Create the full directory path
            File resolvedDir = new File(baseDir, normalizedPath);

            // If we're looking for a specific file type
            if (fileType != null) {
                // Create the file path with the clean structure name
                File dataFile = new File(resolvedDir, cleanName + "_" + fileType + ".dat");

                LOG.debug("Checking for file: " + dataFile.getAbsolutePath());

                if (dataFile.exists() && dataFile.isFile()) {
                    LOG.info("Found file using relative path: " + dataFile.getAbsolutePath());
                    return Optional.of(dataFile);
                }
            } else if (resolvedDir.exists()) {
                // Just looking for the directory
                LOG.info("Found directory using relative path: " + resolvedDir.getAbsolutePath());
                return Optional.of(resolvedDir);
            }
        }

        LOG.info("Could not resolve from relative path: " + relativePath);
        return Optional.empty();
    }

    /**
     * Transforms a path between Windows and macOS formats. Provides
     * bidirectional support for cross-platform path resolution.
     */
    private Optional<File> transformBetweenPlatforms(File originalPath) {
        if (originalPath == null) {
            return Optional.empty();
        }

        String pathStr = originalPath.getAbsolutePath();
        boolean isCurrentlyWindows = isWindowsOS();

        LOG.info("Attempting to transform path between platforms: " + pathStr);

        // Determine if we need to transform (if current OS matches path format, no need to transform)
        boolean needsTransformation = false;

        if (isCurrentlyWindows && !pathStr.matches("^[A-Za-z]:\\\\.*")) {
            // On Windows but not a Windows path
            needsTransformation = true;
        } else if (!isCurrentlyWindows && pathStr.matches("^[A-Za-z]:\\\\.*")) {
            // On macOS but a Windows path
            needsTransformation = true;
        }

        if (!needsTransformation) {
            LOG.debug("Path does not need transformation for current platform");
            return Optional.empty();
        }

        if (isCurrentlyWindows) {
            // CASE 1: Convert macOS path to Windows
            return convertMacPathToWindows(pathStr);
        } else {
            // CASE 2: Convert Windows path to macOS
            return convertWindowsPathToMac(pathStr);
        }
    }

    /**
     * Converts a macOS/Unix path to Windows format.
     */
    private Optional<File> convertMacPathToWindows(String macPath) {
        LOG.info("Converting macOS path to Windows: " + macPath);

        // Handle /Users/username pattern
        if (macPath.startsWith("/Users/")) {
            int nextSlash = macPath.indexOf('/', "/Users/".length());
            String macUsername = "";
            String restOfPath = "";

            if (nextSlash > 0) {
                macUsername = macPath.substring("/Users/".length(), nextSlash);
                restOfPath = macPath.substring(nextSlash);
            } else {
                restOfPath = macPath.substring("/Users/".length());
            }

            // Strategy 1: Try with current Windows username
            String winPath = "C:\\Users\\" + System.getProperty("user.name")
                    + restOfPath.replace('/', '\\');
            File winFile = new File(winPath);
            LOG.debug("Trying Windows user path: " + winPath);
            if (NMAnalystPlaces.contains(winFile) && winFile.exists()) {
                LOG.info("Successfully mapped to Windows user path: " + winFile.getAbsolutePath());
                return Optional.of(winFile);
            }

            // Strategy 2: Try with CAVER_HOME
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            if (cfg != null) {
                String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
                    if (restOfPath.contains("/nmanalyst") || restOfPath.contains("/caver3")) {
                        // Extract the part after /nmanalyst or /caver3
                        int nmanalystPos = Math.max(
                                restOfPath.indexOf("/nmanalyst"),
                                restOfPath.indexOf("/caver3")
                        );
                        if (nmanalystPos >= 0) {
                            String relevantPath = restOfPath.substring(nmanalystPos).replace('/', '\\');
                            File caverFile = new File(caverHomeStr + relevantPath);
                            LOG.debug("Trying CAVER_HOME path: " + caverFile.getAbsolutePath());
                            if (NMAnalystPlaces.contains(caverFile) && caverFile.exists()) {
                                LOG.info("Successfully mapped to CAVER_HOME path: " + caverFile.getAbsolutePath());
                                return Optional.of(caverFile);
                            }
                        }
                    }
                }
            }
        }

        // Strategy 3: Try with nmanalyst in C:\ (fallback)
        String winPath = "C:\\nmanalyst" + macPath.replace('/', '\\');
        LOG.debug("Trying fallback Windows path: " + winPath);
        File winFile = new File(winPath);
        if (NMAnalystPlaces.contains(winFile) && winFile.exists()) {
            LOG.info("Successfully mapped to fallback Windows path: " + winFile.getAbsolutePath());
            return Optional.of(winFile);
        }

        // Strategy 4: Try direct drive mapping with nmanalyst in user home
        winPath = "C:\\Users\\" + System.getProperty("user.name")
                + "\\nmanalyst" + macPath.replace('/', '\\');
        LOG.debug("Trying user nmanalyst path: " + winPath);
        winFile = new File(winPath);
        if (NMAnalystPlaces.contains(winFile) && winFile.exists()) {
            LOG.info("Successfully mapped to user nmanalyst path: " + winFile.getAbsolutePath());
            return Optional.of(winFile);
        }

        LOG.warn("Failed to convert macOS path to Windows: " + macPath);
        return Optional.empty();
    }

    /**
     * Converts a Windows path to macOS/Unix format.
     */
    private Optional<File> convertWindowsPathToMac(String windowsPath) {
        LOG.info("Converting Windows path to macOS: " + windowsPath);

        // Extract drive letter and rest of path
        String driveLetter = windowsPath.substring(0, 1).toLowerCase();
        String restOfPath = windowsPath.substring(3).replace('\\', '/');

        // Strategy 1: Handle C:\\Users\\username pattern
        if (restOfPath.startsWith("Users/")) {
            int nextSlash = restOfPath.indexOf('/', "Users/".length());
            if (nextSlash > 0) {
                String winUsername = restOfPath.substring("Users/".length(), nextSlash);
                String pathAfterUsername = restOfPath.substring(nextSlash);

                // Map to current macOS username
                String macPath = System.getProperty("user.home") + pathAfterUsername;
                LOG.debug("Trying macOS user path: " + macPath);
                File macFile = new File(macPath);
                if (NMAnalystPlaces.contains(macFile) && macFile.exists()) {
                    LOG.info("Successfully mapped to macOS user path: " + macFile.getAbsolutePath());
                    return Optional.of(macFile);
                }
            }
        }

        // Strategy 2: Handle paths containing nmanalyst or caver3
        if (restOfPath.contains("nmanalyst") || restOfPath.contains("caver3")) {
            // Find the position of nmanalyst or caver3 in the path
            int nmanalystPos = Math.max(
                    restOfPath.indexOf("nmanalyst"),
                    restOfPath.indexOf("caver3")
            );

            if (nmanalystPos >= 0) {
                String relevantPath = restOfPath.substring(nmanalystPos);

                // Try in user home
                String macPath = System.getProperty("user.home") + "/" + relevantPath;
                LOG.debug("Trying macOS nmanalyst path in user home: " + macPath);
                File macFile = new File(macPath);
                if (NMAnalystPlaces.contains(macFile) && macFile.exists()) {
                    LOG.info("Successfully mapped to macOS nmanalyst path: " + macFile.getAbsolutePath());
                    return Optional.of(macFile);
                }

                // Try in Documents
                macPath = System.getProperty("user.home") + "/Documents/" + relevantPath;
                LOG.debug("Trying macOS nmanalyst path in Documents: " + macPath);
                macFile = new File(macPath);
                if (NMAnalystPlaces.contains(macFile) && macFile.exists()) {
                    LOG.info("Successfully mapped to macOS Documents path: " + macFile.getAbsolutePath());
                    return Optional.of(macFile);
                }
            }
        }

        // Strategy 3: General fallback for C: drive mapping
        if ("c".equals(driveLetter)) {
            String macPath = System.getProperty("user.home") + "/nmanalyst/" + restOfPath;
            LOG.debug("Trying fallback macOS path: " + macPath);
            File macFile = new File(macPath);
            if (NMAnalystPlaces.contains(macFile) && macFile.exists()) {
                LOG.info("Successfully mapped to fallback macOS path: " + macFile.getAbsolutePath());
                return Optional.of(macFile);
            }
        }

        LOG.warn("Failed to convert Windows path to macOS: " + windowsPath);
        return Optional.empty();
    }

    // Add helper method for finding files in standard locations
    private Optional<File> findInStandardLocations(String structureName, String fileType) {
        // Clean the structure name for consistent filename
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);

        for (File baseDir : NMAnalystPlaces.only(getStandardBaseDirectories())) {
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                continue;
            }

            // First try direct filename in the base directory
            File directFile = new File(baseDir, cleanName + "_" + fileType + ".dat");
            if (directFile.exists()) {
                return Optional.of(directFile);
            }

            // Next try in a subdirectory named after the structure
            File structDir = new File(baseDir, cleanName);
            if (structDir.exists() && structDir.isDirectory()) {
                File structFile = new File(structDir, cleanName + "_" + fileType + ".dat");
                if (structFile.exists()) {
                    return Optional.of(structFile);
                }
            }

            // Look for timestamp directories
            try {
                File[] dirs = baseDir.listFiles(f -> f.isDirectory()
                        && (f.getName().startsWith("out_") || f.getName().contains(cleanName)));

                if (dirs != null) {
                    for (File dir : dirs) {
                        File dataFile = new File(dir, cleanName + "_" + fileType + ".dat");
                        if (dataFile.exists()) {
                            return Optional.of(dataFile);
                        }

                        // Check one level deeper
                        File[] subDirs = dir.listFiles(File::isDirectory);
                        if (subDirs != null) {
                            for (File subDir : subDirs) {
                                dataFile = new File(subDir, cleanName + "_" + fileType + ".dat");
                                if (dataFile.exists()) {
                                    return Optional.of(dataFile);
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                LOG.warn("Error checking standard locations: " + e.getMessage());
            }
        }

        return Optional.empty();
    }

    /**
     * Recursively finds files matching a pattern with proper error handling.
     */
    private void findFilesMatchingPattern(File directory, String pattern, List<File> results, int maxDepth, long endTime) {
        if (maxDepth <= 0 || directory == null || !directory.exists() || !directory.isDirectory()
                || System.currentTimeMillis() > endTime) {
            return;
        }

        // Skip system and protected directories
        if (shouldSkipDirectory(directory)) {
            return;
        }

        try {
            // Check for direct file match (fastest path)
            File directMatch = new File(directory, pattern);
            if (directMatch.exists() && directMatch.isFile()) {
                results.add(directMatch);
                return; // Early exit when we find a match
            }

            // Get directory contents with proper error handling
            File[] contents = directory.listFiles();
            if (contents == null) {
                return;
            }

            // Check files first (faster)
            for (File file : contents) {
                if (System.currentTimeMillis() > endTime) {
                    return; // Respect timeout
                }

                if (file.isFile() && file.getName().equals(pattern)) {
                    results.add(file);
                    return; // Early exit when we find a match
                }
            }

            // Then check subdirectories
            for (File subdir : contents) {
                if (System.currentTimeMillis() > endTime) {
                    return; // Respect timeout
                }

                if (subdir.isDirectory() && !shouldSkipDirectory(subdir)) {
                    findFilesMatchingPattern(subdir, pattern, results, maxDepth - 1, endTime);
                    if (!results.isEmpty()) {
                        return; // Early exit if we found a match in a subdirectory
                    }
                }
            }
        } catch (Exception e) {
            // Silently catch any errors (like permission issues) and continue
            LOG.debug("Error accessing directory " + directory.getAbsolutePath() + ": " + e.getMessage());
        }
    }

    /**
     * Helper method to quickly search import directories first.
     */
    private Optional<File> searchImportDirectoriesFirst(List<File> importDirs, String structureName, String fileType) {
        // Generate variations of the structure name to try
        String[] nameVariations = generateStructureNameVariations(structureName);

        for (File dir : importDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            for (String nameVar : nameVariations) {
                String searchPattern = nameVar + "_" + fileType + ".dat";
                File directFile = new File(dir, searchPattern);
                if (directFile.exists()) {
                    return Optional.of(directFile);
                }

                // Also try PDB files if searching for them
                if (fileType.equals("pdb") || fileType.toLowerCase().equals("pdb")) {
                    File pdbFile = new File(dir, nameVar + ".pdb");
                    if (pdbFile.exists()) {
                        return Optional.of(pdbFile);
                    }
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Gets high-priority import directories for faster searching.
     */
    private List<File> getHighPriorityImportDirectories() {
        List<File> importDirs = new ArrayList<>();

        // Add user nmanalyst import dir
        File userHome = new File(System.getProperty("user.home"));
        File userImport = new File(new File(userHome, "nmanalyst"), "import");
        if (userImport.exists()) {
            importDirs.add(userImport);

            // Add recent dated subdirectories
            File[] subdirs = userImport.listFiles(file
                    -> file.isDirectory() && file.getName().matches("\\d{14}"));
            if (subdirs != null) {
                Arrays.sort(subdirs, (f1, f2)
                        -> Long.compare(f2.lastModified(), f1.lastModified()));
                for (int i = 0; i < Math.min(5, subdirs.length); i++) { // Limit to 5 most recent
                    importDirs.add(subdirs[i]);
                }
            }
        }

        // Add Application Data import dirs if present
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        if (cfg != null) {
            String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
            if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
                File caverImport = new File(caverHomeStr, "import");
                if (caverImport.exists()) {
                    importDirs.add(caverImport);

                    // Add recent dated subdirectories
                    File[] subdirs = caverImport.listFiles(file
                            -> file.isDirectory() && file.getName().matches("\\d{14}"));
                    if (subdirs != null) {
                        Arrays.sort(subdirs, (f1, f2)
                                -> Long.compare(f2.lastModified(), f1.lastModified()));
                        for (int i = 0; i < Math.min(5, subdirs.length); i++) {
                            importDirs.add(subdirs[i]);
                        }
                    }
                }
            }
        }

        return importDirs;
    }

    /**
     * Determines if a directory should be skipped to avoid permission errors.
     */
    private boolean shouldSkipDirectory(File directory) {
        if (directory == null) {
            return true;
        }

        String path = directory.getAbsolutePath().toLowerCase();
        String name = directory.getName();

        // Skip system and protected directories
        Set<String> skipDirNames = new HashSet<>(Arrays.asList(
                // macOS system directories and protected areas
                "library", "system", ".timemachine", "timebackup",
                "applications", "network", "volumes", ".spotlight",
                "private", "cores", "previous systems", "lost+found",
                "photos library.photoslibrary", "photos library", "icloud photos.photoslibrary",
                "music", "movies", ".npm", ".vscode", ".git", "node_modules",
                // Windows system directories
                "windows", "program files", "program files (x86)",
                "programdata", "system volume information", "$recycle.bin",
                "appdata", "application data", "$windows.~bt", "$windows.~ws",
                "documents and settings"
        ));

        // Skip hidden directories (starting with .)
        if (name.startsWith(".")) {
            return true;
        }

        // Skip system directories by name
        if (skipDirNames.contains(name.toLowerCase())) {
            return true;
        }

        // Skip macOS Photos Library and similar protected locations
        if (name.toLowerCase().contains("library.")
                || path.toLowerCase().contains("photoslibrary")
                || path.toLowerCase().contains("musiclibrary")
                || path.toLowerCase().contains("photos library")) {
            return true;
        }

        // Skip certain path patterns
        if (path.contains("/library/") || path.contains("\\windows\\")
                || path.contains("/system/") || path.contains("/volumes/")) {
            return true;
        }

        return false;
    }

    /**
     * Finds a file by name across standard directories.
     *
     * @param filename The filename to find
     * @param structureName The structure name for context (may be used for
     * matching subdirectories)
     * @return The found file if successful, empty otherwise
     */
    public Optional<File> findFileByName(String filename, String structureName) {
        LOG.info("Searching for file: " + filename + " for structure: " + structureName);

        List<File> standardDirs = getStandardBaseDirectories();

        // Add other common locations
        File userHome = new File(System.getProperty("user.home"));
        standardDirs.add(userHome);
        standardDirs.add(new File(userHome, "nmanalyst"));
        standardDirs.add(new File(userHome, "nmanalyst/caver3"));

        if (isWindowsOS()) {
            standardDirs.add(new File("C:\\nmanalyst"));
            standardDirs.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            standardDirs.add(new File(System.getProperty("user.home") + "/Documents/nmanalyst"));
            standardDirs.add(new File(System.getProperty("user.home") + "/Library/Application Support/nmanalyst"));
        }

        // Look for exact filename match first
        for (File dir : standardDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            // Try direct file
            File directFile = new File(dir, filename);
            if (directFile.exists() && directFile.isFile()) {
                LOG.info("Found file directly: " + directFile.getAbsolutePath());
                return Optional.of(directFile);
            }

            // Try in structure-named subdirectory
            File structureDir = new File(dir, structureName);
            if (structureDir.exists() && structureDir.isDirectory()) {
                File structureFile = new File(structureDir, filename);
                if (structureFile.exists() && structureFile.isFile()) {
                    LOG.info("Found file in structure directory: " + structureFile.getAbsolutePath());
                    return Optional.of(structureFile);
                }
            }
        }

        // Search recursively in common directories for toughest cases
        for (File dir : standardDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            try {
                final List<File> matchingFiles = new ArrayList<>();
                final String fileNameToFind = filename; // Final copy for lambda

                Files.walkFileTree(dir.toPath(), new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) throws IOException {
                        if (path.getFileName().toString().equals(fileNameToFind)) {
                            matchingFiles.add(path.toFile());
                            return FileVisitResult.TERMINATE; // Stop once we find a match
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                        // Prioritize directories that contain the structure name
                        if (dir.getFileName().toString().contains(structureName)) {
                            return FileVisitResult.CONTINUE;
                        }
                        // Still search other directories but with lower priority
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) throws IOException {
                        // Skip files we can't access
                        return FileVisitResult.CONTINUE;
                    }
                });

                if (!matchingFiles.isEmpty()) {
                    LOG.info("Found file by recursive search: " + matchingFiles.get(0).getAbsolutePath());
                    return Optional.of(matchingFiles.get(0));
                }
            } catch (IOException e) {
                LOG.warn("Error during recursive search in " + dir + ": " + e.getMessage());
            }
        }

        LOG.info("Could not find file: " + filename + " for structure: " + structureName);
        return Optional.empty();
    }

    /**
     * Public method with caching layer for computation directory resolution
     */
    @Override
    public Optional<File> resolveComputationDirectory(File originalDirectory, String relativePath, String structureName) {
        LOG.info("Resolving computation directory for structure: " + structureName);

        // Check the cache first
        if (originalDirectory != null) {
            Optional<Optional<File>> cachedResult = cache.getCachedDirectory(
                    originalDirectory.getAbsolutePath(), structureName);
            if (cachedResult.isPresent()) {
                LOG.info("Using cached directory resolution for: " + originalDirectory.getAbsolutePath());
                return cachedResult.get();
            }
        }

        // Perform actual resolution
        Optional<File> result = resolveComputationDirectoryInternal(originalDirectory, relativePath, structureName);

        // Cache the result
        if (originalDirectory != null) {
            cache.cacheDirectory(originalDirectory.getAbsolutePath(), structureName, result);
        }

        return result;
    }

    /**
     * Helper method to find files with wildcard paths.
     */
    private Optional<File> findWithWildcard(String pathWithWildcard) {
        try {
            int wildcardPos = pathWithWildcard.indexOf('*');
            if (wildcardPos < 0) {
                return Optional.empty();
            }

            // Split path at wildcard position
            String beforeWildcard = pathWithWildcard.substring(0, wildcardPos);
            String afterWildcard = pathWithWildcard.substring(wildcardPos + 1);

            File parentDir = new File(beforeWildcard).getParentFile();
            if (!parentDir.exists() || !parentDir.isDirectory()) {
                return Optional.empty();
            }

            // Look for files/directories that match the pattern
            File[] files = parentDir.listFiles();
            if (files == null) {
                return Optional.empty();
            }

            for (File file : files) {
                String fileName = file.getName();
                if (fileName.endsWith(afterWildcard)
                        || new File(file, afterWildcard).exists()) {

                    File result = fileName.endsWith(afterWildcard)
                            ? file : new File(file, afterWildcard);

                    if (result.exists()) {
                        return Optional.of(result);
                    }
                }
            }
        } catch (Exception e) {
            LOG.warn("Error resolving wildcard path: " + e.getMessage(), e);
        }

        return Optional.empty();
    }

    /**
     * Recursively searches for a data file in a directory structure.
     */
    private Optional<File> findDataFileInDirectory(File directory, String structureName, String fileType) {
        if (!directory.exists() || !directory.isDirectory()) {
            return Optional.empty();
        }

        // First check for direct match
        File directMatch = new File(directory, structureName + "_" + fileType + ".dat");
        if (directMatch.exists()) {
            return Optional.of(directMatch);
        }

        // Look for structure-named subdirectory
        File structDir = new File(directory, structureName);
        if (structDir.exists() && structDir.isDirectory()) {
            File structDirMatch = new File(structDir, structureName + "_" + fileType + ".dat");
            if (structDirMatch.exists()) {
                return Optional.of(structDirMatch);
            }
        }

        // Look for directories that might contain the file
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                String subdirName = subdir.getName();

                // Check if it's a timestamped directory for this structure
                if (subdirName.contains(structureName)
                        || (subdirName.startsWith("out_") && subdirName.endsWith("_" + structureName))) {

                    File matchInSubdir = new File(subdir, structureName + "_" + fileType + ".dat");
                    if (matchInSubdir.exists()) {
                        return Optional.of(matchInSubdir);
                    }

                    // Handle backslash in filename issue
                    File problematicName = new File(subdir, structureName + "\\" + structureName + "_" + fileType + ".dat");
                    if (problematicName.exists()) {
                        return Optional.of(problematicName);
                    }
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Private method containing the original computation directory resolution
     * logic
     */
    private Optional<File> resolveComputationDirectoryInternal(File originalDirectory, String relativePath, String structureName) {
        // Strategy 1: Try the original directory directly
        if (originalDirectory != null && originalDirectory.exists() && originalDirectory.isDirectory()) {
            LOG.info("Original directory exists: " + originalDirectory.getAbsolutePath());
            return Optional.of(originalDirectory);
        }

        // Strategy 2: Try platform-specific directory transformation
        if (originalDirectory != null) {
            Optional<File> transformedDir = transformPathToCurrentPlatform(originalDirectory);
            if (transformedDir.isPresent() && transformedDir.get().exists() && transformedDir.get().isDirectory()) {
                LOG.info("Transformed directory exists: " + transformedDir.get().getAbsolutePath());
                return transformedDir;
            }
        }

        // Strategy 3: Try relative path resolution if available
        if (relativePath != null && !relativePath.isEmpty()) {
            Optional<File> resolvedRelative = resolveFromRelativePath(relativePath, null);
            if (resolvedRelative.isPresent() && resolvedRelative.get().exists() && resolvedRelative.get().isDirectory()) {
                LOG.info("Resolved directory from relative path: " + resolvedRelative.get().getAbsolutePath());
                return resolvedRelative;
            }
        }

        // Strategy 4: Look for directories containing structure name in standard locations
        List<File> baseDirs = getStandardBaseDirectories();
        String dirPattern = "*" + structureName + "*";

        for (File baseDir : baseDirs) {
            if (baseDir.exists() && baseDir.isDirectory()) {
                try {
                    // Find directories matching pattern
                    Optional<File> matchingDir = Files.list(baseDir.toPath())
                            .filter(Files::isDirectory)
                            .filter(path -> path.getFileName().toString().contains(structureName))
                            .sorted((p1, p2) -> {
                                // Sort by last modified time, most recent first
                                try {
                                    return -Files.getLastModifiedTime(p1).compareTo(Files.getLastModifiedTime(p2));
                                } catch (IOException e) {
                                    return 0;
                                }
                            })
                            .map(Path::toFile)
                            .findFirst();

                    if (matchingDir.isPresent()) {
                        LOG.info("Found directory in standard location: " + matchingDir.get().getAbsolutePath());
                        return matchingDir;
                    }
                } catch (IOException e) {
                    LOG.warn("Error searching for directories: " + e.getMessage());
                }
            }
        }

        LOG.warn("Failed to resolve computation directory for structure: " + structureName);
        return Optional.empty();
    }

    @Override
    public String createRelativePath(File file) {
        if (file == null) {
            return null;
        }

        List<File> baseDirs = getStandardBaseDirectories();

        for (File baseDir : baseDirs) {
            if (baseDir.exists() && baseDir.isDirectory()) {
                try {
                    Path basePath = baseDir.toPath();
                    Path filePath = file.toPath();

                    if (filePath.startsWith(basePath)) {
                        return basePath.relativize(filePath).toString();
                    }
                } catch (Exception e) {
                    LOG.warn("Error creating relative path: " + e.getMessage());
                }
            }
        }

        // If no relative path could be calculated, return the absolute path as a fallback
        return file.getAbsolutePath();
    }

    @Override
    public String getPathSeparator() {
        return File.separator;
    }

    @Override
    public boolean isWindowsPath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return Pattern.matches(WINDOWS_PATH_PREFIX_PATTERN, path);
    }

    @Override
    public boolean isMacOSPath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        return Pattern.matches(MACOS_PATH_PREFIX_PATTERN, path);
    }

    /**
     * Transforms a path from one platform format to another.
     */
    private Optional<File> transformPathToCurrentPlatform(File originalPath) {
        if (originalPath == null) {
            return Optional.empty();
        }

        String originalPathStr = originalPath.getAbsolutePath();

        // Windows to macOS transformation
        if (isWindowsPath(originalPathStr) && !isWindowsOS()) {
            return transformWindowsToMacPath(originalPathStr);
        }

        // macOS to Windows transformation
        if (isMacOSPath(originalPathStr) && isWindowsOS()) {
            return transformMacToWindowsPath(originalPathStr);
        }

        // No transformation needed
        return Optional.of(originalPath);
    }

    /**
     * Transforms a Windows path to a macOS path format.
     */
    private Optional<File> transformWindowsToMacPath(String windowsPath) {
        try {
            // Extract drive letter (e.g., "C:")
            String driveLetter = windowsPath.substring(0, 2).toLowerCase();

            // Get path part after drive letter
            String pathPart = windowsPath.substring(2).replace('\\', '/');

            // Try each standard macOS location
            List<String> macOSRootDirs = getMacOSRootDirectories();

            for (String macOSRootDir : macOSRootDirs) {
                // Convert Windows path by replacing drive with macOS base dir
                String macOSPath = macOSRootDir + pathPart;
                File macOSFile = new File(macOSPath);

                if (macOSFile.exists()) {
                    LOG.info("Transformed Windows path to macOS: " + windowsPath + " -> " + macOSPath);
                    return Optional.of(macOSFile);
                }
            }

            // Special handling for caver3 directory
            if (windowsPath.contains("caver3")) {
                String caver3Part = windowsPath.substring(windowsPath.indexOf("caver3"));
                for (String macOSRootDir : macOSRootDirs) {
                    String macOSPath = macOSRootDir + "/" + caver3Part.replace('\\', '/');
                    File macOSFile = new File(macOSPath);

                    if (macOSFile.exists()) {
                        LOG.info("Transformed Windows caver3 path to macOS: " + windowsPath + " -> " + macOSPath);
                        return Optional.of(macOSFile);
                    }
                }
            }

            // Try using configuration provided mappings
            if (configProvider != null) {
                String mappedPath = configProvider.mapWindowsPathToMacOS(windowsPath);
                if (mappedPath != null) {
                    File mappedFile = new File(mappedPath);
                    if (mappedFile.exists()) {
                        LOG.info("Mapped Windows path to macOS using configuration: " + windowsPath + " -> " + mappedPath);
                        return Optional.of(mappedFile);
                    }
                }
            }

        } catch (Exception e) {
            LOG.warn("Error transforming Windows path to macOS: " + e.getMessage());
        }

        return Optional.empty();
    }

    /**
     * Transforms a macOS path to Windows path format.
     */
    private Optional<File> transformMacToWindowsPath(String macOSPath) {
        try {
            // Try using configuration provided mappings first
            if (configProvider != null) {
                String mappedPath = configProvider.mapMacOSPathToWindows(macOSPath);
                if (mappedPath != null) {
                    File mappedFile = new File(mappedPath);
                    if (mappedFile.exists()) {
                        LOG.info("Mapped macOS path to Windows using configuration: " + macOSPath + " -> " + mappedPath);
                        return Optional.of(mappedFile);
                    }
                }
            }

            // Handle caver3 directory specifically
            if (macOSPath.contains("/caver3/")) {
                String caver3Part = macOSPath.substring(macOSPath.indexOf("/caver3/") + 1);

                // Try standard Windows locations with the caver3 part
                List<String> windowsRootDirs = getWindowsRootDirectories();
                for (String windowsRootDir : windowsRootDirs) {
                    String windowsPath = windowsRootDir + "\\" + caver3Part.replace('/', '\\');
                    File windowsFile = new File(windowsPath);

                    if (windowsFile.exists()) {
                        LOG.info("Transformed macOS caver3 path to Windows: " + macOSPath + " -> " + windowsPath);
                        return Optional.of(windowsFile);
                    }
                }
            }

            // General case transformation
            for (String windowsRootDir : getWindowsRootDirectories()) {
                // Skip /Users prefix for simplicity
                String pathPart = macOSPath;
                if (pathPart.startsWith("/Users/")) {
                    pathPart = pathPart.substring("/Users/".length());

                    // Skip username part
                    int nextSlash = pathPart.indexOf('/');
                    if (nextSlash >= 0) {
                        pathPart = pathPart.substring(nextSlash);
                    }
                }

                String windowsPath = windowsRootDir + pathPart.replace('/', '\\');
                File windowsFile = new File(windowsPath);

                if (windowsFile.exists()) {
                    LOG.info("Transformed macOS path to Windows: " + macOSPath + " -> " + windowsPath);
                    return Optional.of(windowsFile);
                }
            }
        } catch (Exception e) {
            LOG.warn("Error transforming macOS path to Windows: " + e.getMessage());
        }

        return Optional.empty();
    }

    /**
     * Resolves a path from a relative path string.
     */
    private Optional<File> resolveFromRelativePath(String relativePath, String fileType) {
        List<File> baseDirs = getStandardBaseDirectories();

        for (File baseDir : baseDirs) {
            if (baseDir.exists() && baseDir.isDirectory()) {
                try {
                    File resolvedFile = new File(baseDir, relativePath);

                    if (resolvedFile.exists()) {
                        if (fileType != null && resolvedFile.isDirectory()) {
                            // If looking for a specific file type in a directory
                            File resultFile = findFileByTypeInDirectory(resolvedFile, fileType);
                            if (resultFile != null && resultFile.exists()) {
                                return Optional.of(resultFile);
                            }
                        } else {
                            return Optional.of(resolvedFile);
                        }
                    }
                } catch (Exception e) {
                    LOG.warn("Error resolving relative path: " + e.getMessage());
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Searches for files in standard locations based on the structure name.
     */
    private Optional<File> searchInStandardLocations(String structureName, String fileType) {
        List<File> baseDirs = getStandardBaseDirectories();

        for (File baseDir : baseDirs) {
            if (baseDir.exists() && baseDir.isDirectory()) {
                try {
                    // Look for structure-specific directories
                    Files.list(baseDir.toPath())
                            .filter(Files::isDirectory)
                            .filter(path -> path.getFileName().toString().contains(structureName))
                            .forEach(dirPath -> {
                                File resultFile = findFileByTypeInDirectory(dirPath.toFile(), fileType);
                                if (resultFile != null && resultFile.exists()) {
                                    LOG.info("Found file in standard location: " + resultFile.getAbsolutePath());
                                    Optional.of(resultFile);
                                }
                            });
                } catch (IOException e) {
                    LOG.warn("Error searching standard locations: " + e.getMessage());
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Finds a file of a specific type in a directory.
     */
    private File findFileByTypeInDirectory(File directory, String fileType) {
        if (directory == null || !directory.exists() || !directory.isDirectory()) {
            return null;
        }

        try {
            // Search for files matching the pattern "*_fileType.dat"
            return Files.list(directory.toPath())
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith("_" + fileType + ".dat"))
                    .map(Path::toFile)
                    .findFirst()
                    .orElse(null);
        } catch (IOException e) {
            LOG.warn("Error finding file by type: " + e.getMessage());
            return null;
        }
    }

    /**
     * Searches for structure directories with timestamp flexibility. When exact
     * timestamps don't match (due to timezone differences or other factors),
     * this finds the most appropriate directory based on structure name.
     *
     * @param baseDir Base directory to search in
     * @param structureName Name of the structure
     * @param targetTimestamp Target timestamp to match (can be partial)
     * @return The best matching directory, or null if none found
     */
    private File findStructureDirectoryWithTimestamp(File baseDir, String structureName, String targetTimestamp) {
        if (!baseDir.exists() || !baseDir.isDirectory()) {
            return null;
        }

        // Extract date part from timestamp for more flexible matching (just the date, not time)
        String datePartToMatch = null;
        if (targetTimestamp != null && targetTimestamp.length() >= 8) {
            datePartToMatch = targetTimestamp.substring(0, 8); // YYYYMMDD
        }

        try {
            // First try exact matching
            File exactMatch = new File(baseDir, structureName + "_" + targetTimestamp);
            if (exactMatch.exists() && exactMatch.isDirectory()) {
                LOG.info("Found exact timestamp match: " + exactMatch.getAbsolutePath());
                return exactMatch;
            }

            // List all potential directories
            File[] candidates = baseDir.listFiles(file
                    -> file.isDirectory()
                    && file.getName().startsWith(structureName + "_")
                    && file.getName().contains("_2025"));

            if (candidates == null || candidates.length == 0) {
                return null;
            }

            // Try date-only matching first
            if (datePartToMatch != null) {
                for (File candidate : candidates) {
                    String candidateName = candidate.getName();
                    if (candidateName.contains(datePartToMatch)) {
                        LOG.info("Found date match: " + candidate.getAbsolutePath());
                        return candidate;
                    }
                }
            }

            // If no date match, just use the newest directory
            File newestDir = candidates[0];
            for (int i = 1; i < candidates.length; i++) {
                if (candidates[i].lastModified() > newestDir.lastModified()) {
                    newestDir = candidates[i];
                }
            }

            LOG.info("Using newest directory: " + newestDir.getAbsolutePath());
            return newestDir;
        } catch (Exception e) {
            LOG.warn("Error finding timestamp directory: " + e.getMessage());
            return null;
        }
    }

    /**
     * Returns standard base directories for path resolution.
     */
    private List<File> getStandardBaseDirectories() {
        List<File> baseDirs = new ArrayList<>();

        // Add primary directories from configuration
        if (configProvider != null) {
            baseDirs.addAll(configProvider.getStandardBaseDirectories());
        }

        // Add default fallback directories
        if (isWindowsOS()) {
            // Windows standard directories
            for (String drive : new String[]{"C:", "D:"}) {
                baseDirs.add(new File(drive + "\\Users\\" + System.getProperty("user.name")));
                baseDirs.add(new File(drive + "\\Users\\" + System.getProperty("user.name") + "\\nmanalyst"));
                baseDirs.add(new File(drive + "\\nmanalyst"));
            }
        } else {
            // macOS standard directories
            baseDirs.add(new File(System.getProperty("user.home")));
            baseDirs.add(new File(System.getProperty("user.home") + "/nmanalyst"));
            baseDirs.add(new File(System.getProperty("user.home") + "/Documents/nmanalyst"));
        }

        return baseDirs;
    }

    /**
     * Returns a list of typical macOS root directories.
     */
    private List<String> getMacOSRootDirectories() {
        List<String> rootDirs = new ArrayList<>();

        // Add configuration-provided mappings
        if (configProvider != null) {
            rootDirs.addAll(configProvider.getMacOSRootDirectories());
        }

        // Add default mappings
        rootDirs.add(System.getProperty("user.home"));
        rootDirs.add(System.getProperty("user.home") + "/nmanalyst");
        rootDirs.add(System.getProperty("user.home") + "/Documents");

        return rootDirs;
    }

    /**
     * Returns a list of typical Windows root directories.
     */
    private List<String> getWindowsRootDirectories() {
        List<String> rootDirs = new ArrayList<>();

        // Add configuration-provided mappings
        if (configProvider != null) {
            rootDirs.addAll(configProvider.getWindowsRootDirectories());
        }

        // Add default mappings
        rootDirs.add("C:\\Users\\" + System.getProperty("user.name"));
        rootDirs.add("C:\\Users\\" + System.getProperty("user.name") + "\\nmanalyst");
        rootDirs.add("C:\\nmanalyst");

        return rootDirs;
    }

    /**
     * Checks if the current operating system is Windows.
     */
    private static boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().startsWith("windows");
    }
}
