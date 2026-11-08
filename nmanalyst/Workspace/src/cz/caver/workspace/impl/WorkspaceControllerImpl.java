package cz.caver.workspace.impl;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.core.utilities.file.ZipUtils;
import com.caversoft.log.Log;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.annotations.XStreamAlias;
import com.thoughtworks.xstream.converters.reflection.FieldDictionary;
import com.thoughtworks.xstream.converters.reflection.PureJavaReflectionProvider;
import com.thoughtworks.xstream.converters.reflection.ReflectionProvider;
import com.thoughtworks.xstream.io.binary.BinaryStreamDriver;
import com.thoughtworks.xstream.io.xml.DomDriver;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.ExtraDataSourceRegistry;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.WorkspaceStateListener;
import cz.caver.workspace.WorkspaceUtils;
import cz.caver.workspace.impl.MigrationInfo.Migration;
import cz.caver.workspace.impl.dependency.CircularDependencyException;
import cz.caver.workspace.impl.dependency.DependencyResolver;
import cz.caver.workspace.impl.gui.SaveWorkspaceAction;
import cz.caver.workspace.impl.gui.SaveWorkspaceQuestionDialog;
import cz.caver.workspace.impl.meta.FieldMeta;
import cz.caver.workspace.impl.meta.MemberMeta;
import cz.caver.workspace.impl.meta.MembersMeta;
import cz.caver.workspace.impl.meta.TypeKind;
import cz.caver.workspace.impl.meta.TypeMeta;
import cz.caver.workspace.impl.meta.WorkspaceMeta;
import cz.caver.workspace.impl.migration.LazyReferenceByIdMarshallingStrategy;
import cz.caver.workspace.impl.migration.PersistentFieldKeySorter;
import cz.caver.workspace.impl.migration.VersioningEnumConverter;
import cz.caver.workspace.impl.migration.VersioningObjectConverter;
import cz.caver.workspace.impl.migration.XStreamMigrator;
import cz.caver.workspace.migration.MigrationConstants;
import cz.caver.workspace.migration.MigrationException;
import cz.caver.workspace.xml.DeadTypeNode;
import cz.caver.workspace.xml.MemberNode;
import cz.caver.workspace.xml.MigrationNode;
import cz.caver.workspace.xml.SchemaMigrationNode;
import cz.caver.workspace.xml.TypeMigrationNode;
import cz.caver.workspace.xml.TypeNode;
import cz.caver.workspace.xml.WorkspaceRoot;
import cz.visitlab.core.collections.TwoKeyMap;
import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.xml.bind.DataBindingException;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.transform.stream.StreamSource;
import org.apache.commons.io.FileUtils;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.UserCancelException;
import org.openide.util.lookup.ServiceProvider;
import org.openide.util.lookup.ServiceProviders;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Workspace controller implementation.
 *
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Adam Jurčík <author06@nmanalyst.invalid>
 */
@ServiceProviders({
    @ServiceProvider(service = WorkspaceController.class),
    @ServiceProvider(service = WorkspaceControllerImpl.class)
})
public class WorkspaceControllerImpl implements WorkspaceController {

    public static final String STATE_FILE_NAME = "state";
    public static final String STATE_META_FILE_NAME = "state-meta";
    public static final String DATA_ZIP_NAME = "data";
    public static final String EXTRA_ZIP_NAME = "extra";

    private static final String TEMPORARY_DIR_PREFIX = "caver-analyst-";
    private static final String CAVER_3_DIR = "caver3"; // TODO include from CAVER API
    /** The time suffixes, '_' and 14 digits, that workspace loads give the folders they extract. */
    private static final Pattern LOAD_TIME_SUFFIXES = Pattern.compile("(_\\d{14})+$");
    /** The longest name of an extracted folder, its suffix included (the usual file system limit). */
    static final int MAX_DATA_FOLDER_NAME = 255;

    // Cache for PDB file paths to avoid redundant searches
    private static final Map<String, File> pdbFileCache = new ConcurrentHashMap<>();

    /**
     * Classes of workspace objects.
     */
    private Date timestamp;
    private Set<UUID> deadTypes = new HashSet<>();
    private TwoKeyMap<UUID, Class<?>, TypeInfo> types = new TwoKeyMap<>();
    private List<MigrationInfo> migrations = new ArrayList<>();
    /**
     * Members whose dependencies were resolved (sorted).
     */
    private List<MemberInfo> members = new ArrayList<>();
    /**
     * Listeners.
     */
    private List<WorkspaceListener> workspaceListeners = new CopyOnWriteArrayList<>();
    private List<WorkspaceStateListener> stateListeners = new CopyOnWriteArrayList<>();
    private List<WorkspaceDataListener> dataListeners = new CopyOnWriteArrayList<>();
    /**
     * Logger.
     */
    private static Log log = new Log(WorkspaceControllerImpl.class.getName());
    /**
     * Configuration.
     */
    private static final Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    /**
     * Temporary directory used by save or load operation.
     */
    private File workspaceTempDir;
    /**
     * Flag used to determine whether saving workspace was done, so checking in
     * closing() is not necessary.
     */
    private boolean saved = false;
    /**
     * The structures the last load could not restore (their files were neither found nor given).
     */
    private volatile List<String> lastLoadNotRestored = new ArrayList<>();
    private boolean includeInput;
    private boolean saveInProgress;
    /** Whether the last save ended because the user cancelled it. */
    private volatile boolean lastSaveCancelled = false;
    /**
     * Flag used to determine whether one or more loaded structures have been
     * internally modified and thus inclusion of input files must be forced.
     */
    private boolean structuresModified;
    /**
     * Request processor.
     */
    private RequestProcessor rp = new RequestProcessor("CA-Workspace", 1, true);
    private RequestProcessor.Task task = null;
    /**
     * Counted down when initWorkspace has registered the workspace's types, migrations and members. A load asked at
     * start-up (the command line's --workspace) waits for it; File, Load Workspace, a console load and Save before it
     * are refused with a message, the screen thread never held.
     */
    private volatile CountDownLatch registration = new CountDownLatch(1);
    /** A start-up registration that threw, kept: every later load and save is refused, with a message that says so. */
    private volatile Throwable registrationFailure;
    /** Set while a workspace load runs: a load or save asked meanwhile is refused at once, with a message. */
    private final java.util.concurrent.atomic.AtomicBoolean loading = new java.util.concurrent.atomic.AtomicBoolean();
    /** Whether the last load asked was refused (its message given): the load task adds no second one. */
    private volatile boolean lastLoadRefused;
    /** How long a load asked at start-up waits for the registration. */
    private static final long REGISTRATION_WAIT_MINUTES = 5;

    @Override
    public boolean structuresModified() {
        return structuresModified;
    }

    @Override
    public void setStructuresModified(boolean structuresModified) {
        this.structuresModified = structuresModified;
    }

    @Override
    public void addWorkspaceListener(WorkspaceListener listener) {
        if (!workspaceListeners.contains(listener)) {
            workspaceListeners.add(listener);
        }
    }

    @Override
    public void removeWorkspaceListener(WorkspaceListener listener) {
        workspaceListeners.remove(listener);
    }

    @Override
    public void addWorkspaceDataListener(WorkspaceDataListener listener) {
        if (!dataListeners.contains(listener)) {
            dataListeners.add(listener);
        }
    }

    @Override
    public void removeWorkspaceDataListener(WorkspaceDataListener listener) {
        dataListeners.remove(listener);
    }

    @Override
    public void addWorkspaceStateListener(WorkspaceStateListener listener) {
        if (!stateListeners.contains(listener)) {
            stateListeners.add(listener);
        }
    }

    @Override
    public void removeWorkspaceStateListener(WorkspaceStateListener listener) {
        stateListeners.remove(listener);
    }

