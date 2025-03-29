package cz.caver.nma.util;

import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import org.openide.util.Lookup;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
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
        LOG.info("Resolving file path for: "
                + (originalPath != null ? originalPath.getAbsolutePath() : "null")
                + ", fileType: " + fileType
                + ", structureName: " + structureName);

        // Check for concatenated paths and clean them up first
        if (originalPath != null) {
            String cleanPath = PathSanitizer.sanitizePath(originalPath.getAbsolutePath());
            originalPath = new File(cleanPath);
            LOG.info("Cleaned original path: " + originalPath.getAbsolutePath());
        }

        // Clean structure name and file type
        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);
        String cleanFileType = PathSanitizer.sanitizeFilename(fileType);

        // Strategy 1: Direct path resolution if original path exists
        if (originalPath != null && originalPath.exists()) {
            LOG.info("Found file at original path: " + originalPath.getAbsolutePath());
            return Optional.of(originalPath);
        }

        // Strategy 2: Try with relative path if available
        if (relativePath != null && !relativePath.isEmpty()) {
            // Try with nmanalyst directory
            File nmanalystDir = new File(System.getProperty("user.home"), "nmanalyst");
            if (nmanalystDir.exists()) {
                String sanitizedRelativePath = PathSanitizer.sanitizePath(relativePath);
                File resolvedDir = new File(nmanalystDir, sanitizedRelativePath);

                // Try direct file
                File resolvedFile = new File(resolvedDir, cleanStructureName + "_" + cleanFileType + ".dat");
                if (resolvedFile.exists()) {
                    LOG.info("Found file using relative path with nmanalyst dir: " + resolvedFile.getAbsolutePath());
                    return Optional.of(resolvedFile);
                }

                // If the directory exists, check for files with various patterns
                if (resolvedDir.exists() && resolvedDir.isDirectory()) {
                    File[] files = resolvedDir.listFiles();
                    if (files != null) {
                        for (File file : files) {
                            if (file.isFile() && file.getName().contains(cleanStructureName)
                                    && file.getName().contains(cleanFileType)) {
                                LOG.info("Found file in relative directory: " + file.getAbsolutePath());
                                return Optional.of(file);
                            }
                        }
                    }
                }
            }

            // Try with CAVER_HOME directory
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            if (cfg != null) {
                File caver3Dir = new File((String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR),
                        Caver3.CAVER_3_DIR);
                if (caver3Dir.exists()) {
                    String sanitizedRelativePath = PathSanitizer.sanitizePath(relativePath);
                    File resolvedDir = new File(caver3Dir, sanitizedRelativePath);

                    // Try direct file
                    File resolvedFile = new File(resolvedDir, cleanStructureName + "_" + cleanFileType + ".dat");
                    if (resolvedFile.exists()) {
                        LOG.info("Found file using relative path with CAVER_HOME: " + resolvedFile.getAbsolutePath());
                        return Optional.of(resolvedFile);
                    }

                    // If the directory exists, check for files with various patterns
                    if (resolvedDir.exists() && resolvedDir.isDirectory()) {
                        File[] files = resolvedDir.listFiles();
                        if (files != null) {
                            for (File file : files) {
                                if (file.isFile() && file.getName().contains(cleanStructureName)
                                        && file.getName().contains(cleanFileType)) {
                                    LOG.info("Found file in relative directory: " + file.getAbsolutePath());
                                    return Optional.of(file);
                                }
                            }
                        }
                    }
                }
            }
        }

        // Strategy 3: Search in standard directories by structure name and file type
        // Start with the most specific paths
        File nmanalystDir = new File(System.getProperty("user.home"), "nmanalyst/caver3");
        if (nmanalystDir.exists() && nmanalystDir.isDirectory()) {
            // Pattern 1: Look in structure-named directory
            File structureDir = new File(nmanalystDir, cleanStructureName);
            if (structureDir.exists() && structureDir.isDirectory()) {
                File dataFile = new File(structureDir, cleanStructureName + "_" + cleanFileType + ".dat");
                if (dataFile.exists()) {
                    LOG.info("Found file in structure directory: " + dataFile.getAbsolutePath());
                    return Optional.of(dataFile);
                }
            }

            // Pattern 2: Look for timestamp directories with structure name
            File[] dirs = nmanalystDir.listFiles(File::isDirectory);
            if (dirs != null) {
                for (File dir : dirs) {
                    if (dir.getName().contains(cleanStructureName)
                            || (dir.getName().startsWith("out_") && dir.getName().endsWith("_" + cleanStructureName))) {

                        // Try direct file
                        File dataFile = new File(dir, cleanStructureName + "_" + cleanFileType + ".dat");
                        if (dataFile.exists()) {
                            LOG.info("Found file in timestamp directory: " + dataFile.getAbsolutePath());
                            return Optional.of(dataFile);
                        }

                        // Look in subdirectories 
                        File[] subdirs = dir.listFiles(File::isDirectory);
                        if (subdirs != null) {
                            for (File subdir : subdirs) {
                                File subDataFile = new File(subdir, cleanStructureName + "_" + cleanFileType + ".dat");
                                if (subDataFile.exists()) {
                                    LOG.info("Found file in nested directory: " + subDataFile.getAbsolutePath());
                                    return Optional.of(subDataFile);
                                }
                            }
                        }

                        // Look for files with backslashes in names (corrupted paths)
                        File[] files = dir.listFiles(File::isFile);
                        if (files != null) {
                            for (File file : files) {
                                if (file.getName().contains(cleanStructureName)
                                        && file.getName().contains(cleanFileType)) {
                                    LOG.info("Found file with matching name: " + file.getAbsolutePath());
                                    return Optional.of(file);
                                }
                            }
                        }
                    }
                }
            }

            // Comprehensive recursive search as a last resort
            try {
                List<File> matchingFiles = new ArrayList<>();
                Files.walkFileTree(nmanalystDir.toPath(), new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) {
                        String filename = path.getFileName().toString();
                        if (filename.contains(cleanStructureName) && filename.contains(cleanFileType)) {
                            matchingFiles.add(path.toFile());
                        }
                        return FileVisitResult.CONTINUE;
                    }
                });

                if (!matchingFiles.isEmpty()) {
                    // Sort by modification time, newest first
                    matchingFiles.sort(Comparator.comparing(File::lastModified).reversed());
                    LOG.info("Found file through recursive search: " + matchingFiles.get(0).getAbsolutePath());
                    return Optional.of(matchingFiles.get(0));
                }
            } catch (IOException e) {
                LOG.warn("Error during recursive search: " + e.getMessage());
            }
        }

        LOG.warn("Failed to resolve file path for: " + cleanStructureName + ", type: " + cleanFileType);
        return Optional.empty();
    }

    /**
     * Converts a Windows path to a macOS equivalent path.
     */
    private String convertWindowsToMacPath(String windowsPath, String structureName) {
        // Basic conversion from C:\Users\Username\... to /Users/macusername/...
        if (windowsPath.startsWith("C:\\Users\\")) {
            String afterUsers = windowsPath.substring("C:\\Users\\".length());
            int backslashIndex = afterUsers.indexOf('\\');

            if (backslashIndex >= 0) {
                String windowsUsername = afterUsers.substring(0, backslashIndex);
                String remainingPath = afterUsers.substring(backslashIndex);

                // Convert backslashes to forward slashes
                remainingPath = remainingPath.replace('\\', '/');

                // Use the current macOS username
                String macOSUsername = System.getProperty("user.name");

                return "/Users/" + macOSUsername + remainingPath;
            }
        }

        // Try to search for the structureName as a fallback
        return null;
    }

    /**
     * Recursively searches for a file in a directory.
     */
    private Optional<File> searchRecursively(File directory, String filename) {
        if (!directory.exists() || !directory.isDirectory()) {
            return Optional.empty();
        }

        File[] files = directory.listFiles();
        if (files == null) {
            return Optional.empty();
        }

        // First check direct matches
        for (File file : files) {
            if (file.isFile() && file.getName().equals(filename)) {
                return Optional.of(file);
            }
        }

        // Then check subdirectories
        for (File file : files) {
            if (file.isDirectory()) {
                Optional<File> found = searchRecursively(file, filename);
                if (found.isPresent()) {
                    return found;
                }
            }
        }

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
