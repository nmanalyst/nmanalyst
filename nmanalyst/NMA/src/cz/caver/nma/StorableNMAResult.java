package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import cz.caver.nma.util.PathSanitizer;
import cz.caver.workspace.annotation.WorkspaceType;
import org.openide.util.Lookup;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Enhanced version of StorableNMAResult with cross-platform support. Adds
 * relative path information for better cross-platform compatibility.
 *
 * @author Pierre
 */
@WorkspaceType(uuid = "7b7d6c85-d338-4a92-b41d-990c26014299",
        fieldOrder = {"id", "name", "type", "storableNmas",
            "computationDirectory", "relativeComputationPath", "originatingOS",
            "filenames", "isComputed", "sliderNmaRangeMin",
            "sliderNmaRangeMax"})
public class StorableNMAResult {

    @XStreamAlias("id")
    public int id;

    @XStreamAlias("name")
    public String name;

    @XStreamAlias("type")
    public String type;

    @XStreamAlias("storableNmas")
    public StorableNMAs storableNmas;

    @XStreamAlias("computationDirectory")
    public File computationDirectory;

    @XStreamAlias("relativeComputationPath")
    public String relativeComputationPath;

    @XStreamAlias("originatingOS")
    public String originatingOS;

    @XStreamAlias("filenames")
    public Map<Integer, String> filenames = new HashMap<>();

    @XStreamAlias("isComputed")
    public Boolean isComputed;

    @XStreamAlias("sliderNmaRangeMin")
    public Integer sliderNmaRangeMin;

    @XStreamAlias("sliderNmaRangeMax")
    public Integer sliderNmaRangeMax;

    static final Log LOG = new Log(Functions.class);

    /**
     * Default constructor for deserialization.
     */
    public StorableNMAResult() {
        // For deserialization
    }

    /**
     * Creates a new StorableNMAResult from an NMAResult. Ensures proper
     * handling of the computation directory path.
     *
     * @param nmaResult The NMAResult to store
     */
    /**
     * Enhanced constructor that properly normalizes paths for cross-platform
     * compatibility
     */
    public StorableNMAResult(NMAResult nmaResult) {
        id = nmaResult.getId();
        name = nmaResult.getName();
        type = nmaResult.getType();
        filenames = nmaResult.getFilenames();
        isComputed = nmaResult.getIsComputed();

        // Store the originating OS information
        originatingOS = System.getProperty("os.name");

        // Handle computation directory properly
        if (nmaResult.getComputationDirectory() != null) {
            // First, ensure the path is sanitized and normalized
            String sanitizedPath = PathSanitizer.sanitizePath(nmaResult.getComputationDirectory().getAbsolutePath());
            computationDirectory = new File(sanitizedPath);

            // Create platform-independent relative path
            createRelativePath(computationDirectory);
        } else {
            computationDirectory = null;
            relativeComputationPath = null;
        }
    }

