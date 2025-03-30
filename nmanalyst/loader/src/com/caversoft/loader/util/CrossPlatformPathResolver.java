package com.caversoft.loader.util;

import com.caversoft.configuration.Configuration;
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
import java.util.Arrays;
import java.util.Comparator;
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
        LOG.info("Resolving file path for: "
                + (originalPath != null ? originalPath.getAbsolutePath() : "null")
                + ", fileType: " + fileType
                + ", structureName: " + structureName);

        // Check for invalid or concatenated paths and clean them up
        if (originalPath != null) {
            String pathStr = originalPath.getAbsolutePath();

            // Detect concatenated paths
            if (PathSanitizer.containsConcatenatedPath(pathStr)) {
                String cleanPath = PathSanitizer.extractDominantPath(pathStr);
                originalPath = new File(cleanPath);
                LOG.info("Processed concatenated path to: " + originalPath.getAbsolutePath());
            }

            // Check if the file exists directly
            if (originalPath.exists()) {
                LOG.info("Found file at original path: " + originalPath.getAbsolutePath());
                return Optional.of(originalPath);
            }

            // Check if the filename contains backslashes or other path separators
            String filename = originalPath.getName();
            if (filename.contains("\\") || filename.contains("/")) {
                LOG.warn("Filename contains path separators: " + filename);

                // Try to find the file in the parent directory
                File parentDir = originalPath.getParentFile();
                if (parentDir != null && parentDir.exists()) {
                    // Try to locate the actual file by searching
                    Optional<File> foundFile = findFileWithSimilarName(parentDir, fileType, structureName);
                    if (foundFile.isPresent()) {
                        LOG.info("Found file with similar name: " + foundFile.get().getAbsolutePath());
                        return foundFile;
                    }
                }
            }
        }

        // Clean structure name and file type
        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);
        String cleanFileType = PathSanitizer.sanitizeFilename(fileType);

        // Search in standard locations with comprehensive fallback
        Optional<File> result = findFileInStandardLocations(cleanStructureName, cleanFileType);
        if (result.isPresent()) {
            return result;
        }

        // Try cross-platform path conversion if we have an original path
        if (originalPath != null) {
            Optional<File> convertedPath = convertPathBetweenPlatforms(originalPath, structureName);
            if (convertedPath.isPresent()) {
                return convertedPath;
            }
        }

        // Try with relative path as a fallback
        if (relativePath != null && !relativePath.isEmpty()) {
            Optional<File> resolvedRelative = resolveFromRelativePath(relativePath, fileType, structureName);
            if (resolvedRelative.isPresent()) {
                return resolvedRelative;
            }
        }

        // Last resort: comprehensive recursive search
        return deepSearchForFile(structureName, fileType);
    }

    /**
     * Finds a file with a similar name in a directory, handling cases where the
     * filename contains path separators.
     */
    private Optional<File> findFileWithSimilarName(File directory, String fileType, String structureName) {
        if (!directory.exists() || !directory.isDirectory()) {
            return Optional.empty();
        }

        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);

        // Look for files with matching structure name and file type
        File[] matchingFiles = directory.listFiles((dir, name) -> {
            return name.contains(cleanStructureName) && name.contains(fileType) && name.endsWith(".dat");
        });

        if (matchingFiles != null && matchingFiles.length > 0) {
            // Sort by last modified time, newest first
            Arrays.sort(matchingFiles, Comparator.comparing(File::lastModified).reversed());
            return Optional.of(matchingFiles[0]);
        }

        // If we couldn't find a match, look in subdirectories
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                Optional<File> found = findFileWithSimilarName(subdir, fileType, structureName);
                if (found.isPresent()) {
                    return found;
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Performs a deep search across standard locations to find a matching file.
     */
    public Optional<File> deepSearchForFile(String structureName, String fileType) {
        List<File> searchDirectories = getStandardBaseDirectories();

        // Add built-in locations to search
        File userHome = new File(System.getProperty("user.home"));
        searchDirectories.add(new File(userHome, "nmanalyst"));
        searchDirectories.add(new File(userHome, "nmanalyst/caver3"));

        // On macOS, also look in common alternate locations
        if (!isWindowsOS()) {
            searchDirectories.add(new File(userHome, "Documents/nmanalyst"));
            searchDirectories.add(new File(userHome, "Library/Application Support/nmanalyst"));
        }

        String cleanStructureName = PathSanitizer.sanitizeFilename(structureName);

        // Search for matching files in all locations
        for (File baseDir : searchDirectories) {
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                continue;
            }

            // Use Files.walkFileTree for comprehensive search
            try {
                final List<File> matchingFiles = new ArrayList<>();
                Files.walkFileTree(baseDir.toPath(), new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                        String filename = file.getFileName().toString();
                        // Match files with structure name and file type
                        if (filename.contains(cleanStructureName)
                                && filename.contains(fileType)
                                && filename.endsWith(".dat")) {
                            matchingFiles.add(file.toFile());
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) {
                        // Skip files/directories we can't access
                        return FileVisitResult.CONTINUE;
                    }
                });

                if (!matchingFiles.isEmpty()) {
                    // Sort by last modified, newest first
                    matchingFiles.sort(Comparator.comparing(File::lastModified).reversed());
                    LOG.info("Found file through deep search: " + matchingFiles.get(0).getAbsolutePath());
                    return Optional.of(matchingFiles.get(0));
                }
            } catch (IOException e) {
                LOG.warn("Error during deep file search: " + e.getMessage());
            }
        }

        return Optional.empty();
    }

    /**
     * Converts a path from one platform format to another.
     */
    private Optional<File> convertPathBetweenPlatforms(File originalPath, String structureName) {
        if (originalPath == null) {
            return Optional.empty();
        }

        String originalPathStr = originalPath.getAbsolutePath();
        boolean isCurrentlyWindows = isWindowsOS();
        boolean isWindowsPath = originalPathStr.matches("^[A-Za-z]:\\\\.*");

        // Convert Windows to macOS
        if (isWindowsPath && !isCurrentlyWindows) {
            // Extract drive letter and path
            String driveLetter = originalPathStr.substring(0, 1).toLowerCase();
            String pathPart = originalPathStr.substring(2).replace('\\', '/');

            // Try mapping based on standard patterns
            String username = System.getProperty("user.name");

            // Check for common paths
            if (pathPart.startsWith("Users")) {
                // Extract Windows username
                int nextSep = pathPart.indexOf('\\', "Users\\".length());
                if (nextSep > 0) {
                    String winUsername = pathPart.substring("Users\\".length(), nextSep);
                    String restOfPath = pathPart.substring(nextSep);

                    // Replace with macOS username
                    String macPath = "/Users/" + username + restOfPath.replace('\\', '/');
                    File macFile = new File(macPath);
                    if (macFile.exists()) {
                        LOG.info("Converted Windows path to macOS: " + originalPathStr + " -> " + macPath);
                        return Optional.of(macFile);
                    }
                }
            }

            // Try standard locations with just the filename
            String filename = originalPath.getName();
            if (!filename.isEmpty()) {
                File userHomeDir = new File(System.getProperty("user.home"));
                File nmanalystDir = new File(userHomeDir, "nmanalyst/caver3");

                // Look for similar files in nmanalyst directory
                if (nmanalystDir.exists()) {
                    Optional<File> foundFile = findFileWithSimilarName(nmanalystDir,
                            filename.substring(filename.lastIndexOf('_') + 1,
                                    filename.lastIndexOf('.')),
                            structureName);
                    if (foundFile.isPresent()) {
                        return foundFile;
                    }
                }
            }
        } // Convert macOS to Windows
        else if (!isWindowsPath && isCurrentlyWindows) {
            // Handle macOS path conversion
            if (originalPathStr.startsWith("/Users/")) {
                // Extract macOS username and path
                int nextSep = originalPathStr.indexOf('/', "/Users/".length());
                if (nextSep > 0) {
                    String macUsername = originalPathStr.substring("/Users/".length(), nextSep);
                    String restOfPath = originalPathStr.substring(nextSep);

                    // Replace with Windows username and format
                    String winPath = "C:\\Users\\" + System.getProperty("user.name")
                            + restOfPath.replace('/', '\\');
                    File winFile = new File(winPath);
                    if (winFile.exists()) {
                        LOG.info("Converted macOS path to Windows: " + originalPathStr + " -> " + winPath);
                        return Optional.of(winFile);
                    }
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Finds a file in standard locations based on structure name and file type.
     *
     * @param structureName The structure name to search for
     * @param fileType The file type to search for
     * @return The found file if successful, empty otherwise
     */
    private Optional<File> findFileInStandardLocations(String structureName, String fileType) {
        List<File> standardDirs = getStandardBaseDirectories();

        // Add other common locations
        File userHome = new File(System.getProperty("user.home"));
        standardDirs.add(new File(userHome, "nmanalyst"));
        standardDirs.add(new File(userHome, "nmanalyst/caver3"));

        if (isWindowsOS()) {
            standardDirs.add(new File("C:\\nmanalyst"));
            standardDirs.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            standardDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
            standardDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Library/Application Support/nmanalyst"));
        }

        // Look for matching files in each directory
        for (File dir : standardDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            // Try with direct filename first
            File directFile = new File(dir, structureName + "_" + fileType + ".dat");
            if (directFile.exists() && directFile.isFile()) {
                LOG.info("Found file in standard location: " + directFile.getAbsolutePath());
                return Optional.of(directFile);
            }

            // Look in subdirectories with timestamps
            File[] subdirs = dir.listFiles(File::isDirectory);
            if (subdirs != null) {
                for (File subdir : subdirs) {
                    // Check if directory name contains structure name
                    if (subdir.getName().contains(structureName)) {
                        File subFile = new File(subdir, structureName + "_" + fileType + ".dat");
                        if (subFile.exists() && subFile.isFile()) {
                            LOG.info("Found file in subdirectory: " + subFile.getAbsolutePath());
                            return Optional.of(subFile);
                        }
                    }

                    // Look for directories with "out_" prefix (timestamp directories)
                    if (subdir.getName().startsWith("out_")) {
                        // Check deeper subdirectories
                        File[] timestampDirs = subdir.listFiles(File::isDirectory);
                        if (timestampDirs != null) {
                            for (File timestampDir : timestampDirs) {
                                File tsFile = new File(timestampDir, structureName + "_" + fileType + ".dat");
                                if (tsFile.exists() && tsFile.isFile()) {
                                    LOG.info("Found file in timestamp directory: " + tsFile.getAbsolutePath());
                                    return Optional.of(tsFile);
                                }
                            }
                        }

                        // Also check at this level
                        File dirFile = new File(subdir, structureName + "_" + fileType + ".dat");
                        if (dirFile.exists() && dirFile.isFile()) {
                            LOG.info("Found file in timestamp directory: " + dirFile.getAbsolutePath());
                            return Optional.of(dirFile);
                        }
                    }
                }
            }
        }

        LOG.info("No file found in standard locations for " + structureName + ", type: " + fileType);
        return Optional.empty();
    }

    /**
     * Resolves a path from a relative path string.
     *
     * @param relativePath The relative path
     * @param fileType The file type
     * @param structureName The structure name
     * @return The resolved file if successful, empty otherwise
     */
    private Optional<File> resolveFromRelativePath(String relativePath, String fileType, String structureName) {
        if (relativePath == null || relativePath.isEmpty()) {
            return Optional.empty();
        }

        LOG.info("Attempting to resolve from relative path: " + relativePath + " for " + structureName);

        // Sanitize the path separators for the current platform
        String sanitizedRelativePath = isWindowsOS()
                ? relativePath.replace('/', '\\')
                : relativePath.replace('\\', '/');

        List<File> baseDirs = new ArrayList<>();

        // Add standard base directories to check
        baseDirs.addAll(getStandardBaseDirectories());

        // Add default locations
        File userHome = new File(System.getProperty("user.home"));
        baseDirs.add(userHome);
        baseDirs.add(new File(userHome, "nmanalyst"));

        // Get CAVER_HOME from configuration if available
        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
        if (cfg != null) {
            String caverHomeDirString = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
            File caverHomeDir = new File(caverHomeDirString);
            if (caverHomeDir.exists()) {
                baseDirs.add(caverHomeDir);
                String windowsDrive = ""; // example C:
                if (PathSanitizer.isWindowsOS()) {
                    windowsDrive = caverHomeDirString.substring(0, 2).toLowerCase();
                }
                String caver3HomeDirString = "";
                caver3HomeDirString = PathSanitizer.isWindowsOS() ? windowsDrive + File.separator + "Users" + System.getProperty("user.name")
                        + File.separator + "Documents" + File.separator + "nmanalyst" + File.separator + "caver3" : File.separator + "Users" + System.getProperty("user.name")
                        + File.separator + "nmanalyst" + File.separator + "caver3";

                baseDirs.add(new File(caverHomeDir, caver3HomeDirString));
            }
        }

        // Try each base directory
        for (File baseDir : baseDirs) {
            if (!baseDir.exists() || !baseDir.isDirectory()) {
                continue;
            }

            // Try to resolve relative to this base directory
            File resolvedDir = new File(baseDir, sanitizedRelativePath);

            // Check if the directory exists
            if (resolvedDir.exists()) {
                // If looking for a specific file, check if it exists
                if (fileType != null) {
                    File resolvedFile = new File(resolvedDir, structureName + "_" + fileType + ".dat");
                    if (resolvedFile.exists() && resolvedFile.isFile()) {
                        LOG.info("Resolved file from relative path: " + resolvedFile.getAbsolutePath());
                        return Optional.of(resolvedFile);
                    }
                } else {
                    // Just looking for the directory
                    LOG.info("Resolved directory from relative path: " + resolvedDir.getAbsolutePath());
                    return Optional.of(resolvedDir);
                }
            }
        }

        LOG.info("Failed to resolve from relative path: " + relativePath);
        return Optional.empty();
    }

    /**
 * Finds a file by name across standard directories.
 * 
 * @param filename The filename to find
 * @param structureName The structure name for context (may be used for matching subdirectories)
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
