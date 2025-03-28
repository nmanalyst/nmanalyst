package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import org.openide.util.Lookup;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Implementation of PathResolver that handles cross-platform path resolution.
 * Supports Windows to macOS and macOS to Windows path conversions.
 */
public class CrossPlatformPathResolver implements PathResolver {

    private static final Log LOG = new Log(Functions.class);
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

    @Override
    public Optional<File> resolveFilePath(File originalPath, String relativePath, String fileType, String structureName) {
        LOG.info("Resolving file path for structure: " + structureName + ", file type: " + fileType);

        // Check the cache first
        if (originalPath != null) {
            Optional<Optional<File>> cachedResult = cache.getCachedFilePath(
                    originalPath.getAbsolutePath(), fileType, structureName);
            if (cachedResult.isPresent()) {
                LOG.info("Using cached resolution for: " + originalPath.getAbsolutePath());
                return cachedResult.get();
            }
        }

        Optional<File> result = resolveFilePathInternal(originalPath, relativePath, fileType, structureName);

        // Cache the result
        if (originalPath != null) {
            cache.cacheFilePath(originalPath.getAbsolutePath(), fileType, structureName, result);
        }

        return result;
    }

    // Create a private method with the existing resolution logic
    private Optional<File> resolveFilePathInternal(File originalPath, String relativePath, String fileType, String structureName) {
        LOG.info("Resolving file path for: "
                + (originalPath != null ? originalPath.getAbsolutePath() : "null")
                + ", fileType: " + fileType
                + ", structureName: " + structureName);

        if (originalPath == null && relativePath == null) {
            return Optional.empty();
        }

        // Strategy 1: Sanitize and try the original path directly
        if (originalPath != null) {
            String sanitizedPath = PathSanitizer.sanitizePath(originalPath.getAbsolutePath());
            File sanitizedFile = new File(sanitizedPath);

            if (sanitizedFile.exists()) {
                LOG.info("Found file at sanitized original path: " + sanitizedFile.getAbsolutePath());
                return Optional.of(sanitizedFile);
            }

            // Extract filename and try to find in parent directory (fix issue #2)
            String filename = originalPath.getName();
            if (filename.contains("\\") || filename.contains("/")) {
                filename = PathSanitizer.sanitizeFilename(filename);
                File parentDir = sanitizedFile.getParentFile();
                if (parentDir != null && parentDir.exists()) {
                    File correctedFile = new File(parentDir, filename);
                    if (correctedFile.exists()) {
                        LOG.info("Found file with corrected filename: " + correctedFile.getAbsolutePath());
                        return Optional.of(correctedFile);
                    }
                }
            }
        }

        // Strategy 2: Try standard location with correct path separator
        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);
        String cleanFileType = PathSanitizer.sanitizeFilename(fileType);

        if (PathSanitizer.isWindowsOS()) {
            // Windows standard paths
            String[] standardPaths = {
                System.getProperty("user.home") + "\\nmanalyst\\caver3\\" + cleanStructureName + "\\" + cleanStructureName + "_" + cleanFileType + ".dat",
                System.getProperty("user.home") + "\\nmanalyst\\caver3\\out_*_" + cleanStructureName + "\\" + cleanStructureName + "_" + cleanFileType + ".dat",
                "C:\\nmanalyst\\caver3\\" + cleanStructureName + "\\" + cleanStructureName + "_" + cleanFileType + ".dat",
                "C:\\nmanalyst\\caver3\\out_*_" + cleanStructureName + "\\" + cleanStructureName + "_" + cleanFileType + ".dat"
            };

            for (String path : standardPaths) {
                // Handle wildcards in path
                if (path.contains("*")) {
                    Optional<File> found = findWithWildcard(path);
                    if (found.isPresent()) {
                        LOG.info("Found file with wildcard path: " + found.get().getAbsolutePath());
                        return found;
                    }
                } else {
                    File file = new File(path);
                    if (file.exists()) {
                        LOG.info("Found file at standard Windows path: " + file.getAbsolutePath());
                        return Optional.of(file);
                    }
                }
            }
        } else {
            // macOS standard paths
            String[] standardPaths = {
                System.getProperty("user.home") + "/nmanalyst/caver3/" + cleanStructureName + "/" + cleanStructureName + "_" + cleanFileType + ".dat",
                System.getProperty("user.home") + "/nmanalyst/caver3/out_*_" + cleanStructureName + "/" + cleanStructureName + "_" + cleanFileType + ".dat",
                "/Users/" + System.getProperty("user.name") + "/nmanalyst/caver3/" + cleanStructureName + "/" + cleanStructureName + "_" + cleanFileType + ".dat",
                "/Users/" + System.getProperty("user.name") + "/nmanalyst/caver3/out_*_" + cleanStructureName + "/" + cleanStructureName + "_" + cleanFileType + ".dat"
            };

            for (String path : standardPaths) {
                // Handle wildcards in path
                if (path.contains("*")) {
                    Optional<File> found = findWithWildcard(path);
                    if (found.isPresent()) {
                        LOG.info("Found file with wildcard path: " + found.get().getAbsolutePath());
                        return found;
                    }
                } else {
                    File file = new File(path);
                    if (file.exists()) {
                        LOG.info("Found file at standard macOS path: " + file.getAbsolutePath());
                        return Optional.of(file);
                    }
                }
            }
        }

        // Strategy 3: Try relative path if available
        if (relativePath != null && !relativePath.isEmpty()) {
            String sanitizedRelativePath = PathSanitizer.sanitizePath(relativePath);

            // Try with base directories
            List<File> baseDirs = getStandardBaseDirectories();
            for (File baseDir : baseDirs) {
                if (baseDir.exists() && baseDir.isDirectory()) {
                    File resolvedFile = new File(baseDir, sanitizedRelativePath);
                    File resolvedFileWithType = new File(
                            resolvedFile.getParentFile(),
                            cleanStructureName + "_" + cleanFileType + ".dat"
                    );

                    if (resolvedFile.exists()) {
                        LOG.info("Found file using relative path: " + resolvedFile.getAbsolutePath());
                        return Optional.of(resolvedFile);
                    }

                    if (resolvedFileWithType.exists()) {
                        LOG.info("Found file using relative path with type: " + resolvedFileWithType.getAbsolutePath());
                        return Optional.of(resolvedFileWithType);
                    }
                }
            }
        }

        // Strategy 4: Direct search in caver3 directory for any matching file
        // This handles cases where the timestamps in directory names differ
        File caver3Dir = new File(System.getProperty("user.home"), "nmanalyst/caver3");
        if (caver3Dir.exists() && caver3Dir.isDirectory()) {
            Optional<File> found = findDataFileInDirectory(caver3Dir, cleanStructureName, cleanFileType);
            if (found.isPresent()) {
                LOG.info("Found file by directory search: " + found.get().getAbsolutePath());
                return found;
            }
        }

        LOG.warn("Failed to resolve file path for structure: " + structureName + ", file type: " + fileType);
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