    // TODO: remove parameter versioned
    public boolean save(File file, boolean includeInput, boolean versioned) {
        if (refusedByRegistration("Saving workspace to file " + file.getPath(), false)
                || refusedWhileLoading("Saving workspace to file " + file.getPath())) {
            // before the start-up registration ends, after it failed, or while a load runs: refused, nothing written
            // or marked saved; the refusal is its own message: the save action adds none
            lastSaveCancelled = true;
            return false;
        }
        this.includeInput = includeInput;
        workspaceTempDir = null;
        lastSaveCancelled = false;
        try {
            // Create temp directory
            workspaceTempDir = Files.createTempDirectory(TEMPORARY_DIR_PREFIX).toFile();
            workspaceTempDir.mkdirs();
            // Set paths
            File stateFile = new File(workspaceTempDir, STATE_FILE_NAME);
            File stateMetaFile = new File(workspaceTempDir, STATE_META_FILE_NAME);
            File dataZip = new File(workspaceTempDir, DATA_ZIP_NAME);
            File extraZip = new File(workspaceTempDir, EXTRA_ZIP_NAME);
            // Catch exceptions also from save started listeners
            fireSaveStarted();
            // Save workspace state
            Map<String, Object> state = saveState(versioned);
            // Write state
            writeState(stateFile, state, versioned);
            // Write state metadata
            writeStateMetadata(stateMetaFile, versioned);
            // Save source data (e.g. structure PDB's)
            saveInputData(includeInput, extraZip);
            // Generate complete zip file
            Set<File> filesToZip = FileUtilities.existingInFiles(stateMetaFile, dataZip, extraZip);
            filesToZip.add(stateFile);
            ZipUtils.zipFiles(file, workspaceTempDir, filesToZip);
            // Save successful
            log.info("Workspace successfully saved to " + file);
            return true;
        } catch (UserCancelException ex) {
            // the user cancelled the save in a member's question: nothing was written to the file
            log.info("Saving of workspace to file " + file + " was cancelled: " + ex.getMessage());
            lastSaveCancelled = true;
            return false;
        } catch (Exception ex) {
            reportException(ex);
            return false;
        } finally {
            // Delete temp folder and fire save finished event
            if (workspaceTempDir != null) {
                FileUtilities.delete(workspaceTempDir, true);
                workspaceTempDir = null;
            }
            fireSaveFinished();
        }
    }

    private Map<String, Object> saveState(boolean versioned) throws Exception {
        Map<String, Object> state = new HashMap<>();
        // Save context
        SaveContext context = new SaveContext();
        // Save state of workspace members
        log.debug("Saving modules: ");
        for (WorkspaceListener member : workspaceListeners) {
            printListener(member);
            String memberId;
            // TODO: members and non-members
            if (member instanceof MemberWorkspaceListener) {
                MemberWorkspaceListener mwl = (MemberWorkspaceListener) member;
                if (versioned) {
                    memberId = mwl.getUUID().toString();
                } else {
                    memberId = mwl.getDeprecatedMemberId();
                }
            } else {
                memberId = member.getClass().toString();
            }
            Object memberState = member.save(context);
            state.put(memberId, memberState);
        }
        return state;
    }

