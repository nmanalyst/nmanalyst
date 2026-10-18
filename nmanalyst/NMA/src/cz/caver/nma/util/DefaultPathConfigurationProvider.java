package cz.caver.nma.util;

import com.caversoft.log.Log;
import cz.caver.gui.functions.Functions;
import org.openide.util.lookup.ServiceProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.prefs.Preferences;

/**
 * Default implementation of PathConfigurationProvider. This implementation
 * loads path mappings from a properties file and provides standard directories
 * based on the current operating system.
 */
@ServiceProvider(service = PathConfigurationProvider.class)
public class DefaultPathConfigurationProvider implements PathConfigurationProvider {

    private static final Log LOG = new Log(Functions.class);
    private static final String CONFIG_FILENAME = "nmanalyst_path_mappings.properties";
    private static final String WINDOWS_TO_MACOS_PREFIX = "windows_to_macos.";
    private static final String MACOS_TO_WINDOWS_PREFIX = "macos_to_windows.";
    private static final String BASE_DIR_PREFIX = "base_dir.";

    private final Map<String, String> windowsToMacOSMappings = new HashMap<>();
    private final Map<String, String> macOSToWindowsMappings = new HashMap<>();
    private final List<File> customBaseDirectories = new ArrayList<>();

    public DefaultPathConfigurationProvider() {
        loadConfiguration();
    }

