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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.swing.JOptionPane;
import javax.xml.bind.DataBindingException;
import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.transform.stream.StreamSource;
import org.apache.commons.io.FileUtils;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.StatusDisplayer;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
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
    private List<WorkspaceListener> workspaceListeners = new ArrayList<>();
    private List<WorkspaceStateListener> stateListeners = new ArrayList<>();
    private List<WorkspaceDataListener> dataListeners = new ArrayList<>();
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
    private boolean includeInput;
    private boolean saveInProgress;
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
        this.includeInput = includeInput;
        workspaceTempDir = null;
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
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    /**
     * Get standard directories to search for PDB files
     */
    private List<File> getStandardSearchDirectories() {
        List<File> dirs = new ArrayList<>();

        // User home and nmanalyst directories
        File userHome = new File(System.getProperty("user.home"));
        dirs.add(userHome);
        dirs.add(new File(userHome, "nmanalyst"));
        dirs.add(new File(userHome, "nmanalyst/caver3"));

        // Application data directory
        String caverHomeDir = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        if (caverHomeDir != null) {
            dirs.add(new File(caverHomeDir));
            dirs.add(new File(caverHomeDir, "import"));
        }

        // Platform-specific directories
        if (isWindowsOS()) {
            dirs.add(new File("C:\\nmanalyst"));
            dirs.add(new File("C:\\nmanalyst\\caver3"));
        } else {
            dirs.add(new File("/Users/" + System.getProperty("user.name") + "/Documents/nmanalyst"));
        }

        return dirs;
    }

    /**
     * Finds the original PDB file with improved error handling.
     */
    private File findOriginalPdbFile(String structureName) {
        log.info("Finding original PDB file for " + structureName);

        // First check if we have an embedded PDB in the workspace data
        File extraDataDir = new File(workspaceTempDir, "extra");
        if (extraDataDir.exists()) {
            // Look for LoaderController directory
            File loaderDir = new File(extraDataDir, "LoaderController");
            if (loaderDir.exists()) {
                File embeddedPdb = findPdbFileInDirectory(loaderDir, structureName + ".pdb", 2);
                if (embeddedPdb != null) {
                    log.info("Found embedded PDB file: " + embeddedPdb.getAbsolutePath());
                    return embeddedPdb;
                }
            }
        }

        // Look in standard locations with safer search
        List<File> standardDirs = getStandardSearchDirectories();
        String pdbFileName = structureName + ".pdb";

        for (File dir : standardDirs) {
            if (!dir.exists() || !dir.isDirectory()) {
                continue;
            }

            // Look for direct match first (fastest)
            File directMatch = new File(dir, pdbFileName);
            if (directMatch.exists() && directMatch.isFile()) {
                log.info("Found PDB file directly: " + directMatch.getAbsolutePath());
                return directMatch;
            }

            // Try safe recursive search with limited depth
            File foundPdb = findPdbFileInDirectory(dir, pdbFileName, 2);
            if (foundPdb != null) {
                log.info("Found PDB file in directory: " + foundPdb.getAbsolutePath());
                return foundPdb;
            }
        }

        log.warn("Could not find original PDB file for " + structureName);
        return null;
    }

    /**
     * Safer recursive file search that handles access errors.
     */
    private File findPdbFileInDirectory(File directory, String fileName, int maxDepth) {
        if (directory == null || !directory.exists() || !directory.isDirectory() || maxDepth < 0) {
            return null;
        }

        // Check for the file in current directory
        File target = new File(directory, fileName);
        if (target.exists() && target.isFile()) {
            return target;
        }

        // Stop recursion if we've reached max depth
        if (maxDepth == 0) {
            return null;
        }

        // Skip these problematic directories to avoid access issues
        Set<String> skipDirs = new HashSet<>(Arrays.asList(
                "Application Data", "AppData", "Program Files", "Windows", "System32",
                "ProgramData", "System Volume Information", "$Recycle.Bin", "$WINDOWS.~BT",
                "OneDriveTemp", ".vscode", "node_modules", ".git"
        ));

        // Search subdirectories with error handling
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                // Skip problematic directories
                if (skipDirs.contains(subdir.getName())) {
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
        // progress handle for the workspace saving thread is created
        ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Opening workspace from file " + file.getPath() + "...", this::cancelTask);

        // create workspace loading thread
        Runnable run = () -> {
            ph.start();
            if (file.exists() == false) {
                JOptionPane.showMessageDialog(null, "Opening workspace from file " + file.getPath() + " failed. File does not exist!");
                return;
            }
            // load file
            if (!WorkspaceControllerImpl.this.load(file)) {
                JOptionPane.showMessageDialog(null, "Opening workspace from file " + file.getPath() + " failed. File may be corrupted!");
            }
        };

        // create loading task and run it
        task = rp.create(run);
        task.addTaskListener(t -> {
            EventQueue.invokeLater(() -> {
                StatusDisplayer.getDefault()
                        .setStatusText("Workspace opened from file " + file.getPath() + ".");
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
        workspaceTempDir = null;
        try {
            // delete temp directory (if exists) and make it
            workspaceTempDir = Files.createTempDirectory(TEMPORARY_DIR_PREFIX).toFile();
            if (workspaceTempDir.exists()) {
                FileUtils.deleteDirectory(workspaceTempDir);
            }
            workspaceTempDir.mkdirs();

            // set target file names
            File stateFile = new File(workspaceTempDir, STATE_FILE_NAME);
            File stateMetaFile = new File(workspaceTempDir, STATE_META_FILE_NAME);
            File dataZip = new File(workspaceTempDir, DATA_ZIP_NAME);
            File extraZip = new File(workspaceTempDir, EXTRA_ZIP_NAME);

            // extract CWS file
            ZipUtils.unzip(file, workspaceTempDir);

            // fire load started event
            fireLoadStarted();

            // load CAVER 3 results if present
            if (dataZip.exists()) {
                File caver3Dir = new File((String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR), CAVER_3_DIR);
                ZipUtils.unzip(dataZip, caver3Dir);
                dataZip.delete();
            }

            // load extra data
            loadExtraData(extraZip);

            // read state
            Map<String, Object> state = readState(stateFile, stateMetaFile);
            // load workspace state
            loadState(state);

            // load successful
            log.info("Workspace successfully loaded from " + file);
            return true;
        } catch (Exception ex) {
            reportException(ex);
            return false;
        } finally {
            if (workspaceTempDir != null) {
                FileUtilities.delete(workspaceTempDir, true);
                workspaceTempDir = null;
            }
            fireLoadFinished();
        }
    }

    private File loadExtraData(File extraZip) throws Exception {
        File extraTempDir = null;
        if (extraZip.exists()) {
            extraTempDir = createTempDirectory(workspaceTempDir, "extra");
            ZipUtils.unzip(extraZip, extraTempDir);
            extraZip.delete();
            // Let modules process their files and then delete extra folder
            List<File> subDirs = Arrays.asList(extraTempDir.listFiles());
            for (WorkspaceDataListener listener : dataListeners) {
                // TODO: module dir name to UUID
                File memberDir = new File(extraTempDir, listener.getClass().getSimpleName());
                int index = subDirs.indexOf(memberDir);
                if (index >= 0) {
                    listener.loadExtraData(subDirs.get(index));
                }
            }
            FileUtilities.delete(extraTempDir, true);
        }
        return extraTempDir;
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

    private void loadState(Map<String, Object> state) throws Exception {
        LoadContext context = new LoadContext();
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

    @Override
    public boolean isSaveInProgress() {
        return saveInProgress;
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

    public void initWorkspace() {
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
