package com.caversoft.loader.util;

import com.caversoft.log.Log;
import org.openide.util.Lookup;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
     * Resolves a file path across platforms with improved handling of malformed
     * paths.
     *
     * @param originalPath The original file path
     * @param relativePath The relative path for fallback
     * @param fileType The type of file being resolved
     * @param structureName The name of the structure
     * @return The resolved file if successful, empty otherwise
     */
    @Override
    public Optional<File> resolveFilePath(File originalPath, String relativePath, String fileType, String structureName) {
        if (originalPath == null) {
            return Optional.empty();
        }

        LOG.info("Resolving file path for: " + originalPath.getAbsolutePath()
                + ", fileType: " + fileType + ", structureName: " + structureName);

        // Check for invalid or concatenated paths and clean them up
        String pathStr = originalPath.getAbsolutePath();
        if (PathSanitizer.containsConcatenatedPath(pathStr)) {
            String cleanPath = PathSanitizer.extractDominantPath(pathStr);
            originalPath = new File(cleanPath);
            LOG.info("Processed concatenated path to: " + originalPath.getAbsolutePath());
        }

        // Strategy 1: Try direct path match
        if (originalPath.exists()) {
            LOG.info("Found file at original path: " + originalPath.getAbsolutePath());
            return Optional.of(originalPath);
        }

        // Strategy 2: Try relative path resolution
        if (relativePath != null && !relativePath.isEmpty()) {
            Optional<File> resolvedFile = resolveFromRelativePath(relativePath, fileType, structureName);
            if (resolvedFile.isPresent()) {
                LOG.info("Resolved file using relative path: " + resolvedFile.get().getAbsolutePath());
                return resolvedFile;
            }
        }

        // Strategy 3: Try path transformation between platforms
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

// Add helper method for resolving from relative path
    private Optional<File> resolveFromRelativePath(String relativePath, String fileType, String structureName) {
        // Normalize separators based on current OS
        String normalizedPath = isWindowsOS()
                ? relativePath.replace('/', '\\')
                : relativePath.replace('\\', '/');

        // Try to resolve from standard base directories
        List<File> baseDirs = getStandardBaseDirectories();

        // Clean the structure name for consistent filename
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);

        for (File baseDir : baseDirs) {
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                continue;
            }

            // Try direct resolution
            File directPath = new File(baseDir, normalizedPath);
            if (directPath.exists()) {
                // If looking for a specific file
                if (fileType != null) {
                    File dataFile = new File(directPath, cleanName + "_" + fileType + ".dat");
                    if (dataFile.exists()) {
                        return Optional.of(dataFile);
                    }
                } else {
                    return Optional.of(directPath);
                }
            }
        }

        return Optional.empty();
    }

// Add helper method for platform-specific transformations
    private Optional<File> transformBetweenPlatforms(File originalPath) {
        if (originalPath == null) {
            return Optional.empty();
        }

        String pathStr = originalPath.getAbsolutePath();
        boolean isCurrentlyWindows = isWindowsOS();

        if (isWindowsOS() != pathStr.contains(":\\")) {
            // Need to transform between platforms
            if (isCurrentlyWindows) {
                // Convert macOS path to Windows
                if (pathStr.startsWith("/")) {
                    // Extract username if in /Users/username format
                    if (pathStr.startsWith("/Users/")) {
                        int nextSlash = pathStr.indexOf('/', "/Users/".length());
                        if (nextSlash > 0) {
                            String macUsername = pathStr.substring("/Users/".length(), nextSlash);
                            String restOfPath = pathStr.substring(nextSlash);

                            // Try with current Windows username
                            String winPath = "C:\\Users\\" + System.getProperty("user.name") + restOfPath.replace('/', '\\');
                            File winFile = new File(winPath);
                            if (winFile.exists()) {
                                return Optional.of(winFile);
                            }
                        }
                    }

                    // Try with nmanalyst directory
                    String winPath = "C:\\nmanalyst" + pathStr.replace('/', '\\');
                    File winFile = new File(winPath);
                    if (winFile.exists()) {
                        return Optional.of(winFile);
                    }
                }
            } else {
                // Convert Windows path to macOS
                if (pathStr.matches("^[A-Za-z]:\\\\.*")) {
                    String driveLetter = pathStr.substring(0, 1);
                    String restOfPath = pathStr.substring(3).replace('\\', '/');

                    // Try with user's home directory
                    if (restOfPath.startsWith("Users/")) {
                        int nextSlash = restOfPath.indexOf('/', "Users/".length());
                        if (nextSlash > 0) {
                            String macPath = "/Users/" + System.getProperty("user.name")
                                    + restOfPath.substring(nextSlash);
                            File macFile = new File(macPath);
                            if (macFile.exists()) {
                                return Optional.of(macFile);
                            }
                        }
                    }

                    // Try with nmanalyst directory
                    String macPath = "/Users/" + System.getProperty("user.name") + "/nmanalyst/" + restOfPath;
                    File macFile = new File(macPath);
                    if (macFile.exists()) {
                        return Optional.of(macFile);
                    }
                }
            }
        }

        return Optional.empty();
    }

// Add helper method for finding files in standard locations
    private Optional<File> findInStandardLocations(String structureName, String fileType) {
        // Clean the structure name for consistent filename
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);

        for (File baseDir : getStandardBaseDirectories()) {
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

// Add helper method for deep file search
    private Optional<File> deepSearchForFile(String structureName, String fileType) {
        // Clean the structure name for consistent filename
        String cleanName = PathSanitizer.sanitizeWorkspaceFilename(structureName);
        String searchPattern = cleanName + "_" + fileType + ".dat";

        List<File> searchRoots = getStandardBaseDirectories();

        // Set a reasonable timeout to prevent excessive searching
        long endTime = System.currentTimeMillis() + 15000; // 15 second timeout

        for (File root : searchRoots) {
            if (!root.exists() || !root.isDirectory()) {
                continue;
            }

            try {
                // Use Files.find with depth limit for efficient searching
                Optional<File> found = Files.find(
                        root.toPath(),
                        5, // Limit depth to prevent excessive searching
                        (path, attrs) -> {
                            // Check timeout
                            if (System.currentTimeMillis() > endTime) {
                                return false;
                            }

                            // Check if this is the file we're looking for
                            String filename = path.getFileName().toString();
                            return filename.equals(searchPattern) && attrs.isRegularFile();
                        })
                        .map(Path::toFile)
                        .findFirst();

                if (found.isPresent()) {
                    return found;
                }

                // Check if we've exceeded the timeout
                if (System.currentTimeMillis() > endTime) {
                    LOG.warn("Deep search timeout exceeded for: " + searchPattern);
                    break;
                }
            } catch (IOException e) {
                LOG.warn("Error during deep search: " + e.getMessage());
            }
        }

        return Optional.empty();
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
            standardDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
            standardDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Library/Application Support/nmanalyst"));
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
            baseDirs.add(new File("/Users/" + System.getProperty("user.name")));
            baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/nmanalyst"));
            baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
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
        rootDirs.add("/Users/" + System.getProperty("user.name"));
        rootDirs.add("/Users/" + System.getProperty("user.name") + "/nmanalyst");
        rootDirs.add("/Users/" + System.getProperty("user.name") + "/Documents");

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
    private boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }
}