    @Override
    public List<File> getStandardBaseDirectories() {
        List<File> baseDirs = new ArrayList<>(customBaseDirectories);

        // Add application data directory
        baseDirs.add(getApplicationDataDirectory());

        // Add user home directory
        baseDirs.add(getUserHomeDirectory());

        // Add platform-specific standard directories
        if (isWindowsOS()) {
            // Windows standard directories
            baseDirs.add(new File(System.getProperty("user.home") + "\\nmanalyst"));
            baseDirs.add(new File("C:\\nmanalyst"));

            // Get CAVER home from preferences if available
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                baseDirs.add(new File(caverHome));
            }
        } else {
            // macOS standard directories
            baseDirs.add(new File(System.getProperty("user.home") + "/nmanalyst"));
            baseDirs.add(new File(System.getProperty("user.home") + "/Documents/nmanalyst"));

            // Get CAVER home from preferences if available
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                baseDirs.add(new File(caverHome));
            }
        }

        return baseDirs;
    }

    @Override
    public List<String> getMacOSRootDirectories() {
        List<String> rootDirs = new ArrayList<>();

        // Add mappings from configuration
        for (Map.Entry<String, String> entry : windowsToMacOSMappings.entrySet()) {
            // Extract just the root part
            String macOSRoot = entry.getValue();
            if (macOSRoot.contains("/")) {
                macOSRoot = macOSRoot.substring(0, macOSRoot.indexOf('/', 1));
                if (!rootDirs.contains(macOSRoot)) {
                    rootDirs.add(macOSRoot);
                }
            }
        }

        // Add standard macOS roots if not already present
        String userHome = System.getProperty("user.home");
        if (!rootDirs.contains(userHome)) {
            rootDirs.add(userHome);
        }

        // Add CAVER home if available
        String caverHome = getCaverHomeFromPreferences();
        if (caverHome != null && !caverHome.isEmpty() && !rootDirs.contains(caverHome)) {
            rootDirs.add(caverHome);
        }

        return rootDirs;
    }

    @Override
    public List<String> getWindowsRootDirectories() {
        List<String> rootDirs = new ArrayList<>();

        // Add mappings from configuration
        for (Map.Entry<String, String> entry : macOSToWindowsMappings.entrySet()) {
            // Extract just the root part (e.g., "C:\")
            String windowsRoot = entry.getValue();
            if (windowsRoot.contains("\\")) {
                int endIndex = windowsRoot.indexOf('\\', 3);
                if (endIndex > 0) {
                    windowsRoot = windowsRoot.substring(0, endIndex);
                }
                if (!rootDirs.contains(windowsRoot)) {
                    rootDirs.add(windowsRoot);
                }
            }
        }

        // Add standard Windows roots if not already present
        String userHome = "C:\\Users\\" + System.getProperty("user.name");
        if (!rootDirs.contains(userHome)) {
            rootDirs.add(userHome);
        }
        if (!rootDirs.contains("C:\\nmanalyst")) {
            rootDirs.add("C:\\nmanalyst");
        }

        // Add CAVER home if available
        String caverHome = getCaverHomeFromPreferences();
        if (caverHome != null && !caverHome.isEmpty() && !rootDirs.contains(caverHome)) {
            rootDirs.add(caverHome);
        }

        return rootDirs;
    }

    @Override
    public String mapWindowsPathToMacOS(String windowsPath) {
        if (windowsPath == null || windowsPath.isEmpty()) {
            return null;
        }

        // Check for direct mappings first
        if (windowsToMacOSMappings.containsKey(windowsPath)) {
            return windowsToMacOSMappings.get(windowsPath);
        }

        // Check for prefix mappings
        for (Map.Entry<String, String> entry : windowsToMacOSMappings.entrySet()) {
            String windowsPrefix = entry.getKey();
            String macOSPrefix = entry.getValue();

            if (windowsPath.startsWith(windowsPrefix)) {
                String relativePath = windowsPath.substring(windowsPrefix.length());
                // Convert backslashes to forward slashes
                relativePath = relativePath.replace('\\', '/');
                return macOSPrefix + relativePath;
            }
        }

        // Special handling for caver3 directory
        if (windowsPath.contains("\\caver3\\")) {
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                int caver3Index = windowsPath.indexOf("\\caver3\\");
                String relativePath = windowsPath.substring(caver3Index).replace('\\', '/');
                return caverHome + relativePath;
            }
        }

        return null;
    }

    @Override
    public String mapMacOSPathToWindows(String macOSPath) {
        if (macOSPath == null || macOSPath.isEmpty()) {
            return null;
        }

        // Check for direct mappings first
        if (macOSToWindowsMappings.containsKey(macOSPath)) {
            return macOSToWindowsMappings.get(macOSPath);
        }

        // Check for prefix mappings
        for (Map.Entry<String, String> entry : macOSToWindowsMappings.entrySet()) {
            String macOSPrefix = entry.getKey();
            String windowsPrefix = entry.getValue();

            if (macOSPath.startsWith(macOSPrefix)) {
                String relativePath = macOSPath.substring(macOSPrefix.length());
                // Convert forward slashes to backslashes
                relativePath = relativePath.replace('/', '\\');
                return windowsPrefix + relativePath;
            }
        }

        // Special handling for caver3 directory
        if (macOSPath.contains("/caver3/")) {
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                int caver3Index = macOSPath.indexOf("/caver3/");
                String relativePath = macOSPath.substring(caver3Index).replace('/', '\\');
                return caverHome + relativePath;
            }
        }

        return null;
    }

    @Override
    public File getApplicationDataDirectory() {
        if (isWindowsOS()) {
            return new File(System.getProperty("user.home") + "\\AppData\\Local\\nmanalyst");
        } else {
            return new File(System.getProperty("user.home") + "/Library/Application Support/nmanalyst");
        }
    }

    @Override
    public File getUserHomeDirectory() {
        return new File(System.getProperty("user.home"));
    }

    /**
     * Loads path configuration from properties file.
     */
    private void loadConfiguration() {
        // First try to load from user's home directory
        File configFile = new File(getUserHomeDirectory(), CONFIG_FILENAME);

        // If not found, try application data directory
        if (!configFile.exists()) {
            configFile = new File(getApplicationDataDirectory(), CONFIG_FILENAME);
        }

        if (!configFile.exists()) {
            // Create default configuration if it doesn't exist
            createDefaultConfiguration(configFile);
        }

        if (configFile.exists()) {
            Properties props = new Properties();
            try (FileInputStream fis = new FileInputStream(configFile)) {
                props.load(fis);

                // Load Windows to macOS mappings
                for (String propertyName : props.stringPropertyNames()) {
                    if (propertyName.startsWith(WINDOWS_TO_MACOS_PREFIX)) {
                        String windowsPath = propertyName.substring(WINDOWS_TO_MACOS_PREFIX.length());
                        String macOSPath = props.getProperty(propertyName);
                        windowsToMacOSMappings.put(windowsPath, macOSPath);
                    } else if (propertyName.startsWith(MACOS_TO_WINDOWS_PREFIX)) {
                        String macOSPath = propertyName.substring(MACOS_TO_WINDOWS_PREFIX.length());
                        String windowsPath = props.getProperty(propertyName);
                        macOSToWindowsMappings.put(macOSPath, windowsPath);
                    } else if (propertyName.startsWith(BASE_DIR_PREFIX)) {
                        String baseDirPath = props.getProperty(propertyName);
                        File baseDir = new File(baseDirPath);
                        // a base folder outside NMAnalyst's own places (NMAnalystPlaces) is kept as the settings give it,
                        // so a later save writes it back, but not looked at here
                        if (!NMAnalystPlaces.contains(baseDir) || (baseDir.exists() && baseDir.isDirectory())) {
                            customBaseDirectories.add(baseDir);
                        }
                    }
                }

                LOG.info("Loaded path configuration from " + configFile.getAbsolutePath());
            } catch (IOException e) {
                LOG.warn("Error loading path configuration: " + e.getMessage());
            }
        }
    }

    /**
     * Creates a default configuration file with sensible defaults.
     */
    private void createDefaultConfiguration(File configFile) {
        Properties props = new Properties();

        // Create parent directories if they don't exist
        File parentDir = configFile.getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }

        // Add some sensible default mappings
        if (isWindowsOS()) {
            // Windows defaults for Windows to macOS mappings
            props.setProperty(WINDOWS_TO_MACOS_PREFIX + "C:\\Users\\" + System.getProperty("user.name") + "\\nmanalyst",
                    "/Users/" + System.getProperty("user.name") + "/nmanalyst");
            props.setProperty(WINDOWS_TO_MACOS_PREFIX + "C:\\nmanalyst",
                    "/Users/" + System.getProperty("user.name") + "/nmanalyst");

            // Get CAVER home from preferences if available
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                props.setProperty(WINDOWS_TO_MACOS_PREFIX + caverHome,
                        "/Users/" + System.getProperty("user.name") + "/nmanalyst/caver3");
            }

            // Add standard base directories
            props.setProperty(BASE_DIR_PREFIX + "windows.1", System.getProperty("user.home") + "\\nmanalyst");
            props.setProperty(BASE_DIR_PREFIX + "windows.2", "C:\\nmanalyst");
        } else {
            // macOS defaults for macOS to Windows mappings
            props.setProperty(MACOS_TO_WINDOWS_PREFIX + System.getProperty("user.home") + "/nmanalyst",
                    "C:\\Users\\<windows_username>\\nmanalyst");
            props.setProperty(MACOS_TO_WINDOWS_PREFIX + System.getProperty("user.home") + "/Documents/nmanalyst",
                    "C:\\nmanalyst");

            // Get CAVER home from preferences if available
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                props.setProperty(MACOS_TO_WINDOWS_PREFIX + caverHome,
                        "C:\\Users\\<windows_username>\\nmanalyst\\caver3");
            }

            // Add standard base directories
            props.setProperty(BASE_DIR_PREFIX + "macos.1", System.getProperty("user.home") + "/nmanalyst");
            props.setProperty(BASE_DIR_PREFIX + "macos.2", System.getProperty("user.home") + "/Documents/nmanalyst");
        }

        try (FileOutputStream fos = new FileOutputStream(configFile)) {
            props.store(fos, "NMAnalyst Path Mappings Configuration\n"
                    + "This file contains path mappings between Windows and macOS for cross-platform workspace loading.\n"
                    + "You can add custom mappings for specific directories by adding new entries with appropriate prefixes.");
            LOG.info("Created default path configuration at " + configFile.getAbsolutePath());
        } catch (IOException e) {
            LOG.warn("Error creating default path configuration: " + e.getMessage());
        }
    }

    /**
     * Gets the CAVER home directory from preferences.
     */
    private String getCaverHomeFromPreferences() {
        try {
            Preferences prefs = Preferences.userNodeForPackage(DefaultPathConfigurationProvider.class);
            return prefs.get("CAVER_HOME_DIR", null);
        } catch (Exception e) {
            LOG.warn("Error getting CAVER home from preferences: " + e.getMessage());
            return null;
        }
    }

    /**
     * Checks if the current operating system is Windows.
     */
    private boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().startsWith("windows");
    }

    /**
     * Saves path configuration to properties file.
     */
    public void saveConfiguration() {
        File configFile = new File(getUserHomeDirectory(), CONFIG_FILENAME);

        Properties props = new Properties();

        // Save Windows to macOS mappings
        for (Map.Entry<String, String> entry : windowsToMacOSMappings.entrySet()) {
            props.setProperty(WINDOWS_TO_MACOS_PREFIX + entry.getKey(), entry.getValue());
        }

        // Save macOS to Windows mappings
        for (Map.Entry<String, String> entry : macOSToWindowsMappings.entrySet()) {
            props.setProperty(MACOS_TO_WINDOWS_PREFIX + entry.getKey(), entry.getValue());
        }

        // Save custom base directories
        int index = 1;
        for (File baseDir : customBaseDirectories) {
            props.setProperty(BASE_DIR_PREFIX + (isWindowsOS() ? "windows." : "macos.") + index++,
                    baseDir.getAbsolutePath());
        }

        try (FileOutputStream fos = new FileOutputStream(configFile)) {
            props.store(fos, "NMAnalyst Path Mappings Configuration");
            LOG.info("Saved path configuration to " + configFile.getAbsolutePath());
        } catch (IOException e) {
            LOG.warn("Error saving path configuration: " + e.getMessage());
        }
    }

    /**
     * Adds a custom base directory.
     */
    public void addCustomBaseDirectory(File directory) {
        if (directory != null && directory.exists() && directory.isDirectory()
                && !customBaseDirectories.contains(directory)) {
            customBaseDirectories.add(directory);
            saveConfiguration();
        }
    }

    /**
     * Adds a Windows to macOS path mapping.
     */
    public void addWindowsToMacOSMapping(String windowsPath, String macOSPath) {
        if (windowsPath != null && !windowsPath.isEmpty()
                && macOSPath != null && !macOSPath.isEmpty()) {
            windowsToMacOSMappings.put(windowsPath, macOSPath);
            saveConfiguration();
        }
    }

    /**
     * Adds a macOS to Windows path mapping.
     */
    public void addMacOSToWindowsMapping(String macOSPath, String windowsPath) {
        if (macOSPath != null && !macOSPath.isEmpty()
                && windowsPath != null && !windowsPath.isEmpty()) {
            macOSToWindowsMappings.put(macOSPath, windowsPath);
            saveConfiguration();
        }
    }
}
