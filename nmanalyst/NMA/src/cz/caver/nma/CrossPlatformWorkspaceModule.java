package cz.caver.nma;

import static cz.caver.nma.util.CrossPlatformWorkspaceManager.CAVER_3_DIR;
import com.caversoft.log.Log;
import cz.caver.nma.util.CrossPlatformPathResolver;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import cz.caver.nma.util.DefaultPathConfigurationProvider;
import cz.caver.nma.util.PathConfigurationProvider;
import cz.caver.nma.util.PathDiagnostics;
import cz.caver.nma.util.PathResolver;
import cz.caver.nma.util.PathResolverFactory;
import cz.caver.nma.util.PathResolutionCache;
import cz.caver.workspace.WorkspaceController;

import java.io.File;
import java.util.Optional;
import java.util.prefs.Preferences;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;
import org.openide.util.NbPreferences;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.WindowManager;

/**
 * Module installer for cross-platform workspace functionality. This initializes
 * the necessary components during application startup and provides integration
 * with the NetBeans platform.
 *
 * This module handles the complex task of resolving file paths across different
 * operating systems, which is critical for workspace portability between
 * Windows and macOS environments.
 */
public class CrossPlatformWorkspaceModule extends ModuleInstall {

    private static final Log LOG = new Log(CrossPlatformWorkspaceModule.class);
    private static final String MODULE_VERSION = "1.0.0";
    private static final String PREFS_KEY_CONFIG_VERSION = "crossPlatformWorkspaceConfigVersion";