    /**
     * Checks if a filename matches the trajectory placeholder pattern.
     */
    public static boolean isTrajectoryPlaceholderFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return false;
        }

        // Robust pattern matching for trajectory files:
        // - Format 1: name.pdb-X.Y (negative amplitude)
        // - Format 2: name.pdbX.Y (positive amplitude)
        // - Format 3: name.pdb-X.Y_2_Z.W (second half of oscillation)
        Pattern pattern = Pattern.compile("(.+\\.pdb)(-|_2_|\\+)?([+-]?\\d+\\.\\d+).*");
        return pattern.matcher(filename).matches();
    }

    /**
     * Check if the current OS is Windows.
     */
    private boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().startsWith("windows");
    }

    /**
     * Optimized method to get standard search directories with import
     * directories prioritized.
     */
    private List<File> getStandardSearchDirectories() {
        List<File> dirs = new ArrayList<>();

        String caverHomeStr = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            // Add import directory with highest priority since it's the most likely location
            File importDir = new File(caverHomeStr, "import");
            if (importDir.exists()) {
                dirs.add(importDir);

                // Also add recent dated subdirectories of import (common pattern from logs)
                File[] importSubdirs = importDir.listFiles(file
                        -> file.isDirectory() && file.getName().matches("\\d{14}"));
                if (importSubdirs != null) {
                    // Sort by newest first to prioritize recent imports
                    Arrays.sort(importSubdirs, (f1, f2)
                            -> Long.compare(f2.lastModified(), f1.lastModified()));
                    dirs.addAll(Arrays.asList(importSubdirs));
                }
            }
        }

        // Also add user-specific import folder with high priority
        File userHome = new File(System.getProperty("user.home"));
        File userImport = new File(new File(userHome, "nmanalyst"), "import");
        if (userImport.exists()) {
            dirs.add(userImport);

            // Add dated subdirectories here too
            File[] userImportSubdirs = userImport.listFiles(file
                    -> file.isDirectory() && file.getName().matches("\\d{14}"));
            if (userImportSubdirs != null) {
                Arrays.sort(userImportSubdirs, (f1, f2)
                        -> Long.compare(f2.lastModified(), f1.lastModified()));
                dirs.addAll(Arrays.asList(userImportSubdirs));
            }
        }

        // Continue with existing priorities
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            File caverHome = new File(caverHomeStr);
            dirs.add(caverHome);
        }

        // Add current workspace temporary directory with high priority
        if (workspaceTempDir != null) {
            dirs.add(workspaceTempDir);
        }

        // Then add other platform-specific user directories
        if (isWindowsOS()) {
            dirs.add(new File(userHome, "nmanalyst"));
            dirs.add(new File("C:\\nmanalyst"));
            dirs.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            dirs.add(new File(userHome, "nmanalyst"));
            dirs.add(new File(userHome, "Documents/nmanalyst"));
        }

        // Add user home last as it could contain many files
        dirs.add(userHome);

        return dirs;
    }

    /**
     * Normalizes a structure name to a consistent case format for improved
     * cross-platform compatibility. This helps ensure that case differences
     * don't prevent file resolution.
     *
     * @param structureName The structure name to normalize
     * @return The normalized structure name
     */
    public static String normalizeStructureName(String structureName) {
        if (structureName == null || structureName.isEmpty()) {
            return structureName;
        }

        // Convert to lowercase for consistent matching
        String normalized = structureName.toLowerCase();

        // Remove any special characters that might be problematic
        normalized = normalized.replaceAll("[^a-z0-9_-]", "_");

        return normalized;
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
     * Enhanced method to find the original PDB file with improved error
     * handling and case-insensitive matching.
     */
    public File findOriginalPdbFile(String structureName) {
        log.info("Finding original PDB file for " + structureName);

        // Check cache first
        File cachedFile = getCachedPdbFilePath(structureName);
        if (cachedFile != null) {
            log.info("Using cached PDB file path for " + structureName + ": " + cachedFile.getAbsolutePath());
            return cachedFile;
        }

        // Handle special characters
        structureName = handleSpecialCharacters(structureName);

        // First check if we have an embedded PDB in the workspace data
        File extraDataDir = new File(workspaceTempDir, "extra");
        if (extraDataDir.exists()) {
            // Look for LoaderController directory
            File loaderDir = new File(extraDataDir, "LoaderController");
            if (loaderDir.exists()) {
                // Try all case variations of the filename
                String[] filenameVariations = generatePdbFilenameVariations(structureName);

                for (String filename : filenameVariations) {
                    File embeddedPdb = findPdbFileInDirectory(loaderDir, filename, 3);
                    if (embeddedPdb != null) {
                        log.info("Found embedded PDB file: " + embeddedPdb.getAbsolutePath());
                        cachePdbFilePath(structureName, embeddedPdb);
                        return embeddedPdb;
                    }
                }
            }
        }

        // Look in standard locations with safer search
        List<File> standardDirs = getStandardSearchDirectories();
        String[] filenameVariations = generatePdbFilenameVariations(structureName);

        for (File dir : standardDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            // Try each filename variation
            for (String pdbFileName : filenameVariations) {
                // Look for direct match first (fastest)
                File directMatch = new File(dir, pdbFileName);
                if (directMatch.exists() && directMatch.isFile() && canAccessFile(directMatch)) {
                    log.info("Found PDB file directly: " + directMatch.getAbsolutePath());
                    cachePdbFilePath(structureName, directMatch);
                    return directMatch;
                }

                // Try safe recursive search with limited depth
                File foundPdb = findPdbFileInDirectory(dir, pdbFileName, 2);
                if (foundPdb != null && canAccessFile(foundPdb)) {
                    log.info("Found PDB file in directory: " + foundPdb.getAbsolutePath());
                    cachePdbFilePath(structureName, foundPdb);
                    return foundPdb;
                }
            }
        }

        // Last resort - try deep search with timeout
        try {
            Optional<File> deepSearchResult = findFileWithTimeout(structureName, ".pdb", 15);
            if (deepSearchResult.isPresent()) {
                File foundFile = deepSearchResult.get();
                log.info("Found PDB file through deep search: " + foundFile.getAbsolutePath());
                cachePdbFilePath(structureName, foundFile);
                return foundFile;
            }
        } catch (Exception e) {
            log.warn("Deep search error: " + e.getMessage());
        }

        log.warn("Could not find original PDB file for " + structureName);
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
            log.warn("File exists but cannot be read (permission issue): " + file.getAbsolutePath());
            return false;
        }

        // Check for file lock issues (basic check)
        try (FileInputStream ignored = new FileInputStream(file)) {
            // If we can open it for reading, it's not locked
            return true;
        } catch (IOException e) {
            log.warn("File exists but is locked or cannot be accessed: " + file.getAbsolutePath());
            return false;
        }
    }

    /**
     * Generate PDB filename variations to try when searching.
     */
    private String[] generatePdbFilenameVariations(String structureName) {
        List<String> variations = new ArrayList<>();

        // Basic variations with .pdb extension
        variations.add(structureName + ".pdb");
        variations.add(structureName.toLowerCase() + ".pdb");
        variations.add(structureName.toUpperCase() + ".pdb");

        // Handle chain ID variations
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                // Try variations like 2rch_A, 2RCH_a, etc.
                variations.add(parts[0] + "_" + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toUpperCase() + "_" + parts[1] + ".pdb");
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toLowerCase() + "_" + parts[1].toUpperCase() + ".pdb");

                // Add chain ID with no underscore
                variations.add(parts[0] + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toUpperCase() + parts[1].toUpperCase() + ".pdb");
            }
        }

        return variations.toArray(new String[0]);
    }

    /**
     * Enhanced recursive file search with better handling of case variations.
     */
    private File findPdbFileInDirectory(File directory, String fileName, int maxDepth) {
        if (directory == null || !directory.exists() || !directory.isDirectory() || maxDepth < 0) {
            return null;
        }

        // Do case-insensitive check for the file in current directory
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && file.getName().equalsIgnoreCase(fileName)) {
                    return file;
                }
            }
        }

        // Stop recursion if we've reached max depth
        if (maxDepth == 0) {
            return null;
        }

        // Skip problematic directories
        Set<String> skipDirs = new HashSet<>(Arrays.asList(
                "Application Data", "AppData", "Program Files", "Windows", "System32",
                "ProgramData", "System Volume Information", "$Recycle.Bin", "$WINDOWS.~BT",
                "OneDriveTemp", ".vscode", "node_modules", ".git"
        ));

        // Search subdirectories with error handling
        if (files != null) {
            for (File subdir : files) {
                // Skip non-directories and problematic directories
                if (!subdir.isDirectory() || skipDirs.contains(subdir.getName())) {
                    continue;
                }

                try {
                    File found = findPdbFileInDirectory(subdir, fileName, maxDepth - 1);
                    if (found != null) {
                        return found;
                    }
                } catch (Exception e) {
                    // Silently skip directories we can't access
                    log.debug("Skipping inaccessible directory: " + subdir.getAbsolutePath());
                }
            }
        }

        return null;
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
     * Deep search for a file with timeout.
     */
    private Optional<File> findFileWithTimeout(String structureName, String extension, int timeoutSeconds) {
        // Sanitize structure name for safe searching
        final long endTime = System.currentTimeMillis() + (timeoutSeconds * 1000L);

        // Generate all possible case variations
        String[] nameVariations = generateCaseVariations(structureName);

        List<File> searchDirs = getStandardSearchDirectories();

        for (File dir : searchDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            for (String nameVar : nameVariations) {
                try {
                    // Check timeout
                    if (System.currentTimeMillis() > endTime) {
                        log.warn("Deep search timeout reached for " + structureName);
                        return Optional.empty();
                    }

                    // Use Files.find with case-insensitive comparison
                    Optional<File> found = Files.find(dir.toPath(), 3, (path, attrs) -> {
                        // Skip if not a file
                        if (!attrs.isRegularFile()) {
                            return false;
                        }

                        String filename = path.getFileName().toString().toLowerCase();
                        String searchFor = nameVar.toLowerCase() + extension.toLowerCase();
                        return filename.contains(searchFor);
                    })
                            .map(Path::toFile)
                            .findFirst();

                    if (found.isPresent()) {
                        return found;
                    }
                } catch (IOException e) {
                    // Continue to next directory
                    log.debug("Error searching in directory: " + dir + ", " + e.getMessage());
                }
            }
        }

        return Optional.empty();
    }

    private void saveInputData(boolean saveInputData, File file) throws Exception {
        // create extra folder
        File inputDataDir = createTempDirectory("extra");

        // get extra data (if any)
        for (WorkspaceDataListener listener : dataListeners) {
            List<List<File>> inputData = listener.saveExtraData(saveInputData);

            if (inputData == null || inputData.isEmpty()) {
                continue;
            }

            // create directory for data listener
            File listenerDir = new File(inputDataDir, listener.getClass().getSimpleName());
            listenerDir.mkdir();

            // Detect if this is the LoaderController which might have trajectory data
            boolean isLoaderController = listener.getClass().getSimpleName().equals("LoaderController");

            // copy all input files
            for (int i = 0; i < inputData.size(); i++) {
                List<File> inputFiles = inputData.get(i);

                if (inputFiles == null || inputFiles.isEmpty()) {
                    continue;
                }

                // create indexed dir for listener
                File indexedDir = new File(listenerDir, String.valueOf(i));
                indexedDir.mkdir();

                // Handle trajectory placeholder files specially
                if (isLoaderController && inputFiles.size() > 1) {
                    // Check if these might be trajectory placeholder files
                    boolean mightBeTrajectory = inputFiles.stream()
                            .anyMatch(f -> {
                                String name = f.getName();
                                return isTrajectoryPlaceholderFilename(name);
                            });

                    if (mightBeTrajectory) {
                        // Get structure name from the first file
                        String fileName = inputFiles.get(0).getName();
                        int pdbIndex = fileName.indexOf(".pdb");
                        String structureName = pdbIndex > 0 ? fileName.substring(0, pdbIndex) : null;

                        if (structureName != null) {
                            // Process trajectory files specially
                            // Try to find the original PDB file
                            File pdbFile = null;

                            // First check standard locations
                            pdbFile = findOriginalPdbFile(structureName);

                            // If not found, create a new one
                            if (pdbFile != null || pdbFile.exists()) {
                                try {
                                    copyToDirectory(pdbFile, indexedDir);

                                    // Continue to next input data set
                                    continue;
                                } catch (IOException e) {
                                    log.error("Error creating placeholder files: " + e.getMessage(), e);
                                    continue;
                                }

                            }
                        }
                    }
                }
                // Regular non-trajectory file handling
                if (inputFiles.size() == 1) {
                    copyToDirectory(inputFiles.get(0), indexedDir);
                } else {
                    // create directory for dynamics
                    String parent = inputFiles.get(0).getParentFile().getName();
                    File dynamicsDir = new File(indexedDir, parent);
                    dynamicsDir.mkdir();
                    for (File inputFile : inputFiles) {
                        copyToDirectory(inputFile, dynamicsDir);
                    }
                }
            }
            // After copying files, notify LoaderController to save manifest
            if (listener.getClass().getSimpleName().equals("LoaderController")) {
                try {
                    // Use reflection to avoid circular dependency
                    Method onExtraDataSaved = listener.getClass().getMethod("onExtraDataSaved", File.class);
                    onExtraDataSaved.invoke(listener, listenerDir);
                } catch (Exception e) {
                    log.warn("Could not invoke onExtraDataSaved for LoaderController", e);
                }
            }
        }

        // zip extra data
        if (!dataListeners.isEmpty()) {
            ZipUtils.zipFolder(file, inputDataDir);
            FileUtilities.delete(inputDataDir, true);
        }
    }

    private void writeState(File file, Map<String, Object> state, boolean versioned) throws IOException {
        Set<TypeInfo> workspaceTypes = new HashSet<>(types.values());
        // Setup XStream and serialize state to file
        XStream stream;
        try (GZIPOutputStream out = new GZIPOutputStream(new FileOutputStream(file))) {
            if (versioned) {
                stream = new XStream(buildReflectionProvider(), new BinaryStreamDriver());
                stream.autodetectAnnotations(true);
                stream.setMode(XStream.ID_REFERENCES);
                stream.registerConverter(new VersioningObjectConverter(workspaceTypes,
                        stream.getMapper(), stream.getReflectionProvider()));
                stream.registerConverter(new VersioningEnumConverter(workspaceTypes));
            } else {
                stream = new XStream(new BinaryStreamDriver());
            }
            stream.toXML(state, out);
        }
        // Debug - write state as XML to CAVER workspace dir
        debugWriteState(state, versioned);
    }

    private void writeStateMetadata(File file, boolean versioned) throws IOException {
        if (versioned) {
            try (FileOutputStream fos = new FileOutputStream(file)) {
                XStreamMigrator.writeMetadata(buildMetadata(), fos);
            }
        }
    }

    private void debugWriteState(Map<String, Object> state, boolean versioned) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(new File((String) configuration.getParameter("CAVER_HOME_DIR"), "workspace.xml"))) {
            XStream stream;
            if (versioned) {
                Set<TypeInfo> workspaceTypes = new HashSet<>(types.values());
                stream = new XStream(buildReflectionProvider(), new DomDriver());
                stream.autodetectAnnotations(true);
                stream.setMode(XStream.ID_REFERENCES);
                stream.registerConverter(new VersioningObjectConverter(workspaceTypes,
                        stream.getMapper(), stream.getReflectionProvider()));
                stream.registerConverter(new VersioningEnumConverter(workspaceTypes));
            } else {
                stream = new XStream(new DomDriver());
            }
            stream.toXML(state, fos);
        }
    }

    public void loadAsync(File file) {
        if (refusedByRegistration("Opening workspace from file " + file.getPath(), !EventQueue.isDispatchThread())
                || EventQueue.isDispatchThread() && refusedWhileLoading("Opening workspace from file " + file.getPath())) {
            // File, Load Workspace before the start-up registration ends, or any load after it failed: refused, the
            // screen thread not held
            return;
        }
        // progress handle for the workspace saving thread is created
        ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Opening workspace from file " + file.getPath() + "...", this::cancelTask);

        // create workspace loading thread
        Runnable run = () -> {
            ph.start();
            // a load asked at start-up (--workspace) waits for the registration of the workspace's types and members
            if (!awaitRegistration("Opening workspace from file " + file.getPath())) {
                return;
            }
            if (file.exists() == false) {
                JOptionPane.showMessageDialog(null, "Opening workspace from file " + file.getPath() + " failed. File does not exist!");
                return;
            }
            // load file (a load refused has given its own message)
            if (!WorkspaceControllerImpl.this.load(file) && !lastLoadRefused) {
                JOptionPane.showMessageDialog(null, "Opening workspace from file " + file.getPath() + " failed. File may be corrupted!");
            }
        };

        // create loading task and run it
        task = rp.create(run);
        task.addTaskListener(t -> {
            List<String> notRestored = lastLoadNotRestored;
            EventQueue.invokeLater(() -> {
                StatusDisplayer.getDefault()
                        .setStatusText("Workspace opened from file " + file.getPath()
                                + (notRestored.isEmpty() ? "." : " without " + notRestoredText(notRestored)
                                        + ": its file was not given."));
            });
            ph.finish();
        });

        task.schedule(0);
    }

    private boolean cancelTask() {
        if (task == null) {
            return false;
        }
        return task.cancel();
    }

    @SuppressWarnings("unchecked")
    public boolean load(File file) {
        lastLoadRefused = false;
        if (refusedByRegistration("Opening workspace from file " + file.getPath(), false)) {
            // a load before the start-up registration ends (a console load), or after it failed: refused, nothing loaded
            lastLoadRefused = true;
            return false;
        }
        // one load at a time: a load asked while another runs is refused at once, nothing loaded
        if (!loading.compareAndSet(false, true)) {
            refusedWhileLoading("Opening workspace from file " + file.getPath());
            lastLoadRefused = true;
            return false;
        }
        try {
            return loadNow(file);
        } finally {
            loading.set(false);
        }
    }

    private boolean loadNow(File file) {
        workspaceTempDir = null;
        File tempDirForCleanup = null; // Keep track for potential cleanup
        lastLoadNotRestored = new ArrayList<>();
        // What a previous load registered (its structures' archive copies and their folder) is not this workspace's
        for (ExtraDataSourceRegistry registry : Lookup.getDefault().lookupAll(ExtraDataSourceRegistry.class)) {
            registry.clearRegistry();
        }
        try {
            // Create temp directory
            workspaceTempDir = Files.createTempDirectory(TEMPORARY_DIR_PREFIX).toFile();
            tempDirForCleanup = workspaceTempDir; // Assign for finally block
            workspaceTempDir.mkdirs();
            log.info("Created temporary workspace directory: " + workspaceTempDir.getAbsolutePath());

            // Set target file names within temp dir (for extraction reference)
            File stateFile = new File(workspaceTempDir, STATE_FILE_NAME);
            File stateMetaFile = new File(workspaceTempDir, STATE_META_FILE_NAME);
            // Note: dataZip and extraZip are archive *names*, not necessarily extracted zips
            File dataLocation = new File(workspaceTempDir, DATA_ZIP_NAME); // This will likely be a directory after extraction
            File extraLocation = new File(workspaceTempDir, EXTRA_ZIP_NAME); // This might be a file or dir

            // Generate a consistent timestamp for this load operation
            String timestamp = ZipUtils.generateTimestamp();
            log.info("Generated workspace load timestamp: " + timestamp);

            // Extract CWS file.
            // CRITICAL: Ensure ZipUtils.unzip extracts structure 'as-is' into tempDir/data/<struct>/...
            // The timestamp is used for *permanent* location, not temp extraction structure.
            log.info("Extracting workspace archive '" + file.getAbsolutePath() + "' to: " + workspaceTempDir.getAbsolutePath());
            ZipUtils.unzip(file, workspaceTempDir); // Pass null timestamp to prevent internal timestamping by unzip
            log.info("Workspace archive extracted.");

            // The 'data' entry is itself a nested zip file inside the .cws. Unzip it in
            // place so it becomes the structure-folder directory the steps below expect.
            // Without this, bundled computation data (e.g. NMA modes) is never extracted.
            File nestedDataZip = new File(workspaceTempDir, DATA_ZIP_NAME);
            if (nestedDataZip.exists() && nestedDataZip.isFile()) {
                try {
                    File extractedDataDir = new File(workspaceTempDir, DATA_ZIP_NAME + "_extracted");
                    ZipUtils.unzip(nestedDataZip, extractedDataDir);
                    nestedDataZip.delete();
                    if (!extractedDataDir.renameTo(nestedDataZip)) {
                        log.warn("Could not rename extracted data dir to '" + DATA_ZIP_NAME
                                + "'; bundled data may not be found.");
                    }
                    log.info("Extracted nested 'data' archive to: " + nestedDataZip.getAbsolutePath());
                } catch (IOException ex) {
                    log.error("Failed to extract nested 'data' archive: " + ex.getMessage(), ex);
                }
            }

            // Fire load started event
            fireLoadStarted();

            // CRITICAL NEW STEP: Transfer data to permanent locations with timestamps
            log.info("Starting transfer of structure data to permanent location...");
            // Pass the location where 'data' was extracted (should be workspaceTempDir/data)
            File tempDataDir = new File(workspaceTempDir, DATA_ZIP_NAME); // Assuming 'data' is extracted as a folder
            if (!tempDataDir.exists() || !tempDataDir.isDirectory()) {
                // Handle case where 'data' might be extracted differently or missing
                log.warn("'data' directory not found in extracted workspace at: " + tempDataDir.getAbsolutePath() + ". Attempting to find structure folders directly in temp root.");
                tempDataDir = workspaceTempDir; // Fallback to checking root of temp dir
            }

            Map<String, File> structureDirs = transferStructureData(tempDataDir, timestamp);
            log.info("Structure data transfer completed. " + structureDirs.size() + " structures processed.");

            // Register directories (Use Lookup directly)
            log.info("Registering permanent structure directories via Lookup..."); // Modified log
            int registryCount = 0;
            // We expect only one instance implementing this normally
            StructureDirectoryRegistry registryService = Lookup.getDefault().lookup(StructureDirectoryRegistry.class);

            if (registryService != null) {
                log.info("Found StructureDirectoryRegistry service: " + registryService.getClass().getName() + " (hashCode: " + System.identityHashCode(registryService) + ")");
                try {
                    registryService.registerStructureDirectories(structureDirs, timestamp);
                    registryCount++;
                } catch (Exception e) {
                    log.error("Error notifying StructureDirectoryRegistry: " + registryService.getClass().getName(), e);
                }
            } else {
                log.error("CRITICAL: Failed to find any service implementing StructureDirectoryRegistry via Lookup!");
                // Consider how to proceed - maybe fail the load?
            }
            log.info("Registration attempt completed. Notified " + registryCount + " services.");

            // Load extra data (remains similar, uses workspaceTempDir/extra)
            File extraDataTempDir = null; // Renamed variable for clarity
            File extraDataSource = new File(workspaceTempDir, EXTRA_ZIP_NAME);
            if (extraDataSource.exists()) {
                log.info("Loading extra data from: " + extraDataSource.getAbsolutePath());
                extraDataTempDir = loadExtraData(extraDataSource); // Pass the specific 'extra' source file/dir
            } else {
                log.info("No 'extra' data found in workspace.");
            }

            // Read state (uses stateFile, stateMetaFile from tempDir)
            log.info("Reading workspace state...");
            Map<String, Object> state = readState(stateFile, stateMetaFile);
            log.info("Workspace state read successfully.");

            // Load workspace state (using the deserialized state map)
            log.info("Loading workspace state into modules...");
            loadState(state, file, lastLoadNotRestored, timestamp);
            log.info("Workspace state loading complete.");

            // *** NEW STEP: Trigger Post-Load Processing ***
            log.info("Triggering post-load processing for relevant modules...");
            int postProcessorCount = 0;
            for (PostLoadProcessor processor : Lookup.getDefault().lookupAll(PostLoadProcessor.class)) {
                try {
                    log.debug("Calling processAfterLoad on: " + processor.getClass().getName());
                    processor.processAfterLoad(); // This triggers NMAController's main logic
                    postProcessorCount++;
                } catch (Exception e) {
                    log.error("Error during post-load processing for " + processor.getClass().getName(), e);
                    // Decide if this error should halt everything or just be logged
                }
            }
            log.info("Triggered " + postProcessorCount + " PostLoadProcessor services.");
            if (postProcessorCount == 0) {
                log.warn("No PostLoadProcessor services found."); // Might be normal if only NMAController implements it
            }

            // Load successful
            if (lastLoadNotRestored.isEmpty()) {
                log.info("Workspace successfully loaded from " + file.getAbsolutePath());
            } else {
                log.warn("Workspace loaded from " + file.getAbsolutePath() + " without "
                        + notRestoredText(lastLoadNotRestored) + ": no file was given for it.");
            }
            setSaved(true); // Mark workspace as 'saved' state initially after load
            return true;
        } catch (Exception ex) {
            log.error("Failed to load workspace from " + file.getAbsolutePath(), ex);
            reportException(ex); // Ensure detailed logging
            // Optionally: show error dialog to user
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(
                        WindowManager.getDefault().getMainWindow(),
                        "Failed to load workspace: " + ex.getMessage() + "\nSee logs for details.",
                        "Workspace Load Error",
                        JOptionPane.ERROR_MESSAGE);
            });
            return false;
        } finally {
            fireLoadFinished(); // Ensure this always fires

            // Clean up the temporary directory
            if (tempDirForCleanup != null) {
                log.info("Scheduling cleanup for temporary directory: " + tempDirForCleanup.getAbsolutePath());
                markTempDirForCleanup(tempDirForCleanup); // Use the method to delete on exit
                workspaceTempDir = null; // Reset the instance variable
            }
        }
    }

    /**
     * NEW METHOD: Transfers structure data from temporary extraction location
     * to permanent caver3 location, creating timestamped directories.
     *
     * @param tempDataRoot The directory within the temporary workspace where
     * structure folders (like '1bn6', '1cqw') are located. This is typically
     * workspaceTempDir/data.
     * @param timestamp The timestamp string to use for directory naming.
     * @return Map of structure names to their new permanent directory File
     * objects.
     * @throws IOException If file transfer fails.
     */
    private Map<String, File> transferStructureData(File tempDataRoot, String timestamp) throws IOException {
        Map<String, File> permanentStructureDirs = new HashMap<>();

        if (tempDataRoot == null || !tempDataRoot.exists() || !tempDataRoot.isDirectory()) {
            log.warn("Temporary data root for transfer is invalid: " + tempDataRoot + ". Skipping transfer.");
            return permanentStructureDirs;
        }

        // Get the permanent caver3 directory
        File caver3BaseDir = null;
        try {
            String caverHomePath = (String) Lookup.getDefault().lookup(Configuration.class)
                    .getParameter(Configuration.PARAM_CAVER_HOME_DIR);
            if (caverHomePath != null && !caverHomePath.isEmpty()) {
                caver3BaseDir = new File(new File(caverHomePath), CAVER_3_DIR);
            } else {
                log.warn("CAVER_HOME_DIR configuration parameter not found! Falling back to user home.");
                // Fallback path - adjust if needed
                caver3BaseDir = new File(System.getProperty("user.home"), "nmanalyst/" + CAVER_3_DIR);
            }

            if (!caver3BaseDir.exists()) {
                log.info("Creating permanent caver3 directory: " + caver3BaseDir.getAbsolutePath());
                if (!caver3BaseDir.mkdirs()) {
                    throw new IOException("Failed to create permanent caver3 directory: " + caver3BaseDir.getAbsolutePath());
                }
            }
        } catch (Exception e) {
            throw new IOException("Failed to determine or create permanent caver3 directory.", e);
        }

        // Find structure directories within the temporary data root
        File[] tempStructureFolders = tempDataRoot.listFiles(File::isDirectory);
        if (tempStructureFolders == null || tempStructureFolders.length == 0) {
            log.warn("No structure folders found in temporary data root: " + tempDataRoot.getAbsolutePath());
            return permanentStructureDirs;
        }

        log.info("Found " + tempStructureFolders.length + " potential structure folders in " + tempDataRoot.getAbsolutePath());

        // The folders that could not be extracted, with why: the user is told, none is left out silently
        List<String> notExtracted = new ArrayList<>();
        for (File tempStructureFolder : tempStructureFolders) {
            String structureName = tempStructureFolder.getName();
            // Define the target permanent directory with timestamp: one suffix, this load's, however many the folder
            // brought from earlier loads
            String permanentName = permanentFolderName(structureName, timestamp);
            if (!acceptsDataFolder(structureName, permanentName)) {
                log.warn("Skipping potentially invalid temporary structure folder: " + tempStructureFolder.getAbsolutePath());
                notExtracted.add(structureName + " (" + (structureName.contains("..")
                        ? "its name holds \"..\")"
                        : "its name with this load's time suffix is longer than " + MAX_DATA_FOLDER_NAME + " characters)"));
                continue;
            }
            File permanentTargetDir = new File(caver3BaseDir, permanentName);

            log.info("Transferring data for structure '" + structureName + "' from '" + tempStructureFolder.getAbsolutePath() + "' to '" + permanentTargetDir.getAbsolutePath() + "'");

            try {
                // Ensure target directory exists
                if (!permanentTargetDir.exists()) {
                    if (!permanentTargetDir.mkdirs()) {
                        throw new IOException("Failed to create permanent target directory: " + permanentTargetDir.getAbsolutePath());
                    }
                }

                // Copy the entire contents of the temporary structure folder
                // FileUtils.copyDirectory is robust for this.
                FileUtils.copyDirectory(tempStructureFolder, permanentTargetDir);

                // Verify copy (optional basic check)
                File[] copiedFiles = permanentTargetDir.listFiles();
                File[] sourceFiles = tempStructureFolder.listFiles();
                if (copiedFiles == null || sourceFiles == null || copiedFiles.length != sourceFiles.length) {
                    log.warn("Potential issue during copy for " + structureName + ". File count mismatch.");
                } else {
                    log.info("Successfully copied " + copiedFiles.length + " items for " + structureName + ".");
                }

                // Store the mapping to the *permanent* directory
                permanentStructureDirs.put(structureName, permanentTargetDir);

            } catch (IOException e) {
                log.error("Failed to transfer data for structure '" + structureName + "' to " + permanentTargetDir.getAbsolutePath(), e);
                // Decide how to handle partial failures - either throw or continue
                // For robustness, we might log and continue, allowing resolution fallback to temp dir.
                // throw new IOException("Failed transfer for structure: " + structureName, e); // Option 1: Fail fast
                log.warn("Continuing workspace load despite transfer error for structure: " + structureName); // Option 2: Continue
                notExtracted.add(structureName + " (" + e.getMessage() + ")");
            }
        }

        if (!notExtracted.isEmpty()) {
            String message = (notExtracted.size() == 1 ? "The workspace's data folder " : "The workspace's data folders ")
                    + String.join(", ", notExtracted) + " could not be extracted to " + caver3BaseDir.getAbsolutePath()
                    + ". The workspace opens without the data they hold.";
            log.warn(message);
            DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(message, NotifyDescriptor.WARNING_MESSAGE));
        }

        return permanentStructureDirs;
    }

    /**
     * The name a workspace data folder gets in the caver3 folder at a load: its name without the time suffixes that
     * earlier loads gave it, then this load's suffix. A folder saved after a load so keeps one suffix, whatever the
     * number of loads and saves.
     */
    static String permanentFolderName(String name, String timestamp) {
        return LOAD_TIME_SUFFIXES.matcher(name).replaceFirst("") + "_" + timestamp;
    }

    /** Whether a workspace data folder may be extracted under the given name: no "..", and a name the system takes. */
    static boolean acceptsDataFolder(String name, String permanentName) {
        return !name.contains("..") && permanentName.length() <= MAX_DATA_FOLDER_NAME;
    }

    /**
     * Marks a temporary directory for cleanup on application exit.
     */
    private void markTempDirForCleanup(final File tempDir) {
        if (tempDir == null || !tempDir.exists()) {
            return;
        }

        // Register shutdown hook to delete the directory on exit
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                FileUtils.deleteDirectory(tempDir);
            } catch (IOException e) {
                // Ignore, we're shutting down anyway
            }
        }));
    }

    /**
     * MODIFIED: Loads extra data from the specified source file/directory
     * within the temp area. Assumes extra data (e.g., from 'extra' archive
     * member) is extracted to a known location.
     *
     * @param extraDataSource The File object representing the extracted 'extra'
     * data (could be a zip or a directory).
     * @return The temporary directory where extra data was processed, or null.
     * @throws Exception If processing fails.
     */
    private File loadExtraData(File extraDataSource) throws Exception {
        if (extraDataSource == null || !extraDataSource.exists()) {
            log.info("Extra data source does not exist. Skipping extra data loading.");
            return null;
        }

        File extraProcessingTempDir = null;
        try {
            // Create a dedicated temporary directory JUST for processing extra data
            extraProcessingTempDir = createTempDirectory(workspaceTempDir, "extra_processing_");
            log.info("Created temporary directory for extra data processing: " + extraProcessingTempDir.getAbsolutePath());

            // If the source is a file (likely a zip), unzip it first.
            // If it's already a directory, use it directly.
            File extraContentDir;
            if (extraDataSource.isFile()) {
                log.info("Extra data source is a file, attempting to unzip: " + extraDataSource.getAbsolutePath());
                // Unzip extra data *into* the dedicated processing temp dir
                ZipUtils.unzip(extraDataSource, extraProcessingTempDir); // No timestamp needed here
                extraContentDir = extraProcessingTempDir; // Content is now inside this dir
            } else if (extraDataSource.isDirectory()) {
                log.info("Extra data source is already a directory: " + extraDataSource.getAbsolutePath());
                extraContentDir = extraDataSource; // Use the directory directly
            } else {
                log.warn("Extra data source is neither a file nor a directory: " + extraDataSource.getAbsolutePath());
                return null; // Cannot process
            }

            // Let modules process their files from the extraContentDir
            File[] subItems = extraContentDir.listFiles(); // Get items inside the unzipped/source extra dir
            if (subItems == null) {
                log.warn("No content found within the extra data directory: " + extraContentDir.getAbsolutePath());
                return extraProcessingTempDir; // Return the temp dir even if empty
            }

            List<File> subDirsList = Arrays.asList(subItems); // Convert for indexOf
            log.info("Found " + subDirsList.size() + " items in extra data directory.");

            for (WorkspaceDataListener listener : dataListeners) {
                String listenerDirName = listener.getClass().getSimpleName();
                File memberDir = new File(extraContentDir, listenerDirName);
                log.debug("Checking for extra data for listener: " + listenerDirName + " at path: " + memberDir.getAbsolutePath());

                // Check if a directory matching the listener's simple name exists
                if (memberDir.exists() && memberDir.isDirectory()) {
                    log.info("Found extra data directory for listener: " + listenerDirName);
                    try {
                        listener.loadExtraData(memberDir); // Pass the specific directory
                        log.info("Listener " + listenerDirName + " processed its extra data.");
                    } catch (Exception e) {
                        log.error("Error loading extra data for listener " + listenerDirName, e);
                        // Decide whether to continue or re-throw
                    }
                } else {
                    log.debug("No specific directory found for listener: " + listenerDirName);
                }
            }

            // Return the temporary directory used for processing.
            // Cleanup of this directory should happen along with the main workspaceTempDir.
            return extraProcessingTempDir;

        } catch (Exception e) {
            // Clean up the extra processing dir if created on error
            if (extraProcessingTempDir != null) {
                FileUtilities.delete(extraProcessingTempDir, true);
            }
            throw new Exception("Failed to load or process extra data from " + extraDataSource.getAbsolutePath(), e);
        }
        // Note: We don't delete extraProcessingTempDir here; it gets cleaned up with workspaceTempDir.
    }

    private Map<String, Object> readState(File stateFile, File stateMetaFile) throws IOException, MigrationException {
        try (InputStream is = new GZIPInputStream(new FileInputStream(stateFile))) {
            XStream stream = new XStream(buildReflectionProvider(), new BinaryStreamDriver());
            // Set lazy reference unmarshaller (for migration purposes) and its converters
            stream.setMarshallingStrategy(new LazyReferenceByIdMarshallingStrategy());
            LazyReferenceByIdMarshallingStrategy.registerConverters(stream);
            // Set enum converter to unmarshall constants by aliases
            Set<TypeInfo> workspaceTypes = new HashSet<>(types.values());
            stream.registerConverter(new VersioningEnumConverter(workspaceTypes));
            // Process XStream aliases
            for (TypeInfo type : types.values()) {
                stream.processAnnotations(type.getType());
            }
            // Migrate workspace if necessary
            if (!stateMetaFile.exists()) {
                // Load of unversioned workspace is not supported
                throw new IllegalStateException("Loading of unversioned type of workspace is not supported");
            }
            XStreamMigrator migrator;
            try (InputStream metadata = new FileInputStream(stateMetaFile)) {
                migrator = new XStreamMigrator(XStreamMigrator.readMetadata(metadata), timestamp,
                        new HashSet<>(types.values()), deadTypes, migrations, stream.getMapper());
            }
            // Migrate old versions
            InputStream migrated = migrator.migrate(is);
            // Deserialize state
            @SuppressWarnings("unchecked")
            Map<String, Object> state = (Map<String, Object>) stream.fromXML(migrated);
            return state;
        }
    }

    private void loadState(Map<String, Object> state, File file, List<String> notRestored, String timestamp) throws Exception {
        LoadContext context = new LoadContext();
        // Shared with the members through the context, keyed by workspace-api classes both sides know: the workspace
        // file being loaded (the loader's missing-file picker opens in its folder), the list into which the loader
        // puts the name of each structure it could not restore (named in the status and the log at the end), and the
        // time suffix of this load's copies of the workspace's data folders in the caver3 folder (the tunnel
        // controller reads a CAVER run only from this load's copy, never from the folder the workspace recorded)
        context.addObject(WorkspaceController.class, file);
        context.addObject(ExtraDataSourceRegistry.class, notRestored);
        context.addObject(LoadContext.class, timestamp);
        log.debug("Loading modules: ");
        for (WorkspaceListener listener : workspaceListeners) {
            printListener(listener);
            Object obj;
            // TODO handle by creating of another inner class and introducing getKey method
            if (listener instanceof MemberWorkspaceListener) {
                MemberWorkspaceListener member = (MemberWorkspaceListener) listener;
                obj = state.get(member.getUUID().toString());
            } else {
                obj = state.get(listener.getClass().toString());
            }
            if (obj != null) {
                listener.load(obj, context);
            }
        }
    }

    private void reportException(Exception ex) {
        log.error(ex);
        if (ex instanceof InvocationTargetException) {
            Throwable cause = ex.getCause();
            if (cause != null) {
                log.error(cause);
            }
        }
    }

    private void fireSaveStarted() {
        saveInProgress = true;
        for (WorkspaceStateListener stateListener : stateListeners) {
            stateListener.onWorkspaceSaveStarted();
        }
    }

    private void fireSaveFinished() {
        saveInProgress = false;
        for (WorkspaceStateListener stateListener : stateListeners) {
            stateListener.onWorkspaceSaveFinished();
        }
    }

    private void fireLoadStarted() {
        for (WorkspaceStateListener stateListener : stateListeners) {
            stateListener.onWorkspaceLoadStarted();
        }
    }

    private void fireLoadFinished() {
        for (WorkspaceStateListener stateListener : stateListeners) {
            stateListener.onWorkspaceLoadFinished();
        }
    }

    private void printListener(WorkspaceListener listener) {
        log.debug(listener.toString());
    }

    private void copyToDirectory(File file, File dir) throws IOException {
        Files.copy(file.toPath(), new File(dir, file.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static String notRestoredText(List<String> names) {
        return (names.size() == 1 ? "structure " : "structures ") + String.join(", ", names);
    }

    @Override
    public boolean isSaveInProgress() {
        return saveInProgress;
    }

    /**
     * Whether the last save ended because the user cancelled it (a member asked, and the answer was Cancel): its
     * {@link #save} returned false, but nothing failed.
     */
    public boolean isLastSaveCancelled() {
        return lastSaveCancelled;
    }

    @Override
    public void setSaved(boolean saved) {
        this.saved = saved;
    }

    @Override
    public boolean isSaved() {
        return saved;
    }

    @Override
    public boolean checkWorkspaceSave() {
        SaveWorkspaceQuestionDialog dialog = new SaveWorkspaceQuestionDialog();
        dialog.setVisible(true);
        int retStatus = dialog.getReturnStatus();
        if (retStatus != SaveWorkspaceQuestionDialog.RET_NO) {
            if (retStatus == SaveWorkspaceQuestionDialog.RET_OK) {
                SaveWorkspaceAction sw = new SaveWorkspaceAction();
                sw.actionPerformed(new ActionEvent(this, 0, "terminate"));
            }
            return false;
        }

        return true;
    }

    @Override
    public File createTempDirectory(String prefix) throws IOException {
        return createTempDirectory(workspaceTempDir, prefix);
    }

    private File createTempDirectory(File dir, String prefix) throws IOException {
        Path dirPath = dir.toPath();
        Files.createDirectories(dirPath);
        return Files.createTempDirectory(dirPath, prefix).toFile();
    }

    @Override
    public File getCaverHomeFolder() {
        return new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR));
    }

    @Override
    public File getTempFolder() {
        return workspaceTempDir;
    }

    @Override
    public File getTempDataFolder() {
        return new File(workspaceTempDir, DATA_ZIP_NAME);
    }

    @Override
    public boolean getIncludeInput() {
        return includeInput;
    }

    /**
     * The workspace's start-up registration (registerWorkspace): its latch is counted down whatever happens; one that
     * throws is kept and logged, and every later load and save is refused, saying so.
     */
    public void initWorkspace() {
        try {
            registerWorkspace();
        } catch (RuntimeException | LinkageError e) {
            registrationFailed(e);
        } catch (Error e) {
            registrationFailed(e);
            throw e;
        } finally {
            registration.countDown();
        }
    }

    /** A start-up registration that threw: kept, its error logged. */
    private void registrationFailed(Throwable cause) {
        registrationFailure = cause;
        log.error("The workspace types could not be registered at start-up: workspace loads and saves are refused until"
                + " the application is restarted", cause);
    }

    private void registerWorkspace() {
        // Remember found workspace entities
        Set<TypeNode> allTypes = new HashSet<>();
        Set<DeadTypeNode> allDeadTypes = new HashSet<>();
        Set<MigrationNode> allMigrations = new HashSet<>();
        Set<MemberNode> allMembers = new HashSet<>();
        // Use platform classloader
        ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
        // Load workspaces for all modules
        Calendar newestTimestamp = null;
        try {
            Enumeration<URL> resources = cl.getResources(MigrationConstants.GENERATED_WORKSPACE);
            while (resources.hasMoreElements()) {
                URL resource = resources.nextElement();
                // Read workspace registration
                WorkspaceRoot workspace;
                try {
                    // Use module class loader, sees jaxb.properties
                    JAXBContext jaxb = JAXBContext.newInstance(
                            "cz.caver.workspace.xml",
                            getClass().getClassLoader());

                    workspace = jaxb.createUnmarshaller()
                            .unmarshal(new StreamSource(resource.openStream()), WorkspaceRoot.class)
                            .getValue();
                } catch (JAXBException | DataBindingException ex) {
                    log.error("Error reading workspace.xml", ex);
                    continue;
                }
                // Get newest timestamp
                Calendar moduleTimestamp = workspace.getTimestamp();
                if (newestTimestamp == null || newestTimestamp.compareTo(moduleTimestamp) < 0) {
                    newestTimestamp = moduleTimestamp;
                }
                // Collect objects and members
                allTypes.addAll(workspace.getTypes());
                allDeadTypes.addAll(workspace.getDeadTypes());
                allMigrations.addAll(workspace.getMigrations());
                allMembers.addAll(workspace.getMembers());
            }
        } catch (IOException ex) {
            log.error("Error reading workspace objects", ex);
        }
        // Set workspace timestamp
        if (newestTimestamp == null) {
            newestTimestamp = MigrationConstants.getDefaultWorkspaceTimestamp();
        }
        this.timestamp = newestTimestamp.getTime();
        // Register types
        registerTypes(allTypes);
        registerDeadTypes(allDeadTypes);
        // Register migrations
        registerMigrations(allMigrations);
        // Init members (controllers) and register listeners
        List<MemberInfo> foundMembers = initMembers(allMembers);
        registerMembers(foundMembers);
    }

    /**
     * Waits for the start-up registration; false, the user told why, if it did not end in time or failed.
     */
    private boolean awaitRegistration(String what) {
        try {
            if (registration.await(REGISTRATION_WAIT_MINUTES, TimeUnit.MINUTES)) {
                return !refusedByRegistration(what, false);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        refuseWhileStarting(what);
        return false;
    }

    /**
     * Refuses what is asked, with its message, after a failed start-up registration, or before it ends when the caller
     * may not wait for it; false when it may go on.
     */
    private boolean refusedByRegistration(String what, boolean mayWait) {
        if (registrationFailure != null) {
            refuse(what + " was refused: the workspace types could not be registered at start-up. Restart the"
                    + " application.");
            return true;
        }
        if (registration.getCount() != 0 && !mayWait) {
            refuseWhileStarting(what);
            return true;
        }
        return false;
    }

    /** Refuses what is asked while a workspace load runs, with its message; false when no load runs. */
    private boolean refusedWhileLoading(String what) {
        if (loading.get()) {
            refuse(what + " was refused: a workspace is being loaded. Try again when it has loaded.");
            return true;
        }
        return false;
    }

    /** What is asked before the start-up registration ends is refused, with a message that waits for no one. */
    private void refuseWhileStarting(String what) {
        refuse(what + " was refused: the workspace is still being prepared at start-up. Try again in a moment.");
    }

    /** A refusal: logged, and told in a message that waits for no one. */
    private void refuse(String message) {
        log.warn(message);
        DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(message, NotifyDescriptor.WARNING_MESSAGE));
    }

    private void registerTypes(Set<TypeNode> allTypes) {
        // Use platform class loader
        ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
        for (TypeNode type : allTypes) {
            // Get class for object and register
            UUID uuid = type.getUUID();
            try {
                Class<?> typeClass = cl.loadClass(type.getType());
                // Check duplicity, TODO implement as custom Ant task during compilation
                if (types.containsFirstKey(uuid)) {
                    String message = String.format("Duplicate UUID found for types: %s, %s",
                            types.getByFirst(uuid).getAlias(), type.getAlias());
                    // This will hand over the error to ErrorManager, TODO error reporting API when needed
                    Logger.getLogger(getClass().getName()).log(Level.SEVERE,
                            message, new IllegalStateException(message));
                }
                types.put(uuid, typeClass,
                        new TypeInfo(uuid, type.getAlias(), typeClass, type.getFieldOrder()));
                log.debug("Registered workspace object " + typeClass);
            } catch (ClassNotFoundException ex) {
                log.error("Error registering workspace type", ex);
            }
        }
    }

    private void registerDeadTypes(Set<DeadTypeNode> deadTypes) {
        for (DeadTypeNode type : deadTypes) {
            this.deadTypes.add(type.getUUID());
        }
    }

    private void registerMembers(List<MemberInfo> members) {
        List<WorkspaceListener> memberWorkspaceListeners = new ArrayList<>();
        List<WorkspaceDataListener> memberDataListeners = new ArrayList<>();
        List<WorkspaceStateListener> memberStateListeners = new ArrayList<>();
        // Inspect implementation of listener interfaces
        for (MemberInfo member : members) {
            if (member.isWorkspaceListener()) {
                memberWorkspaceListeners.add(new MemberWorkspaceListener(member));
            }
            if (member.isWorkspaceDataListener()) {
                memberDataListeners.add(member.asWorkspaceDataListener());
            }
            if (member.isWorkspaceStateListener()) {
                memberStateListeners.add(member.asWorkspaceStateListener());
            }
            this.members.add(member);
            log.debug("Registered workspace member " + member.getType());
        }
        // Workspace members first
        workspaceListeners.addAll(0, memberWorkspaceListeners);
        dataListeners.addAll(0, memberDataListeners);
        stateListeners.addAll(0, memberStateListeners);
    }

    private void registerMigrations(Set<MigrationNode> migrations) {
        // Use platform classloader
        ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
        // Get migration methods
        List<MigrationInfo> result = new ArrayList<>();
        for (MigrationNode migration : migrations) {
            // Get method for migration and register
            try {
                Class<?> migrationClass = cl.loadClass(migration.getType());
                Method migrationMethod = migrationClass.getDeclaredMethod(migration.getMethod(), MigrationConstants.MIGRATION_PARAM_TYPES);
                // Set method accessible
                migrationMethod.setAccessible(true);
                // Init migration
                Set<Migration> schemaMigrations = initSchemaMigrations(migration);
                // Register method
                Date when = migration.getTimestamp().getTime();
                result.add(new MigrationInfo(when, migrationMethod, migration.getTypeUUID(), schemaMigrations));
                log.debug("Registered workspace migration " + migrationMethod.getName());
            } catch (ClassNotFoundException | NoSuchMethodException ex) {
                log.error("Error registering migration", ex);
            }
        }
        // Sort migrations
        Collections.sort(result, new Comparator<MigrationInfo>() {
            @Override
            public int compare(MigrationInfo o1, MigrationInfo o2) {
                return o1.getTimestamp().compareTo(o2.getTimestamp());
            }
        });
        this.migrations = result;
    }

    private Set<Migration> initSchemaMigrations(MigrationNode migration) {
        Set<Migration> result = new HashSet<>();
        // Init schema migrations
        for (SchemaMigrationNode sm : migration.getSchemaMigrations()) {
            if (sm instanceof SchemaMigrationNode.TypeAddedNode) {
                result.add(new MigrationInfo.TypeAdded((SchemaMigrationNode.TypeAddedNode) sm));
            } else if (sm instanceof SchemaMigrationNode.TypeNameChangedNode) {
                result.add(new MigrationInfo.TypeNameChanged((SchemaMigrationNode.TypeNameChangedNode) sm));
            } else {
                log.error("Unknown schema migration: " + sm.getClass());
            }
        }
        // Init type migrations
        for (TypeMigrationNode tm : migration.getTypeMigrations()) {
            if (tm instanceof TypeMigrationNode.FieldAddedNode) {
                result.add(new MigrationInfo.FieldAdded((TypeMigrationNode.FieldAddedNode) tm));
            } else if (tm instanceof TypeMigrationNode.FieldTypeChangedNode) {
                result.add(new MigrationInfo.FieldTypeChanged((TypeMigrationNode.FieldTypeChangedNode) tm));
//            } else if (tm instanceof TypeMigrationNode.FieldOrderChangedNode) {
//                // Not used. see cz.caver.workspace.example.FieldOrder
//                result.add(new MigrationInfo.FieldOrderChanged((TypeMigrationNode.FieldOrderChangedNode) tm));
            } else {
                log.error("Unknown type migration: " + tm.getClass());
            }
        }
        return result;
    }

    private List<MemberInfo> initMembers(Collection<MemberNode> members) {
        // Use platform classloader
        ClassLoader cl = Lookup.getDefault().lookup(ClassLoader.class);
        // Get member instances
        Map<String, MemberNode> entriesByName = new HashMap<>();
        Map<String, MemberInfo> membersByType = new HashMap<>();
        for (MemberNode member : members) {
            try {
                Class<?> memberType = cl.loadClass(member.getType());
                String topComponentID = member.getTopComponentId();
                Object memberInstance;
                if (topComponentID != null && topComponentID.isEmpty() == false) {
                    // Member is TopComponent
                    memberInstance = findTopComponent(topComponentID);
                } else {
                    // Member is ServiceProvider
                    memberInstance = Lookup.getDefault().lookup(memberType);
                }
                if (memberInstance != null) {
                    MemberInfo info = new MemberInfo(member.getUUID(), memberInstance, member.getPriority());
                    entriesByName.put(info.getTypeName(), member);
                    membersByType.put(member.getType(), info);
                } else {
                    log.error("Could not find workspace member instance " + member.getType());
                }
            } catch (ClassNotFoundException ex) {
                log.error(ex);
            }
        }
        // Set dependencies of members
        for (MemberInfo member : membersByType.values()) {
            MemberNode entry = entriesByName.get(member.getTypeName());
            for (String dependencyType : entry.getDependencies()) {
                MemberInfo dependency = membersByType.get(dependencyType);
                if (dependency == null) {
                    log.error("Could not find dependency " + dependencyType + " of " + member.getType()
                            + ". Wrong class name in annotation or refactoring?");
                } else {
                    member.addDependency(dependency);
                }
            }
        }
        // Resolve dependencies between members
        DependencyResolver resolver = new DependencyResolver();
        for (MemberInfo member : membersByType.values()) {
            resolver.addWorkspaceMember(member);
        }
        try {
            return resolver.resolve();
        } catch (CircularDependencyException ex) {
            log.error("Error resolving dependencies", ex);
        }
        return Collections.emptyList();
    }

    private TopComponent findTopComponent(final String topComponentID) {
        // Create and run task
        FutureTask<TopComponent> findTask = new FutureTask<>(new Callable<TopComponent>() {
            @Override
            public TopComponent call() throws Exception {
                return WindowManager.getDefault().findTopComponent(topComponentID);
            }
        });
        EventQueue.invokeLater(findTask);
        try {
            // Wait to finish and retrieve result
            return findTask.get();
        } catch (InterruptedException | ExecutionException ex) {
            log.error("Error finding top component: " + topComponentID + "." + ex.getMessage());
            return null;
        }
    }

    private ReflectionProvider buildReflectionProvider() {
        PersistentFieldKeySorter sorter = new PersistentFieldKeySorter();
        for (TypeInfo object : types.values()) {
            sorter.registerFieldOrder(object.getType(), object.getFieldOrder());
        }
        return new PureJavaReflectionProvider(new FieldDictionary(sorter));
    }

    public WorkspaceMeta buildMetadata() throws SecurityException {
        Set<TypeMeta> typesMetadata = buildTypeMetadata(types.values());
        // Debug
        /*Calendar calendar = Calendar.getInstance();
        calendar.set(2014, 0, 30);*/
        return new WorkspaceMeta(timestamp, typesMetadata);
    }

    public MembersMeta buildMembersMetadata() {
        Set<MemberMeta> result = new HashSet<>();
        for (MemberInfo member : members) {
            result.add(new MemberMeta(member));
        }
        return new MembersMeta(result);
    }

    public Set<TypeMeta> buildTypeMetadata(Collection<TypeInfo> types) {
        Map<String, TypeMeta> typesByType = new HashMap<>();
        Map<String, Class<?>> classes = new HashMap<>();
        for (TypeInfo object : types) {
            Class<?> type = object.getType();
            classes.put(type.getName(), type);
            // Register fields
            List<FieldMeta> fields = new ArrayList<>();
            List<Field> fieldTypes = WorkspaceUtils.getSerializableFields(type);
            Map<String, Field> fieldsByName = new HashMap<>();
            for (Field f : fieldTypes) {
                fieldsByName.put(f.getName(), f);
            }
            for (String name : object.getFieldOrder()) {
                Field field = fieldsByName.get(name);
                String alias = field.getAnnotation(XStreamAlias.class).value();
                fields.add(new FieldMeta(alias, field.getType()));
            }
            // Register type
            // TODO set type alias as name
            typesByType.put(type.getName(), new TypeMeta(object.getUUID(), type.getName(), type, fields));
        }
        for (TypeMeta type : typesByType.values()) {
            Class<?> typeClass = classes.get(type.getType());
            // Set type kind
            if (typeClass.isInterface()) {
                type.setKind(TypeKind.INTERFACE);
            } else if (typeClass.isEnum()) {
                type.setKind(TypeKind.ENUM);
            } else {
                type.setKind(TypeKind.CLASS);
            }
            // Set link to superclass
            Class<?> superclass = typeClass.getSuperclass();
            if (superclass != null) {
                TypeMeta superclassType = typesByType.get(superclass.getName());
                type.setSuperclass(superclassType);
            }
            // Set links to interfaces
            for (Class<?> iface : typeClass.getInterfaces()) {
                TypeMeta ifaceType = typesByType.get(iface.getName());
                if (ifaceType != null) {
                    type.addInterface(ifaceType);
                }
            }
        }
        return new HashSet<>(typesByType.values());
    }

    public Collection<TypeInfo> getWorkspaceTypes() {
        return Collections.unmodifiableCollection(types.values());
    }

    public List<MigrationInfo> getWorkspaceMigrations() {
        return Collections.unmodifiableList(migrations);
    }

    public Collection<MemberInfo> getWorkspaceMembers() {
        return Collections.unmodifiableCollection(members);
    }

    public UUID getWorkspaceObjectUUID(Class<?> type) {
        TypeInfo info = types.getBySecond(type);
        return (info != null) ? info.getUUID() : null;
    }

    public boolean isWorkspaceObject(Class<?> type) {
        return types.containsSecondKey(type);
    }

    private static class MemberWorkspaceListener implements WorkspaceListener {

        private MemberInfo member;

        public MemberWorkspaceListener(MemberInfo member) {
            this.member = member;
        }

        public UUID getUUID() {
            return member.getUUID();
        }

        public String getDeprecatedMemberId() {
            return member.getType().toString();
        }

        @Override
        public Object save(SaveContext context) throws Exception {
            return member.asWorkspaceListener().save(context);
        }

        @Override
        public void load(Object data, LoadContext context) throws Exception {
            member.asWorkspaceListener().load(data, context);
        }

        @Override
        public String toString() {
            return member.getTypeName();
        }

    }

}
