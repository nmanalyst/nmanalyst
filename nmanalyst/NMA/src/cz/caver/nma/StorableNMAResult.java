package cz.caver.nma;

import com.caversoft.caverapi.caver3.api.Caver3;
import com.caversoft.configuration.Configuration;
import com.caversoft.log.Log;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import cz.caver.gui.functions.Functions;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.util.PathSanitizer;
import cz.caver.workspace.annotation.WorkspaceType;
import org.openide.util.Lookup;

import java.io.File;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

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
            // First, ensure the path is sanitized
            String sanitizedPath = PathSanitizer.sanitizePath(nmaResult.getComputationDirectory().getAbsolutePath());
            computationDirectory = new File(sanitizedPath);

            // Store a platform-independent relative path if possible
            try {
                // Get the base directory (nmanalyst directory)
                File userHome = new File(System.getProperty("user.home"));
                File nmanalystDir = new File(userHome, "nmanalyst");

                if (nmanalystDir.exists()) {
                    Path nmanalystPath = nmanalystDir.toPath();
                    Path computationPath = computationDirectory.toPath();

                    // Only calculate relative path if it's under the nmanalyst directory
                    if (computationPath.startsWith(nmanalystPath)) {
                        relativeComputationPath = nmanalystPath.relativize(computationPath).toString();
                        LOG.info("Created relative path: " + relativeComputationPath);
                    } else {
                        // Try other standard base directories
                        Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
                        if (cfg != null) {
                            File caver3Dir = new File((String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR),
                                    Caver3.CAVER_3_DIR);
                            if (caver3Dir.exists()) {
                                Path caver3Path = caver3Dir.toPath();
                                if (computationPath.startsWith(caver3Path)) {
                                    relativeComputationPath = caver3Path.relativize(computationPath).toString();
                                    LOG.info("Created relative path from CAVER_HOME: " + relativeComputationPath);
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                LOG.warn("Could not create relative path: " + e.getMessage());
                relativeComputationPath = null;
            }
        } else {
            computationDirectory = null;
            relativeComputationPath = null;
        }
    }

    /**
     * Handles path resolution without any cleanup mechanisms. Instead, uses
     * explicit platform detection and path conversion.
     */
    public File getResolvedComputationDirectory(String structureName) {
        if (computationDirectory == null) {
            return null;
        }

        // First check if the directory exists as is
        if (computationDirectory.exists()) {
            return computationDirectory;
        }

        // If we have a relative path, try to use it
        if (relativeComputationPath != null && !relativeComputationPath.isEmpty()) {
            // Get the current platform's nmanalyst directory
            File userHome = new File(System.getProperty("user.home"));
            File nmanalystDir = new File(userHome, "nmanalyst");

            if (nmanalystDir.exists()) {
                // Combine with the relative path using platform-specific separators
                File resolvedDir = new File(nmanalystDir, relativeComputationPath);
                if (resolvedDir.exists()) {
                    return resolvedDir;
                }
            }

            // Try with CAVER_HOME directory
            Configuration cfg = Lookup.getDefault().lookup(Configuration.class);
            if (cfg != null) {
                File caver3Dir = new File((String) cfg.getParameter(Configuration.PARAM_CAVER_HOME_DIR),
                        Caver3.CAVER_3_DIR);
                if (caver3Dir.exists()) {
                    File resolvedDir = new File(caver3Dir, relativeComputationPath);
                    if (resolvedDir.exists()) {
                        return resolvedDir;
                    }
                }
            }
        }

        // If the directory is from Windows and we're on macOS (or vice versa)
        boolean isCurrentlyWindows = System.getProperty("os.name").toLowerCase().contains("win");
        boolean wasWindows = originatingOS != null && originatingOS.toLowerCase().contains("win");

        if (isCurrentlyWindows != wasWindows) {
            // We need to convert the path
            String originalPath = computationDirectory.getAbsolutePath();

            if (wasWindows && !isCurrentlyWindows) {
                // Convert Windows path to macOS
                if (originalPath.matches("^[A-Za-z]:\\\\.*")) {
                    // Extract the part after the drive letter and first separator
                    String pathAfterDrive = originalPath.substring(3);

                    // Convert backslashes to forward slashes
                    pathAfterDrive = pathAfterDrive.replace('\\', '/');

                    // Try standard macOS locations
                    String macOSUsername = System.getProperty("user.name");

                    // Check if path contains "Users\Username"
                    if (pathAfterDrive.startsWith("Users/")) {
                        // Extract Windows username
                        int usernameEnd = pathAfterDrive.indexOf('/', "Users/".length());
                        if (usernameEnd > 0) {
                            // Replace Windows username with macOS username
                            String macPath = "/Users/" + macOSUsername
                                    + pathAfterDrive.substring(usernameEnd);

                            File macFile = new File(macPath);
                            if (macFile.exists()) {
                                return macFile;
                            }
                        }
                    }

                    // Try with nmanalyst directory appended
                    File nmanalystDir = new File("/Users/" + macOSUsername + "/nmanalyst");
                    if (pathAfterDrive.contains("nmanalyst")) {
                        int nmanalystIndex = pathAfterDrive.indexOf("nmanalyst");
                        String pathAfterNmanalyst = pathAfterDrive.substring(
                                nmanalystIndex + "nmanalyst".length());

                        File macFile = new File(nmanalystDir, pathAfterNmanalyst);
                        if (macFile.exists()) {
                            return macFile;
                        }
                    }
                }
            } else if (!wasWindows && isCurrentlyWindows) {
                // Convert macOS path to Windows
                if (originalPath.startsWith("/Users/")) {
                    // Extract username
                    int usernameEnd = originalPath.indexOf('/', "/Users/".length());
                    if (usernameEnd > 0) {
                        String windowsUsername = System.getProperty("user.name");
                        String windowsPath = "C:\\Users\\" + windowsUsername
                                + originalPath.substring(usernameEnd).replace('/', '\\');

                        File windowsFile = new File(windowsPath);
                        if (windowsFile.exists()) {
                            return windowsFile;
                        }
                    }
                }
            }
        }

        // Lastly, try standard locations based on structure name
        String cleanStructureName = structureName.replace('\\', '_').replace('/', '_');

        // Try both possible patterns
        String[] patterns = {
            "out_*_" + cleanStructureName,
            cleanStructureName
        };

        for (String pattern : patterns) {
            // Look in standard locations
            File[] locations = {
                new File(System.getProperty("user.home"), "nmanalyst/caver3"),
                new File("/Users/" + System.getProperty("user.name") + "/nmanalyst/caver3"),
                new File("C:\\Users\\" + System.getProperty("user.name") + "\\nmanalyst\\caver3"),
                new File("C:\\nmanalyst\\caver3")
            };

            for (File location : locations) {
                if (!location.exists() || !location.isDirectory()) {
                    continue;
                }

                // Handle glob patterns
                if (pattern.contains("*")) {
                    // List directories and check for matches
                    File[] dirs = location.listFiles(File::isDirectory);
                    if (dirs != null) {
                        for (File dir : dirs) {
                            if (matchesPattern(dir.getName(), pattern)) {
                                return dir;
                            }
                        }
                    }
                } else {
                    // Direct match
                    File dir = new File(location, pattern);
                    if (dir.exists() && dir.isDirectory()) {
                        return dir;
                    }
                }
            }
        }

        // Return original as fallback
        return computationDirectory;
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