    /**
     * Called when the module is installed and loaded. Initializes all
     * cross-platform workspace components.
     */
    @Override
    public void restored() {
        try {
            LOG.info("Initializing cross-platform workspace module version " + MODULE_VERSION);

            // Initialize path configuration provider first
            ensurePathConfigProvider();

            // Initialize and register the path resolver
            PathResolver resolver = initializePathResolver();

            // Initialize workspace manager
            CrossPlatformWorkspaceManager manager = initializeWorkspaceManager();

            // Register diagnostic actions and menu items
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                registerMenuItems();

                // Perform first-time setup if needed
                performFirstTimeSetup();

                LOG.info("Cross-platform workspace module initialization complete");
            });

        } catch (Exception e) {
            LOG.error("Error initializing cross-platform workspace components", e);
        }
    }

    /**
     * Called when the module is being closed/uninstalled. Cleans up resources
     * used by the cross-platform workspace components.
     */
    @Override
    public void close() {
        try {
            LOG.info("Closing cross-platform workspace module");

            // Save any pending configurations
            PathConfigurationProvider provider = Lookup.getDefault().lookup(PathConfigurationProvider.class);
            if (provider instanceof DefaultPathConfigurationProvider) {
                ((DefaultPathConfigurationProvider) provider).saveConfiguration();
            }

            // Clean up workspace manager
            CrossPlatformWorkspaceManager manager = CrossPlatformWorkspaceManager.getInstance();
            if (manager != null) {
                LOG.info("Saving diagnostics before shutdown");
                File diagFile = new File(System.getProperty("user.home"),
                        "nmanalyst_path_diagnostics.txt");
                manager.exportDiagnostics(diagFile);
            }

            // Reset path resolver factory for clean state
            PathResolverFactory.reset();

        } catch (Exception e) {
            LOG.error("Error during cross-platform workspace module shutdown", e);
        }

        super.close();
    }

    /**
     * Initializes and ensures the path configuration provider is available.
     */
    private PathConfigurationProvider ensurePathConfigProvider() {
        // Try to get from lookup first
        PathConfigurationProvider provider = Lookup.getDefault().lookup(PathConfigurationProvider.class);

        // Create and register if not found
        if (provider == null) {
            LOG.info("No PathConfigurationProvider found, creating default implementation");
            provider = new DefaultPathConfigurationProvider();

            // We can't directly register to lookup here, but we'll ensure
            // our PathResolverFactory uses this instance
        }

        LOG.info("Using PathConfigurationProvider: " + provider.getClass().getName());
        return provider;
    }

    /**
     * Initializes the path resolver component.
     */
    private PathResolver initializePathResolver() {
        // Initialize through factory to ensure singleton pattern
        PathResolver resolver = PathResolverFactory.getInstance();
        LOG.info("Path resolver initialized: " + resolver.getClass().getName());

        // Add initial platform-specific path mappings
        addDefaultPathMappings();

        return resolver;
    }

    /**
     * Initializes the workspace manager component.
     */
    private CrossPlatformWorkspaceManager initializeWorkspaceManager() {
        CrossPlatformWorkspaceManager manager = CrossPlatformWorkspaceManager.getInstance();

        // Configure the manager with appropriate settings
        // Enable/disable options based on user preferences
        Preferences prefs = NbPreferences.forModule(CrossPlatformWorkspaceModule.class);

        boolean useEmbeddedData = prefs.getBoolean("useEmbeddedData", false);
        boolean interactiveResolution = prefs.getBoolean("interactiveResolution", true);
        boolean autoRecalculation = prefs.getBoolean("autoRecalculation", false);
        boolean collectDiagnostics = prefs.getBoolean("collectDiagnostics", true);

        manager.setUseEmbeddedData(useEmbeddedData);
        manager.setEnableInteractiveResolution(interactiveResolution);
        manager.setEnableAutomaticRecalculation(autoRecalculation);
        manager.setCollectDiagnosticData(collectDiagnostics);

        LOG.info("Cross-platform workspace manager initialized with settings: "
                + "embeddedData=" + useEmbeddedData
                + ", interactiveResolution=" + interactiveResolution
                + ", autoRecalculation=" + autoRecalculation
                + ", diagnostics=" + collectDiagnostics);

        return manager;
    }

    /**
     * Adds default path mappings based on the current operating system.
     */
    private void addDefaultPathMappings() {
        PathConfigurationProvider configProvider = Lookup.getDefault().lookup(PathConfigurationProvider.class);
        if (!(configProvider instanceof DefaultPathConfigurationProvider)) {
            return;
        }

        DefaultPathConfigurationProvider provider = (DefaultPathConfigurationProvider) configProvider;

        boolean isWindows = System.getProperty("os.name").toLowerCase().startsWith("windows");
        String username = System.getProperty("user.name");

        // Add standard mappings based on platform
        if (isWindows) {
            // Windows to macOS mappings
            provider.addWindowsToMacOSMapping(
                    "C:\\Users\\" + username + "\\nmanalyst",
                    "/Users/" + username + "/nmanalyst");

            provider.addWindowsToMacOSMapping(
                    "C:\\nmanalyst",
                    "/Users/" + username + "/nmanalyst");

            // Add CAVER directory mapping if available
            String caverHome = getCaverHomeDirectory();
            if (caverHome != null && !caverHome.isEmpty()) {
                provider.addWindowsToMacOSMapping(
                        caverHome,
                        "/Users/" + username + "/nmanalyst/caver3");
            }
        } else {
            // macOS to Windows mappings
            provider.addMacOSToWindowsMapping(
                    "/Users/" + username + "/nmanalyst",
                    "C:\\Users\\<windows_username>\\nmanalyst");

            provider.addMacOSToWindowsMapping(
                    "/Users/" + username + "/Documents/nmanalyst",
                    "C:\\nmanalyst");

            // Add CAVER directory mapping if available
            String caverHome = getCaverHomeDirectory();
            if (caverHome != null && !caverHome.isEmpty()) {
                provider.addMacOSToWindowsMapping(
                        caverHome,
                        "C:\\Users\\<windows_username>\\nmanalyst\\caver3");
            }
        }

        // Add standard data directories
        addStandardDirectories(provider);
    }

    /**
     * Adds standard directories to the configuration provider.
     */
    private void addStandardDirectories(DefaultPathConfigurationProvider provider) {
        // Add user home directory
        provider.addCustomBaseDirectory(new File(System.getProperty("user.home")));

        // Add nmanalyst directory in user home
        File nmanalystDir = new File(System.getProperty("user.home"), "nmanalyst");
        if (nmanalystDir.exists() || nmanalystDir.mkdirs()) {
            provider.addCustomBaseDirectory(nmanalystDir);
        }

        // Add application-specific directories
        boolean isWindows = System.getProperty("os.name").toLowerCase().startsWith("windows");
        if (isWindows) {
            // Windows-specific directories
            File cDriveDir = new File("C:\\nmanalyst");
            if (cDriveDir.exists() || cDriveDir.mkdirs()) {
                provider.addCustomBaseDirectory(cDriveDir);
            }
        } else {
            // macOS-specific directories
            File documentsDir = new File(System.getProperty("user.home"), "Documents/nmanalyst");
            if (documentsDir.exists() || documentsDir.mkdirs()) {
                provider.addCustomBaseDirectory(documentsDir);
            }
        }

        // Add CAVER directory if available
        String caverHome = getCaverHomeDirectory();
        if (caverHome != null && !caverHome.isEmpty()) {
            File caverDir = new File(caverHome);
            if (caverDir.exists()) {
                provider.addCustomBaseDirectory(caverDir);
            }
        }
    }

    /**
     * Gets the CAVER home directory from preferences.
     */
    private String getCaverHomeDirectory() {
        try {
            Preferences prefs = NbPreferences.forModule(CrossPlatformWorkspaceModule.class);
            return prefs.get("CAVER_HOME_DIR", null);
        } catch (Exception e) {
            LOG.warn("Error getting CAVER home directory: " + e.getMessage());
            return null;
        }
    }

    /**
     * Performs first-time setup tasks if needed.
     */
    private void performFirstTimeSetup() {
        Preferences prefs = NbPreferences.forModule(CrossPlatformWorkspaceModule.class);
        String currentVersion = prefs.get(PREFS_KEY_CONFIG_VERSION, null);

        if (currentVersion == null || !currentVersion.equals(MODULE_VERSION)) {
            LOG.info("Performing first-time setup for cross-platform workspace module");

            // Create recovery directories
            createRecoveryDirectories();

            // Create configuration directories
            File configDir = new File(System.getProperty("user.home"), "nmanalyst_config");
            if (!configDir.exists()) {
                configDir.mkdirs();
            }

            // Show first-time setup dialog if appropriate
            boolean isNewInstall = (currentVersion == null);
            if (isNewInstall) {
                WindowManager.getDefault().invokeWhenUIReady(() -> {
                    showFirstTimeSetupDialog();
                });
            }

            // Save version to preferences
            prefs.put(PREFS_KEY_CONFIG_VERSION, MODULE_VERSION);
        }
    }

    /**
     * Creates recovery directories for workspace data.
     */
    private void createRecoveryDirectories() {
        File recoveryDir = new File(System.getProperty("user.home"), "nmanalyst_recovery");
        if (!recoveryDir.exists()) {
            recoveryDir.mkdirs();
        }

        // Create readme file
        File readmeFile = new File(recoveryDir, "README.txt");
        if (!readmeFile.exists()) {
            try (java.io.PrintWriter writer = new java.io.PrintWriter(readmeFile)) {
                writer.println("NMAnalyst Workspace Recovery Directory");
                writer.println("=====================================");
                writer.println();
                writer.println("This directory is used by NMAnalyst for workspace recovery.");
                writer.println("Do not delete or modify the files in this directory unless instructed to.");
                writer.println();
                writer.println("To recover data for a specific structure, create a subdirectory with");
                writer.println("the structure name and place the following files in it:");
                writer.println("  structure_name_nma.dat - Normal modes data");
                writer.println("  structure_name_corr.dat - Correlation data");
                writer.println();
                writer.println("After placing these files, restart NMAnalyst and reload the workspace.");
            } catch (Exception e) {
                LOG.error("Error creating recovery directory readme: " + e.getMessage());
            }
        }
    }

    /**
     * Shows the first-time setup dialog.
     */
    private void showFirstTimeSetupDialog() {
        // The actual dialog would be implemented in a separate UI class
        // Here we're just logging that it would be shown
        LOG.info("First-time setup dialog would be shown here");

        // In a real implementation, this would use something like:
        // PathMappingConfigurationPanel.showFirstTimeSetupDialog();
    }

    /**
     * Registers menu items for cross-platform workspace functionality.
     */
    private void registerMenuItems() {
        try {
            // This would typically integrate with the NetBeans menu system
            // For this implementation, we're just logging the intent
            LOG.info("Registering menu items for cross-platform workspace functionality");

            // In a real implementation, this would use the NetBeans Actions API
            // to register menu items in the Tools menu
        } catch (Exception e) {
            LOG.error("Error registering menu items: " + e.getMessage());
        }
    }

    /**
     * Service provider for PathConfigurationProvider. This class extends the
     * default implementation and provides access to platform-specific path
     * configurations.
     */
    @ServiceProvider(service = PathConfigurationProvider.class)
    public static class PathConfigProviderImpl extends DefaultPathConfigurationProvider {

        public PathConfigProviderImpl() {
            super();
            LOG.info("Initializing PathConfigProviderImpl");

            // Add CAVER home directory if available
            String caverHome = getCaverHomeFromPreferences();
            if (caverHome != null && !caverHome.isEmpty()) {
                File caverDir = new File(caverHome);
                if (caverDir.exists()) {
                    addCustomBaseDirectory(caverDir);
                }
            }
        }

        /**
         * Gets the CAVER home directory from preferences.
         */
        private String getCaverHomeFromPreferences() {
            try {
                Preferences prefs = NbPreferences.forModule(CrossPlatformWorkspaceModule.class);
                return prefs.get("CAVER_HOME_DIR", null);
            } catch (Exception e) {
                LOG.warn("Error getting CAVER home directory: " + e.getMessage());
                return null;
            }
        }
    }

    /**
     * Service provider for PathResolver. This class implements cross-platform
     * path resolution with caching, fallback mechanisms, and diagnostic
     * features.
     */
    @ServiceProvider(service = PathResolver.class)
    public static class PathResolverImpl extends CrossPlatformPathResolver {

        private final PathResolutionCache cache = new PathResolutionCache();

        public PathResolverImpl() {
            super(Lookup.getDefault().lookup(PathConfigurationProvider.class));
            LOG.info("Initializing PathResolverImpl");
        }

        @Override
        public java.util.Optional<File> resolveFilePath(File originalPath, String relativePath,
                String fileType, String structureName) {

            // Check cache first for performance
            if (originalPath != null) {
                java.util.Optional<java.util.Optional<File>> cachedResult
                        = cache.getCachedFilePath(originalPath.getAbsolutePath(), fileType, structureName);

                if (cachedResult.isPresent()) {
                    LOG.info("Using cached path resolution for: " + originalPath);
                    return cachedResult.get();
                }
            }

            // Use super implementation for actual resolution
            java.util.Optional<File> result
                    = super.resolveFilePath(originalPath, relativePath, fileType, structureName);

            // If not found, try the current workspace timestamp
            String timestamp = CrossPlatformWorkspaceManager.getInstance().getCurrentWorkspaceTimestamp();
            if (timestamp != null) {
                File caver3Dir = new File(Lookup.getDefault().lookup(WorkspaceController.class).getCaverHomeFolder(), CAVER_3_DIR);
                File timestampedDir = new File(caver3Dir, structureName + "_" + timestamp);
                File dataFile = new File(timestampedDir, structureName + "_" + fileType + ".dat");

                if (dataFile.exists() && dataFile.isFile() && dataFile.length() > 0) {
                    LOG.info("PathResolver found file using timestamp: " + dataFile.getAbsolutePath());
                    return Optional.of(dataFile);
                }
            }

            // Also check temp directory as fallback
            WorkspaceController controller = Lookup.getDefault().lookup(WorkspaceController.class);
            if (controller != null) {
                File tempDir = controller.getTempFolder();
                if (tempDir != null && tempDir.exists()) {
                    File dataDir = new File(tempDir, "data");
                    if (dataDir.exists() && dataDir.isDirectory()) {
                        File structureDir = new File(dataDir, structureName);
                        if (structureDir.exists() && structureDir.isDirectory()) {
                            File dataFile = new File(structureDir, structureName + "_" + fileType + ".dat");
                            if (dataFile.exists() && dataFile.isFile() && dataFile.length() > 0) {
                                LOG.info("PathResolver found file in temp directory: " + dataFile.getAbsolutePath());
                                return Optional.of(dataFile);
                            }
                        }
                    }
                }
            }

            // Record resolution attempt for diagnostics
            if (result.isPresent()) {
                PathDiagnostics.recordAttempt(
                        originalPath != null ? originalPath.getAbsolutePath() : "null",
                        result, true, structureName,
                        "CrossPlatformPathResolver"
                );
            } else {
                PathDiagnostics.recordAttempt(
                        originalPath != null ? originalPath.getAbsolutePath() : "null",
                        result, false, structureName,
                        "CrossPlatformPathResolver"
                );
            }

            // Cache the result
            if (originalPath != null) {
                cache.cacheFilePath(originalPath.getAbsolutePath(), fileType, structureName, result);
            }

            return result;
        }

        @Override
        public java.util.Optional<File> resolveComputationDirectory(File originalDirectory,
                String relativePath, String structureName) {

            // Check cache first for performance
            if (originalDirectory != null) {
                java.util.Optional<java.util.Optional<File>> cachedResult
                        = cache.getCachedDirectory(originalDirectory.getAbsolutePath(), structureName);

                if (cachedResult.isPresent()) {
                    LOG.info("Using cached directory resolution for: " + originalDirectory);
                    return cachedResult.get();
                }
            }

            // Use super implementation for actual resolution
            java.util.Optional<File> result
                    = super.resolveComputationDirectory(originalDirectory, relativePath, structureName);

            // Record resolution attempt for diagnostics
            if (result.isPresent()) {
                PathDiagnostics.recordAttempt(
                        originalDirectory != null ? originalDirectory.getAbsolutePath() : "null",
                        result, true, structureName,
                        "CrossPlatformPathResolver.resolveComputationDirectory"
                );
            } else {
                PathDiagnostics.recordAttempt(
                        originalDirectory != null ? originalDirectory.getAbsolutePath() : "null",
                        result, false, structureName,
                        "CrossPlatformPathResolver.resolveComputationDirectory"
                );
            }

            // Cache the result
            if (originalDirectory != null) {
                cache.cacheDirectory(originalDirectory.getAbsolutePath(), structureName, result);
            }

            return result;
        }
    }
}