    /**
     * Creates a platform-independent relative path from a variety of base
     * directories. This greatly improves cross-platform compatibility.
     *
     * @param directory The directory to create a relative path for
     */
    public void createRelativePath(File directory) {
        if (directory == null) {
            relativeComputationPath = null;
            return;
        }

        try {
            // Get standard base directories to try
            List<File> baseDirs = new ArrayList<>();

            // Add CAVER_HOME and nmanalyst directories
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            if (cfg != null) {
                String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
                    baseDirs.add(new File(caverHomeStr));
                    baseDirs.add(new File(caverHomeStr, CrossPlatformWorkspaceManager.CAVER_3_DIR));
                }
            }

            // Add user home and nmanalyst directories
            File userHome = new File(System.getProperty("user.home"));
            baseDirs.add(userHome);
            baseDirs.add(new File(userHome, "nmanalyst"));
            baseDirs.add(new File(userHome, "nmanalyst/caver3"));

            // Platform-specific standards
            if (PathSanitizer.isWindowsOS()) {
                baseDirs.add(new File("C:\\nmanalyst"));
                baseDirs.add(new File("C:\\nmanalyst\\caver3"));
            } else {
                baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
                baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Library/Application Support/nmanalyst"));
            }

            // Try to create relative path from each base directory
            Path directoryPath = directory.toPath();
            for (File baseDir : baseDirs) {
                if (!baseDir.exists()) {
                    continue;
                }

                Path basePath = baseDir.toPath();
                if (directoryPath.startsWith(basePath)) {
                    // Found a valid base path, create relative path using platform-independent format
                    String relativePath = basePath.relativize(directoryPath).toString();

                    // Store using forward slashes for platform independence
                    relativeComputationPath = relativePath.replace('\\', '/');
                    LOG.info("Created relative path: " + relativeComputationPath);
                    return;
                }
            }

            // If we couldn't create a relative path, store a marker to indicate this
            relativeComputationPath = "__ABSOLUTE_PATH__";
            LOG.warn("Could not create relative path for: " + directory.getAbsolutePath());

        } catch (Exception e) {
            LOG.warn("Error creating relative path: " + e.getMessage(), e);
            relativeComputationPath = null;
        }
    }

    /**
     * Improved cross-platform directory resolution that handles both Windows
     * and macOS paths.
     */
    public File getResolvedComputationDirectory(String structureName) {
        if (computationDirectory == null) {
            return null;
        }

        // First check if the directory exists as is (direct hit)
        if (computationDirectory.exists()) {
            LOG.info("Found computation directory directly: " + computationDirectory.getAbsolutePath());
            return computationDirectory;
        }

        // If we have a relative path, try to resolve it
        if (relativeComputationPath != null && !relativeComputationPath.isEmpty()
                && !relativeComputationPath.equals("__ABSOLUTE_PATH__")) {
            // Try resolving from standard base directories
            List<File> baseDirs = new ArrayList<>();

            // Add CAVER_HOME and nmanalyst directories
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            if (cfg != null) {
                String caverHomeStr = (String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
                    baseDirs.add(new File(caverHomeStr));
                    baseDirs.add(new File(caverHomeStr, CrossPlatformWorkspaceManager.CAVER_3_DIR));
                }
            }

            // Add user home and nmanalyst directories
            File userHome = new File(System.getProperty("user.home"));
            baseDirs.add(userHome);
            baseDirs.add(new File(userHome, "nmanalyst"));
            baseDirs.add(new File(userHome, "nmanalyst/caver3"));

            // Platform-specific standards
            if (PathSanitizer.isWindowsOS()) {
                baseDirs.add(new File("C:\\nmanalyst"));
                baseDirs.add(new File("C:\\nmanalyst\\caver3"));
            } else {
                baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
                baseDirs.add(new File("/Users/" + System.getProperty("user.name") + "/Library/Application Support/nmanalyst"));
            }

            // Convert relative path to current OS format
            String osPath = PathSanitizer.isWindowsOS()
                    ? relativeComputationPath.replace('/', '\\')
                    : relativeComputationPath.replace('\\', '/');

            // Try each base directory
            for (File baseDir : baseDirs) {
                if (!baseDir.exists()) {
                    continue;
                }

                File resolvedDir = new File(baseDir, osPath);
                if (resolvedDir.exists()) {
                    LOG.info("Resolved directory via relative path: " + resolvedDir.getAbsolutePath());
                    return resolvedDir;
                }
            }
        }

        // Try platform-specific conversion for absolute paths
        boolean currentlyWindows = PathSanitizer.isWindowsOS();
        boolean wasWindows = originatingOS != null && originatingOS.toLowerCase().startsWith("windows");

        if (currentlyWindows != wasWindows) {
            // Try platform-specific conversion
            File convertedDir = convertBetweenPlatforms(computationDirectory, wasWindows, structureName);
            if (convertedDir != null && convertedDir.exists()) {
                LOG.info("Resolved directory via platform conversion: " + convertedDir.getAbsolutePath());
                return convertedDir;
            }
        }

        // Last resort - try a deep search based on structure name
        File searchResult = searchByStructureName(structureName);
        if (searchResult != null) {
            LOG.info("Found directory via deep search: " + searchResult.getAbsolutePath());
            return searchResult;
        }

        // Return original as fallback - will be handled by caller
        return computationDirectory;
    }

    /**
     * Converts a path between Windows and macOS formats.
     */
    private File convertBetweenPlatforms(File originalPath, boolean fromWindows, String structureName) {
        if (originalPath == null) {
            return null;
        }

        String pathStr = originalPath.getAbsolutePath();

        // Windows to macOS conversion
        if (fromWindows && !PathSanitizer.isWindowsOS()) {
            // Extract drive letter (C:, D:, etc.)
            if (pathStr.matches("^[A-Za-z]:\\\\.*")) {
                String driveLetter = pathStr.substring(0, 1).toLowerCase();
                String remainingPath = pathStr.substring(3).replace('\\', '/');

                // Check for user directories
                if (remainingPath.startsWith("Users/")) {
                    int nextSlash = remainingPath.indexOf('/', "Users/".length());
                    if (nextSlash > 0) {
                        // Replace Windows username with macOS username
                        String macPath = "/Users/" + System.getProperty("user.name")
                                + remainingPath.substring(nextSlash);
                        return new File(macPath);
                    }
                }

                // Try standard locations
                List<String> macRoots = new ArrayList<>();
                macRoots.add("/Users/" + System.getProperty("user.name"));
                macRoots.add("/Users/" + System.getProperty("user.name") + "/nmanalyst");

                for (String macRoot : macRoots) {
                    // Replace Windows drive with macOS base
                    File macFile = new File(macRoot + "/" + remainingPath);
                    if (macFile.exists()) {
                        return macFile;
                    }
                }
            }
        } // macOS to Windows conversion
        else if (!fromWindows && PathSanitizer.isWindowsOS()) {
            if (pathStr.startsWith("/Users/")) {
                // Extract username from path
                int nextSlash = pathStr.indexOf('/', "/Users/".length());
                if (nextSlash > 0) {
                    String remainingPath = pathStr.substring(nextSlash).replace('/', '\\');

                    // Try common Windows paths
                    List<String> winRoots = new ArrayList<>();
                    winRoots.add("C:\\Users\\" + System.getProperty("user.name"));
                    winRoots.add("C:\\nmanalyst");

                    for (String winRoot : winRoots) {
                        File winFile = new File(winRoot + remainingPath);
                        if (winFile.exists()) {
                            return winFile;
                        }
                    }
                }
            }
        }

        return null;
    }

    /**
     * Searches for directories related to the given structure name. Implements
     * a timeout to prevent excessive searching.
     */
    private File searchByStructureName(String structureName) {
        // Sanitize the structure name for search
        String cleanName = PathSanitizer.sanitizeFilename(structureName);

        // Standard locations to search
        List<File> searchLocations = new ArrayList<>();
        searchLocations.add(new File(System.getProperty("user.home"), "nmanalyst/caver3"));

        if (PathSanitizer.isWindowsOS()) {
            searchLocations.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            searchLocations.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
        }

        // Try to find directories that match the structure name with a timeout
        long startTime = System.currentTimeMillis();
        long timeout = 15000; // 15 seconds maximum

        for (File location : searchLocations) {
            if (!location.exists() || !location.isDirectory()) {
                continue;
            }

            try {
                // Use Files.walk with maxDepth to limit search depth
                Optional<File> found = Files.walk(location.toPath(), 3)
                        .filter(path -> {
                            // Check if we've exceeded timeout
                            if (System.currentTimeMillis() - startTime > timeout) {
                                throw new RuntimeException("Search timeout exceeded");
                            }

                            // Look for matching directories
                            File file = path.toFile();
                            return file.isDirectory()
                                    && (file.getName().contains(cleanName)
                                    || file.getName().contains("out_") && file.getName().endsWith("_" + cleanName));
                        })
                        .map(Path::toFile)
                        .findFirst();

                if (found.isPresent()) {
                    return found.get();
                }
            } catch (Exception e) {
                if (e instanceof RuntimeException && e.getMessage().equals("Search timeout exceeded")) {
                    LOG.warn("Search timeout exceeded for structure: " + structureName);
                } else {
                    LOG.warn("Error searching for structure directory: " + e.getMessage());
                }
                break;
            }
        }

        return null;
    }

    /**
     * Simple pattern matching for directory names.
     */
    private boolean matchesPattern(String name, String pattern) {
        if (pattern.equals("*")) {
            return true;
        } else if (pattern.startsWith("*") && pattern.endsWith("*")) {
            String middle = pattern.substring(1, pattern.length() - 1);
            return name.contains(middle);
        } else if (pattern.startsWith("*")) {
            String end = pattern.substring(1);
            return name.endsWith(end);
        } else if (pattern.endsWith("*")) {
            String start = pattern.substring(0, pattern.length() - 1);
            return name.startsWith(start);
        } else {
            return name.equals(pattern);
        }
    }
}
