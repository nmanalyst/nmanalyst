package com.caversoft.loader;

import com.caversoft.configuration.Configuration;
import com.caversoft.console.Console;
import com.caversoft.core.gui.dialog.AbstractDialog;
import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.core.utilities.CompletionUtils;
import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.loader.amber.AmberStructureLoader;
import com.caversoft.loader.charmm.CHARMMStructureLoader;
import com.caversoft.loader.command.FetchCommand;
import com.caversoft.loader.command.LoadCommand;
import com.caversoft.loader.exception.StructureIdException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.exception.UnknownStructureFormatException;
import com.caversoft.loader.gromacs.GromacsStructureLoader;
import com.caversoft.loader.gui.WorkspaceFileNotFoundDialog;
import com.caversoft.loader.gui.dynamics.TrimmedAtomsNotificationDialog;
import com.caversoft.loader.gui.options.LoaderOptionsPanelController;
import com.caversoft.loader.mmcif.MMCIFStructureDownloader;
import com.caversoft.loader.mmcif.MMCIFStructureFileFilter;
import com.caversoft.loader.mmcif.MMCIFStructureLoader;
import com.caversoft.loader.mol.MOLStructureFileFilter;
import com.caversoft.loader.mol.MOLStructureLoader;
import com.caversoft.loader.mol2.MOL2StructureFileFilter;
import com.caversoft.loader.mol2.MOL2StructureLoader;
import com.caversoft.loader.pdb.PDBStructureDownloader;
import com.caversoft.loader.pdb.PDBStructureExporter;
import com.caversoft.loader.pdb.PDBStructureFileFilter;
import com.caversoft.loader.pdb.PDBStructureLoader;
import com.caversoft.loader.pdb.PDBStructureLoader3DM;
import com.caversoft.loader.pdbx.PDBXStructureFileFilter;
import com.caversoft.loader.pdbx.PDBXStructureLoader;
import com.caversoft.loader.pqr.PQRReader;
import com.caversoft.loader.pqr.PQRStructureFileFilter;
import com.caversoft.loader.pqr.PQRStructureLoader;
import com.caversoft.loader.sdf.SDFStructureFileFilter;
import com.caversoft.loader.sdf.SDFStructureLoader;
import com.caversoft.loader.util.PathSanitizer;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.exception.StructureInconsistenceException;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.WorkspaceDataListener;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.awt.EventQueue;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.tascalate.concurrent.DependentPromise;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.mutable.MutableObject;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;
import org.openide.util.lookup.ServiceProviders;
import cz.caver.workspace.ExtraDataSourceRegistry;
import java.util.LinkedHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Controller for the loader module.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProviders({
    @ServiceProvider(service = LoaderController.class),
    @ServiceProvider(service = ExtraDataSourceRegistry.class)
})
@WorkspaceMember(uuid = "642fdd8a-4eed-4820-bad1-c81a0992483c")
public class LoaderController implements StructureListener, WorkspaceListener, WorkspaceDataListener, ExtraDataSourceRegistry {

    public static final int NO_SNAPSHOT_LIMIT = -1;

    private Log log = new Log(LoaderController.class);

    private Configuration configuration;
    private WorkspaceController workspaceController;
    private StructureController structureController;
    private StructureColorController structureColorController;
    /**
     * Dynamics loaders that were used to load a dynamics. A dynamics loader may
     * use system resources, e.g., opened files, that should be closed after
     * structure removal.
     */
    private Map<File, DynamicsLoader> notLoadedDynamicsLoaders = new HashMap<>();
    private Map<Structure, DynamicsLoader> dynamicsLoaders = new HashMap<>();
    /**
     * Support for saving and loading of dynamic structures with user extension.
     */
    private Map<File, StructureFileFormat> notLoadedDynamicsFormats = new HashMap<>();
    private Map<Structure, StructureFileFormat> dynamicsFormats = new HashMap<>();
    /**
     * Request processor.
     */
    private RequestProcessor rp = new RequestProcessor("CA-Loader-Controller", 1, true);
    /**
     * Modified sources that could be obtained while loading extra data.
     */
    private List<List<File>> modifiedSources;

    // Registry map
    private final Map<String, File> extraDataSourceRegistry = new ConcurrentHashMap<>();

    @Override
    public void registerExtraSources(Map<String, File> sourceMap) {
        if (sourceMap != null) {
            log.info("Registering " + sourceMap.size() + " source(s) found in EXTRA data.");
            extraDataSourceRegistry.putAll(sourceMap);
            // Log registered sources for debugging
            sourceMap.forEach((name, file) -> log.debug("  Registered EXTRA source: [" + name + "] -> [" + (file != null ? file.getAbsolutePath() : "null") + "]"));
        } else {
            log.warn("registerExtraSources called with null map.");
        }
    }

    @Override
    public Optional<File> getRegisteredExtraSource(String structureName) {
        return Optional.ofNullable(extraDataSourceRegistry.get(structureName));
    }

    @Override
    public void clearRegistry() {
        log.info("Clearing LoaderController's extra data source registry.");
        extraDataSourceRegistry.clear();
    }

    public LoaderController() {
        Console console = Lookup.getDefault().lookup(Console.class);

        // load command is registered
        console.addCommand(new LoadCommand());
        console.addCommand(new FetchCommand());
        console.addCommand(new FetchCommand("download"));
        //console.addCommand(new ImportTunnelsCommand());

        configuration = Lookup.getDefault().lookup(Configuration.class);
        workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
        structureController = Lookup.getDefault().lookup(StructureController.class);
        structureColorController = Lookup.getDefault().lookup(StructureColorController.class);

        structureController.addStructureListener(this);
    }

    public Promise<List<Structure>> loadStructureFromPDB(File file) {
        return loadStructure(file, StructureFileFormat.PDB);
    }

    private List<Structure> loadStructureSync(File file) throws StructureLoaderException {
        StructureFileFormat format = determineFileFormat(file);
        return loadStructureSync(file, format);
    }

    private List<Structure> loadStructureSync(File file, StructureFileFormat format) throws StructureLoaderException {
        try {
            return loadStructure(file, format).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }

    public Promise<List<Structure>> loadStructure(File file) throws UnknownStructureFormatException {
        StructureFileFormat format = determineFileFormat(file);
        return loadStructure(file, format);
    }

    public Promise<List<Structure>> loadStructure(File file, StructureFileFormat format) {
        StructureLoader loader = createStructureLoader(format);

        ProgressHandle ph = ProgressHandleFactory.createHandle("", loader::cancel);

        CompletableFuture<List<Structure>> loaded = new CompletableFuture<>();

        loader.addStructureLoaderListener(new StructureLoaderListener() {
            @Override
            public void structureLoaded(StructureLoaderEvent e) {
                // complete loaded future
                loaded.complete(e.getStructures());
            }

            @Override
            public void structureLoadingFailed(StructureLoaderEvent e) {
                ph.finish();
                // complete loaded future exceptionally
                loaded.completeExceptionally(e.getCause());
                // handle failure
                String message = null;
                Throwable cause = e.getCause();
                if (cause instanceof InterruptedException) {
                    // cancelled
                    return;
                } else if (cause instanceof Exception) {
                    if (cause instanceof StructureLoaderException || cause instanceof IOException) {
                        message = String.format("Loading of structure file %s failed.\n"
                                + "Could not open specified file",
                                e.getTopology().getPath());
                    }
                }
                if (message == null) {
                    message = String.format("Loading of structure file %s failed.\nSee application log for more details",
                            e.getTopology().getPath());
                }
                log.error(message, cause);
                LoaderTasks.showErrorDialog(message);
            }
        });

        // files are loaded
        ph.setDisplayName("Loading structure file " + file.getName() + "...");
        ph.start();

        loader.loadStructure(file);

        return Promises.from(loaded)
                .whenComplete((structures, ex) -> {
                    if (structures != null) {
                        addStructuresAsync(structures, ph);
                    }
                });
    }

    private DynamicsResult loadDynamicsFromPDBSync(File file) throws StructureLoaderException {
        return loadDynamicsSync(file, null, StructureFileFormat.PDB, NO_SNAPSHOT_LIMIT);
    }

    private DynamicsResult loadDynamicsSync(File topology, File[] trajectoryFiles, StructureFileFormat format)
            throws StructureLoaderException {
        return loadDynamicsSync(topology, trajectoryFiles, format, NO_SNAPSHOT_LIMIT);
    }

    private DynamicsResult loadDynamicsSync(File topology, File[] trajectoryFiles, StructureFileFormat format, int snapshotLimit)
            throws StructureLoaderException {
        try {
            return loadDynamics(topology, trajectoryFiles, format, snapshotLimit).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }

    public Promise<DynamicsResult> loadDynamicsFromPDB(File file) {
        return loadDynamics(file, null, StructureFileFormat.PDB, NO_SNAPSHOT_LIMIT);
    }

    // TODO currently, only PDB is supported, uncomment when needed
//    public Future<DynamicsResult> loadDynamics(File file, StructureFileFormat format) {
//        return loadDynamics(file, format, NO_SNAPSHOT_LIMIT);
//    }
    // TODO currently, only PDB is supported, uncomment when needed
//    public Future<DynamicsResult> loadDynamics(File file, StructureFileFormat format, int snapshotLimit) {
//        return loadDynamics(file, null, format, snapshotLimit);
//    }
    public Promise<DynamicsResult> loadDynamics(File topology, File[] trajectoryFiles, StructureFileFormat format) {
        return loadDynamics(topology, trajectoryFiles, format, NO_SNAPSHOT_LIMIT);
    }

    public Promise<DynamicsResult> loadDynamics(File topology, File[] trajectoryFiles, StructureFileFormat format, int snapshotLimit) {
        DynamicsLoader loader = createDynamicsLoader(format);

        notLoadedDynamicsFormats.put(topology, format);
        notLoadedDynamicsLoaders.put(topology, loader);

        ProgressHandle ph = ProgressHandleFactory.createHandle("", loader::cancel);

        CompletableFuture<Structure> loaded = new CompletableFuture<>();

        loader.addStructureLoaderListener(new StructureLoaderListener() {
            @Override
            public void structureLoaded(StructureLoaderEvent e) {
                // complete loaded future
                loaded.complete(e.getStructure());
                // notify user about possible trimmed atoms
                EventQueue.invokeLater(() -> {
                    if (LoaderOptionsPanelController.getNotifyMissingCoordinates()) {
                        if (e.getTrimmedAtoms() > 0 && e.getTrajectoryFiles().length > 0) {
                            String message = String.format(
                                    "<html>Atoms (%d) were trimmed from %s.<br>These atoms were not present in %s.",
                                    e.getTrimmedAtoms(), e.getTopology().getName(), e.getTrajectoryFiles()[0].getName());
                            TrimmedAtomsNotificationDialog dialog = new TrimmedAtomsNotificationDialog(message);
                            dialog.setVisible(true);
                            // remember notification status
                            LoaderOptionsPanelController.setNotifyMissingCoordinates(!dialog.isDoNotShowAgain());
                        }
                    }
                });
            }

            @Override
            public void structureLoadingFailed(StructureLoaderEvent e) {
                ph.finish();
                // complete loaded future exceptionally
                loaded.completeExceptionally(e.getCause());
                // handle failure
                String message = null;
                Throwable cause = e.getCause();
                if (cause instanceof Exception) {
                    Exception ex = (Exception) cause;
                    if (cause instanceof InterruptedException) {
                        // cancelled
                        return;
                    } else if (cause instanceof StructureLoaderException || cause instanceof IOException) {
                        message = String.format("Loading of structure file %s failed.\n"
                                + "Could not open specified file or the file is not a valid %s file!",
                                e.getTopology().getPath(), format.getName());
                    } else if (ex instanceof StructureInconsistenceException) {
                        // structure is inconsistent
                        message = String.format("Loading of structure file %s failed.\n%s",
                                e.getTopology().getPath(), StringUtils.defaultIfBlank(ex.getMessage(), ""));
                    }
                }
                if (message == null) {
                    message = String.format("Loading of structure file %s failed.\nSee application log for more details",
                            e.getTopology().getPath());
                }
                log.error(message, cause);
                LoaderTasks.showErrorDialog(message);
            }
        });

        // files are loaded
        ph.setDisplayName("Loading structure file " + topology.getName() + "...");
        ph.start();

        Future<DynamicsResult> result;
        if (trajectoryFiles != null && trajectoryFiles.length > 0) {
            result = loader.loadDynamics(topology, trajectoryFiles, snapshotLimit);
        } else {
            result = loader.loadDynamics(topology, snapshotLimit);
        }

        return Promises.from(loaded)
                .thenApply(structure -> {
                    try {
                        DynamicsResult dr = result.get();
                        addStructuresAsync(Collections.singletonList(dr.getStructure()), ph);
                        return dr;
                    } catch (InterruptedException | ExecutionException ex) {
                        // loaded completed normally, i.e., no cancellation nor error
                        throw new CompletionException(ex);
                    }
                });
    }

    private void addStructuresAsync(List<Structure> structures, ProgressHandle ph) {
        // loaded structures from the file are added to the controller
        for (Structure s : structures) {
            if (Thread.interrupted()) {
                // cancelled
                break;
            }
            try {
                // start structure addition on EDT, but wait in worker thread
                MutableObject<Promise<?>> added = new MutableObject<>();
                EventQueue.invokeAndWait(() -> {
                    Promise<?> f = structureController.addStructures(Collections.singletonList(s), ph);
                    added.setValue(f);
                });
                // wait structure addition
                added.getValue().get();
                // wait (let user interact) before next structure is added
                Thread.sleep(100);
            } catch (InterruptedException ex) {
                // cancelled
                break;
            } catch (ExecutionException | InvocationTargetException ex) {
                // unexpected, log only
                log.error("Adding structure(s) failed", ex.getCause());
            }
        }
        ph.finish();
    }

    private StructureFileFormat determineFileFormat(File file) throws UnknownStructureFormatException {
        StructureFileFormat format;

        if (new PDBStructureFileFilter().accept(file)) {
            if (PDBStructureLoader3DM.is3DMFormat(file)) {
                format = StructureFileFormat.PDB3DM;
            } else if (PQRReader.isPQRFileFormat(file)) {
                format = StructureFileFormat.PQR;
            } else {
                format = StructureFileFormat.PDB;
            }
        } else if (new PQRStructureFileFilter().accept(file)) {
            format = StructureFileFormat.PQR;
        } else if (new MOLStructureFileFilter().accept(file)) {
            format = StructureFileFormat.MOL;
        } else if (new MOL2StructureFileFilter().accept(file)) {
            format = StructureFileFormat.MOL2;
        } else if (new PDBXStructureFileFilter().accept(file)) {
            format = StructureFileFormat.PDBX;
        } else if (new MMCIFStructureFileFilter().accept(file)) {
            format = StructureFileFormat.MMCIF;
        } else if (new SDFStructureFileFilter().accept(file)) {
            format = StructureFileFormat.SDF;
        } else {
            throw new UnknownStructureFormatException("uknown structure file format " + file);
        }

        return format;
    }

    private StructureLoader createStructureLoader(StructureFileFormat format) {
        switch (format) {
            case PDB:
                return new PDBStructureLoader();
            case PDBX:
                return new PDBXStructureLoader();
            case PDB3DM:
                return new PDBStructureLoader3DM();
            case PQR:
                return new PQRStructureLoader();
            case MOL:
                return new MOLStructureLoader();
            case MOL2:
                return new MOL2StructureLoader();
            case SDF:
                return new SDFStructureLoader();
            case MMCIF:
                return new MMCIFStructureLoader();
            default:
                throw new IllegalArgumentException("unknown structure file format " + format);
        }
    }

    private DynamicsLoader createDynamicsLoader(StructureFileFormat format) {
        switch (format) {
            case PDB:
                return new PDBStructureLoader();
            case AMBER:
                return new AmberStructureLoader();
            case GROMACS:
                return new GromacsStructureLoader();
            case CHARMM:
                return new CHARMMStructureLoader();
            default:
                throw new IllegalArgumentException("unknown structure file format " + format);
        }
    }

    /*
     * Structure downloading
     */
    public Promise<Structure> downloadStructure(String structureId, boolean obsolete, boolean load, File dir) {
        // assemble download chain
        DependentPromise<StructureFile> download
                = // try to download PDB
                downloadStructurePDB(structureId, obsolete, dir)
                        .handleAsync((sf, t) -> {
                            if (t != null) {
                                Throwable cause = t.getCause();
                                if (cause != null && cause instanceof StructureIdException) {
                                    // PDB not found, try to download MMCIF, see 5VYC
                                    return downloadStructureCIF(structureId, dir);
                                } else {
                                    // other error, return failed
                                    return Promises.<StructureFile>failure(cause);
                                }
                            } else {
                                return Promises.success(sf);
                            }
                        }, rp, true)
                        .thenComposeAsync(s -> s, rp, true);

        // assemble load chain
        Promise<Structure> downloadThenLoad;
        if (load) {
            downloadThenLoad = download.thenApplyAsync(
                    CompletionUtils.wrapThrowableFunction(sf -> {
                        // TODO replace loadStructureSync with async
                        return loadStructureSync(sf.file, sf.format).get(0);
                    }), rp, true);
        } else {
            downloadThenLoad = download.thenApply(sf -> null, true);
        }

        return downloadThenLoad;
    }

    private static class StructureFile {

        File file;
        StructureFileFormat format;

        public StructureFile(File file, StructureFileFormat format) {
            this.file = file;
            this.format = format;
        }

    }

    private DependentPromise<StructureFile> downloadStructurePDB(String structureId, boolean obsolete, File dir) {
        return downloadStructure(structureId, obsolete, new File(dir, structureId + ".pdb"), StructureFileFormat.PDB);
    }

    private DependentPromise<StructureFile> downloadStructureCIF(String structureId, File dir) {
        return downloadStructure(structureId, false, new File(dir, structureId + ".cif"), StructureFileFormat.MMCIF);
    }

    private DependentPromise<StructureFile> downloadStructure(String structureId, boolean obsolete, File file, StructureFileFormat format) {
        // start structure download
        return newStructureDownloader(format, obsolete)
                .downloadStructure(structureId, file)
                .dependent() // enable recursive cancellation
                .thenApplyAsync(f -> new StructureFile(f, format), rp, true);
    }

    private StructureDownloader newStructureDownloader(StructureFileFormat format, boolean obsolete) {
        switch (format) {
            case PDB:
                return new PDBStructureDownloader(obsolete);
            case MMCIF:
                return new MMCIFStructureDownloader();
            default:
                throw new IllegalArgumentException("unknown structure file format " + format);
        }
    }

    /*
     * Other implementation and utility methods
     */
    @Override
    public void structureAdded(StructureEvent e) {
        // reference dynamics loaders by structures they loaded
        Structure structure = e.getStructure();
        DynamicsLoader loader = notLoadedDynamicsLoaders.remove(structure.getTopologySource());
        if (loader != null) {
            StructureFileFormat format = notLoadedDynamicsFormats.get(structure.getTopologySource());
            dynamicsFormats.put(structure, format);
            dynamicsLoaders.put(structure, loader);
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        // remove format if stored
        dynamicsFormats.remove(e.getStructure());
        // free resources used by dynamics loaders
        DynamicsLoader loader = dynamicsLoaders.remove(e.getStructure());
        if (loader != null) {
            try {
                loader.close();
            } catch (Exception ex) {
                log.error("Closing loader failed: " + ex.getMessage());
            }
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // nothing
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        Map<StorableStructure, StructureFileFormat> storables = new HashMap<>();

        for (Structure structure : structureController.getStructures()) {
            StorableStructure storable = new StorableStructure();

            // AMBER, GROMACS, CHARMM
            if (structure.getTopologySource() != null) {
                storable.topologyFile = structure.getTopologySource();
                storable.sources = LoaderUtils.getTrajectoryFiles(structure.getSources());
            } else { // PDB files
                storable.sources = structure.getSources();
            }

            // structures that were created from selection for example
            if (structure.isInternallyModified() && structure.getSources().isEmpty()) {
                String caverDir = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
                File file = FileUtilities.getSafeFile(caverDir, structure.getName() + ".pdb");

                PDBStructureExporter exporter = new PDBStructureExporter();
                exporter.exportStructure(structure, file);

                storable.sources = new ArrayList<>();
                storable.sources.add(file);
            }

            storable.name = structure.getName();
            storable.curFrame = structure.getCurrentFrame();
            storable.active = structureController.isActive(structure);

            // add storable structure into save context
            context.addStorable(structure, storable);

            storables.put(storable, dynamicsFormats.get(structure));
        }

        return storables;
    }

    // --- load Method (Final Robust Version) ---
    @Override
    @SuppressWarnings("unchecked")
    public void load(Object data, LoadContext context) throws Exception {
        log.info("LoaderController.load: Starting structure loading from workspace.");
        Map<StorableStructure, StructureFileFormat> storables;
        String mapTypeInfo;

        // --- Determine Map Type and Log ---
        if (data instanceof List<?>) {
            List<StorableStructure> woFormats = (List<StorableStructure>) data;
            storables = new HashMap<>();
            for (StorableStructure storable : woFormats) {
                storables.put(storable, null);
            }
            mapTypeInfo = "List (converted to HashMap)";
            log.warn("LoaderController.load: Received legacy List data...");
        } else if (data instanceof Map<?, ?>) {
            try {
                storables = (Map<StorableStructure, StructureFileFormat>) data;
                mapTypeInfo = data.getClass().getName();
                log.info("LoaderController.load: Received StorableStructure map of type: " + mapTypeInfo);
                if (!(data instanceof LinkedHashMap)) {
                    log.warn("... Iteration order NOT guaranteed by map type.");
                } else {
                    log.info("... Iteration order SHOULD BE preserved by map type.");
                }
            } catch (ClassCastException e) {
                log.error("LoaderController.load: Failed to cast received data to Map<StorableStructure, StructureFileFormat>", e);
                throw e;
            }
        } else {
            log.error("LoaderController.load: Received unexpected data type: " + (data != null ? data.getClass().getName() : "null"));
            throw new IllegalArgumentException("Invalid data type received in LoaderController.load");
        }

        // --- Clear existing structures ---
        EventQueueUtils.invokeAndWait(() -> {
            log.info("LoaderController.load: Clearing existing structures (EDT).");
            if (structureController != null) {
                structureController.clearStructures();
                structureController.resetStructureIdCounter();
            } else {
                log.error("LoaderController.load: structureController is null, cannot clear structures!");
            }
        });

        // --- Placeholder Handling (Revised Call) ---
        log.info("LoaderController.load: Processing potential trajectory placeholders...");
        Set<StorableStructure> processedPlaceholders = new HashSet<>(); // Use Set for efficient removal later
        Set<StorableStructure> originalKeys = new HashSet<>(storables.keySet()); // Iterate over a copy

        for (StorableStructure ss_placeholder : originalKeys) {
            // Pass the context needed for adding objects
            if (handleTrajectoryPlaceholders(ss_placeholder, ss_placeholder.sources, context)) {
                log.info("LoaderController.load: Structure [" + ss_placeholder.name + "] handled by placeholder logic.");
                processedPlaceholders.add(ss_placeholder); // Add the original key object
            }
        }
        // Remove handled placeholders from the main map we will iterate over
        storables.keySet().removeAll(processedPlaceholders);
        log.info("LoaderController.load: Finished placeholder processing. " + processedPlaceholders.size() + " handled. " + storables.size() + " remaining for main loop.");

        // --- Main Loading Loop ---
        List<Structure> structuresToActivate = new ArrayList<>();
        AtomicInteger iterationCounter = new AtomicInteger(0);
        // Use LinkedHashSet to ensure consistent processing order *within this run*.
        Set<StorableStructure> keysToProcess = new LinkedHashSet<>(storables.keySet());

        log.info("LoaderController.load: Starting main loop over " + keysToProcess.size() + " remaining StorableStructure keys.");

        // REMOVED CrossPlatformWorkspaceManager lookup - LoaderController will not use it directly
        for (StorableStructure ss : keysToProcess) {
            int currentIteration = iterationCounter.incrementAndGet();
            String structureName = ss.name;
            if (structureName == null || structureName.trim().isEmpty()) {
                log.error("LoaderController.load: Iteration #" + currentIteration + ": Skipping StorableStructure with null or empty name. HashCode=" + System.identityHashCode(ss));
                continue;
            }
            log.info("LoaderController.load: Iteration #" + currentIteration + ". Processing StorableStructure: name=[" + structureName + "]");

            File topologyFileToLoad = null;
            String fileTypeAttempted = "pdb"; // Keep track of the type we tried to find

            // --- Find Topology File: Priority 1: Check Extra Data Registry ---
            Optional<File> extraSourceOpt = getRegisteredExtraSource(structureName); // Use the registry method
            if (extraSourceOpt.isPresent()) {
                topologyFileToLoad = extraSourceOpt.get();
                log.info("LoaderController.load: Iteration #" + currentIteration + ": Using DEFINITIVE source file for [" + structureName + "] from EXTRA data registry: [" + topologyFileToLoad.getAbsolutePath() + "]");
            } else {
                log.info("LoaderController.load: Iteration #" + currentIteration + ": No source found in EXTRA data registry for [" + structureName + "]. Trying WorkspaceManager resolution as fallback.");

                // --- Find Topology File: Priority 2: Fallback using StorableStructure.sources ---
                // This is less reliable, might point to old/non-existent paths on different machines
                log.warn("LoaderController.load: Iteration #" + currentIteration + ": No source found in EXTRA data registry for [" + structureName + "]. Attempting fallback using StorableStructure.sources.");
                if (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null) {
                    File firstSource = ss.sources.get(0);
                    // We SHOULD validate this path exists, but without CrossPlatformWorkspaceManager,
                    // a simple exists() check might fail across platforms.
                    log.warn("LoaderController.load: Iteration #" + currentIteration + ": Using fallback source path [" + firstSource.getAbsolutePath() + "] from StorableStructure for [" + structureName + "]. Path validity not guaranteed across platforms.");
                    // Basic check: Does it exist at all?
                    if (firstSource.exists()) {
                        topologyFileToLoad = firstSource;
                    } else {
                        log.error("LoaderController.load: Iteration #" + currentIteration + ": Fallback source path [" + firstSource.getAbsolutePath() + "] from StorableStructure does not exist. Cannot load [" + structureName + "].");
                        // Show file not found dialog, using the path from ss.sources
                        final String finalStructureName = structureName;
                        final String missingPath = firstSource.getAbsolutePath();
                        showGenericFileNotFoundDialog(finalStructureName, "topology file at " + missingPath);
                        continue; // Skip structure
                    }
                } else {
                    log.error("LoaderController.load: Iteration #" + currentIteration + ": No source found in EXTRA data registry AND StorableStructure.sources is empty/null for [" + structureName + "]. Cannot load.");
                    // Show file not found dialog, indicating general failure
                    final String finalStructureName = structureName;
                    showGenericFileNotFoundDialog(finalStructureName, "any topology file");
                    continue; // Skip structure
                }
            }

            // --- Find Topology File: Priority 3: Prompt User if Still Not Found ---
            if (topologyFileToLoad == null) {
                log.warn("LoaderController.load: Iteration #" + currentIteration + ": Automated checks failed to find topology file for [" + structureName + "]. Prompting user.");

                // Construct a representative missing file Set for the dialog
                Set<File> missingSet = new LinkedHashSet<>();
                String expectedFilename = structureName + "." + fileTypeAttempted; // Use the type we tried to find
                // Provide a hint path - maybe the first source from the storable object?
                String hintPath = (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null)
                        ? ss.sources.get(0).getParent() // Suggest the original parent directory
                        : workspaceController.getCaverHomeFolder().getAbsolutePath(); // Or just home dir
                missingSet.add(new File(hintPath, expectedFilename)); // Create a non-existent file obj as a hint

                Optional<File> userProvidedFile = showMissingSourceDialogOnEDT(structureName, missingSet);

                if (userProvidedFile.isPresent()) {
                    topologyFileToLoad = userProvidedFile.get();
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Using user-provided file for [" + structureName + "]: " + topologyFileToLoad.getAbsolutePath());
                } else {
                    log.error("LoaderController.load: Iteration #" + currentIteration + ": User cancelled or failed to provide missing topology file for [" + structureName + "]. Skipping this structure.");
                    continue; // Skip to next iteration
                }
            }

            // --- Structure Loading ---
            List<Structure> structuresLoadedInThisIteration = Collections.emptyList();
            log.info("LoaderController.load: Iteration #" + currentIteration + ": Attempting to load structure [" + structureName + "] from definitive file: " + topologyFileToLoad.getAbsolutePath());
            try {
                StructureFileFormat actualFormat = determineFileFormat(topologyFileToLoad);
                log.info("LoaderController.load: Iteration #" + currentIteration + ": Format of loaded file determined as " + actualFormat + ". Calling appropriate load method.");

                // Determine if dynamic based on the *original* format hint if available
                StructureFileFormat originalFormatHint = storables.get(ss);
                boolean isDynamic = (originalFormatHint == StructureFileFormat.AMBER
                        || originalFormatHint == StructureFileFormat.GROMACS
                        || originalFormatHint == StructureFileFormat.CHARMM
                        || (originalFormatHint == StructureFileFormat.PDB && ss.topologyFile == null && ss.sources != null && ss.sources.size() > 1) // Original PDB multi-file case
                        );

                if (isDynamic) {
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Detected DYNAMIC structure type for [" + structureName + "].");
                    // *** DYNAMIC LOADING LOGIC NEEDED HERE ***
                    // 1. Resolve Trajectory Files: Where are they? In 'extra'? In 'caver3' dir?
                    //    Need a reliable way to find files like .dcd, .xtc, etc., associated with topologyFileToLoad.
                    //    Perhaps CrossPlatformWorkspaceManager needs a resolveTrajectoryFiles method?
                    //    Or loadExtraData needs to register them?
                    log.error("LoaderController.load: Iteration #" + currentIteration + ": DYNAMIC loading from workspace is NOT YET FULLY IMPLEMENTED. Loading topology only as fallback.");
                    // Fallback: Load only topology for now
                    structuresLoadedInThisIteration = loadStructureSync(topologyFileToLoad, actualFormat);
                    // Actual implementation:
                    // File[] resolvedTrajectoryFiles = findTrajectoryFilesFor(topologyFileToLoad, structureName); // Implement this
                    // DynamicsResult dynamicsResult = loadDynamicsSync(topologyFileToLoad, resolvedTrajectoryFiles, actualFormat, NO_SNAPSHOT_LIMIT);
                    // if (dynamicsResult != null) structuresLoadedInThisIteration = Collections.singletonList(dynamicsResult.getStructure());

                } else {
                    // Static structure load
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Detected STATIC structure type for [" + structureName + "].");
                    structuresLoadedInThisIteration = loadStructureSync(topologyFileToLoad, actualFormat);
                }
                log.info("LoaderController.load: Iteration #" + currentIteration + ": Loading method returned " + structuresLoadedInThisIteration.size() + " structure(s).");

            } catch (Exception loadEx) {
                log.error("LoaderController.load: Iteration #" + currentIteration + ": Exception during structure loading for [" + structureName + "]", loadEx);
                structuresLoadedInThisIteration = Collections.emptyList();
            }

            // --- Process Loaded Structure(s) ---
            if (structuresLoadedInThisIteration.isEmpty()) {
                log.warn("LoaderController.load: Iteration #" + currentIteration + ": No structure objects were loaded for [" + structureName + "].");
            } else {
                for (Structure s : structuresLoadedInThisIteration) {
                    if (s == null) {
                        log.error("LoaderController.load: Iteration #" + currentIteration + ": Null Structure returned by loader for [" + structureName + "]");
                        continue;
                    }

                    String originalNameFromLoad = s.getName(); // May be null or derived from file
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Processing loaded Structure: initialName=[" + originalNameFromLoad + "], hashCode=" + System.identityHashCode(s));
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Corresponding StorableStructure: name=[" + structureName + "], hashCode=" + System.identityHashCode(ss));

                    // Mismatch Check (verify loader didn't assign conflicting name)
                    if (originalNameFromLoad != null && !originalNameFromLoad.equalsIgnoreCase(structureName)) {
                        log.warn("!!!! LOADER/STORED NAME MISMATCH (Iteration #" + currentIteration + ") !!!!");
                        log.warn("     Loaded Structure initial name: [" + originalNameFromLoad + "]");
                        log.warn("     StorableStructure name expected: [" + structureName + "]");
                        log.warn("     Will proceed with renaming to stored name [" + structureName + "].");
                    }

                    // Set frame
                    s.setCurrentFrame(ss.curFrame);

                    // Activation
                    if (ss.active) {
                        log.info("LoaderController.load: Iteration #" + currentIteration + ": Marking Structure [" + (originalNameFromLoad != null ? originalNameFromLoad : "unnamed") + "] for activation as [" + structureName + "].");
                        structuresToActivate.add(s);
                    }

                    // Rename (Force correct name from StorableStructure)
                    final String nameToAssign = structureName;
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Preparing to rename Structure [hashCode=" + System.identityHashCode(s) + "] to DEFINITIVE Stored Name [" + nameToAssign + "] on EDT.");
                    EventQueueUtils.invokeAndWait(() -> {
                        if (structureController == null) {
                            log.error("rename structure EDT: structureController is null!");
                            return;
                        }
                        log.debug("LoaderController.load: Iteration #" + currentIteration + ": Executing renameStructure(..., \"" + nameToAssign + "\") on EDT.");
                        boolean renameSuccess = structureController.renameStructure(s, nameToAssign);
                        if (!renameSuccess) {
                            log.error("LoaderController.load: Iteration #" + currentIteration + ": renameStructure call failed. A structure named [" + nameToAssign + "] likely already exists!");
                        } else {
                            log.debug("LoaderController.load: Iteration #" + currentIteration + ": renameStructure call successful.");
                        }
                    });

                    // Context Addition
                    log.info("LoaderController.load: Iteration #" + currentIteration + ": Adding to LoadContext: Storable [" + nameToAssign + "] (hashCode=" + System.identityHashCode(ss) + ") -> Structure [" + s.getName() + "] (hashCode=" + System.identityHashCode(s) + ")");
                    context.addObject(ss, s);
                } // End loop over structures loaded
            } // End if structuresLoaded
        } // End loop over StorableStructures

        log.info("LoaderController.load: Finished loop over StorableStructure keys.");

        // --- Final Activation ---
        EventQueueUtils.invokeAndWait(() -> {
            log.info("LoaderController.load: Activating " + structuresToActivate.size() + " structure(s) on EDT.");
            List<Structure> allLoadedActive = new ArrayList<>();
            if (structureController != null) {
                for (Structure s : structureController.getStructures()) {
                    // Find corresponding StorableStructure (might need inverse map lookup in context if efficiency needed)
                    // Simple check based on name for now:
                    StorableStructure correspondingStorable = findStorableByName(originalKeys, s.getName()); // Need helper
                    if (correspondingStorable != null && correspondingStorable.active) {
                        allLoadedActive.add(s);
                        log.debug("... Activating structure [" + s.getName() + "] ...");
                    }
                }
                structureController.clearActiveStructures();
                if (!allLoadedActive.isEmpty()) {
                    structureController.addActiveStructures(allLoadedActive);
                }
            }
            log.info("LoaderController.load: Structure activation complete.");
        });

        log.info("LoaderController.load: Structure loading from workspace finished.");
    }

    // Helper needed for activation logic
    private StorableStructure findStorableByName(Set<StorableStructure> storables, String name) {
        if (name == null) {
            return null;
        }
        for (StorableStructure ss : storables) {
            if (name.equals(ss.name)) {
                return ss;
            }
        }
        return null;
    }

    /**
     * Displays a dialog prompting the user to locate missing source files. MUST
     * be called carefully, usually after automated checks fail.
     *
     * @param structureName The name of the structure whose file is missing.
     * @param missingFiles A Set containing File objects representing the
     * expected (but missing) files. These File objects might just contain the
     * expected name and potentially a guessed parent path.
     * @return An Optional containing the File selected by the user if they
     * clicked OK and selected a file, otherwise Optional.empty().
     */
    private Optional<File> showMissingSourceDialogOnEDT(String structureName, Set<File> missingFiles) {
        log.warn("Attempting to show missing file dialog for structure [" + structureName + "], missing: " + missingFiles);
        if (missingFiles == null || missingFiles.isEmpty()) {
            log.error("showMissingSourceDialogOnEDT called with no missing files specified for " + structureName);
            return Optional.empty();
        }

        AtomicReference<File[]> selectedFilesRef = new AtomicReference<>();

        try {
            EventQueueUtils.invokeAndWait(() -> {
                log.debug("Creating WorkspaceFileNotFoundDialog on EDT for [" + structureName + "]");
                WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(structureName, missingFiles);
                dlg.setVisible(true);
                if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                    log.debug("User clicked OK in dialog.");
                    selectedFilesRef.set(dlg.getFiles());
                } else {
                    log.info("User cancelled missing file dialog for [" + structureName + "]");
                    selectedFilesRef.set(null); // Explicitly set null on cancel
                }
            });

            File[] selectedFiles = selectedFilesRef.get();
            if (selectedFiles != null && selectedFiles.length > 0) {
                // Assuming the dialog is configured to return only one file in this context
                if (selectedFiles.length > 1) {
                    log.warn("User selected multiple files (" + selectedFiles.length + ") in dialog for [" + structureName + "], using only the first one.");
                }
                File chosenFile = selectedFiles[0];
                log.info("User provided missing file for [" + structureName + "]: " + chosenFile.getAbsolutePath());
                // Basic validation: does the chosen file exist?
                if (!chosenFile.exists() || !chosenFile.isFile()) {
                    log.error("User provided file does not exist or is not a file: " + chosenFile.getAbsolutePath());
                    // Show another error? For now, just return empty.
                    final String errorMsg = "The file you selected does not exist or is not a valid file:\n" + chosenFile.getAbsolutePath();
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, errorMsg, "Invalid File Selected", JOptionPane.ERROR_MESSAGE));
                    return Optional.empty();
                }
                return Optional.of(chosenFile);
            }

        } catch (InterruptedException | InvocationTargetException e) {
            log.error("Error while showing/waiting for missing file dialog for [" + structureName + "]", e);
            Thread.currentThread().interrupt(); // Restore interrupt status
        } catch (Exception e) {
            log.error("Unexpected error in showMissingSourceDialogOnEDT for [" + structureName + "]", e);
        }

        return Optional.empty(); // Return empty if cancelled, error, or no file selected
    }

    private void showGenericFileNotFoundDialog(String structureName, String fileDescription) {
        log.error("Showing generic file not found error for structure [" + structureName + "], missing: " + fileDescription);
        final String message = "Could not automatically locate the required file:\n"
                + fileDescription + "\n\n"
                + "For structure: " + structureName + "\n\n"
                + "Loading for this structure cannot proceed.";
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, message, "Workspace File Not Found", JOptionPane.ERROR_MESSAGE));
    }

    /**
     * Create placeholder files based on source patterns
     */
    private List<File> createPlaceholderFiles(File directory, String structureName, List<File> sourcePatterns)
            throws IOException {
        List<File> placeholderFiles = new ArrayList<>();

        // Create main PDB file if not already created
        File mainPdb = new File(directory, structureName + ".pdb");
        if (!mainPdb.exists()) {
            createMinimalValidPdbFile(mainPdb, structureName);
        }
        placeholderFiles.add(mainPdb);

        // Create amplitude-based placeholder files
        int index = 0;
        for (File sourcePattern : sourcePatterns) {
            // Extract filename only
            String sourceFileName = sourcePattern.getName();

            // Create a placeholder file in the new directory
            File placeholder = new File(directory, structureName + "_" + index + "_" + sourceFileName);
            placeholder.createNewFile();

            // Mark as placeholder file
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(placeholder))) {
                writer.write("PLACEHOLDER");
            }

            TrajectoryPlaceholderRegistry.getInstance().markAsPlaceholder(placeholder);
            placeholderFiles.add(placeholder);
            index++;
        }

        return placeholderFiles;
    }

    /**
     * Create a minimal valid PDB file that will pass PDB reader validation
     */
    private void createMinimalValidPdbFile(File file, String structureName) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Basic PDB format with PLACEHOLDER marker for identification
            writer.write("HEADER    PLACEHOLDER FOR " + structureName + "\n");
            writer.write("ATOM      1  CA  ALA A   1      10.000  10.000  10.000  1.00 20.00           C\n");
            writer.write("ATOM      2  N   ALA A   1      11.000  10.000  10.000  1.00 20.00           N\n");
            writer.write("TER\n");
            writer.write("END\n");
            writer.write("REMARK " + TrajectoryPlaceholderRegistry.PLACEHOLDER_MARKER + "\n");
        }
    }

    /**
     * Convert a Windows path to a macOS path.
     */
    private String convertWindowsPathToMacOS(String windowsPath) {
        // Handle null or empty paths
        if (windowsPath == null || windowsPath.isEmpty()) {
            return null;
        }

        try {
            // Extract drive letter and path
            if (windowsPath.length() >= 2 && windowsPath.charAt(1) == ':') {
                String driveLetter = windowsPath.substring(0, 1).toLowerCase();
                String pathPart = windowsPath.substring(2).replace('\\', '/');

                // Check for common paths
                if (pathPart.startsWith("Users/")) {
                    // Extract Windows username
                    int nextSlash = pathPart.indexOf('/', "Users/".length());
                    if (nextSlash > 0) {
                        String winUsername = pathPart.substring("Users/".length(), nextSlash);
                        String restOfPath = pathPart.substring(nextSlash);

                        // Replace with macOS username
                        String macUsername = System.getProperty("user.name");
                        return "/Users/" + macUsername + restOfPath;
                    }
                }

                // For other paths, try to map based on drive letter
                if ("c".equals(driveLetter)) {
                    // Map C: drive to user's home directory on macOS
                    return "/Users/" + System.getProperty("user.name") + "/" + pathPart;
                } else {
                    // For other drives, map to a directory under user's home
                    return "/Users/" + System.getProperty("user.name") + "/Volumes/"
                            + driveLetter + "_drive/" + pathPart;
                }
            }
        } catch (Exception e) {
            log.warn("Error converting Windows path to macOS: " + e.getMessage());
        }

        return null;
    }

    /**
     * Check if the current OS is Windows.
     */
    private boolean isWindowsOS() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    /**
     * Extract base PDB filename from a placeholder filename.
     */
    private String extractBasePdbName(String filename) {
        // Handle common placeholder name patterns
        if (filename == null || filename.isEmpty()) {
            return null;
        }

        // Pattern: structureName.pdb-X.Y
        int dashIndex = filename.indexOf('-');
        if (dashIndex > 0 && filename.toLowerCase().substring(0, dashIndex).endsWith(".pdb")) {
            return filename.substring(0, dashIndex);
        }

        // Pattern: structureName_X.Y
        int underscoreIndex = filename.indexOf('_');
        if (underscoreIndex > 0) {
            return filename.substring(0, underscoreIndex) + ".pdb";
        }

        return null;
    }

    /**
     * Find a file recursively in a directory.
     */
    private File findFileRecursively(File directory, String filename) {
        if (!directory.exists() || !directory.isDirectory()) {
            return null;
        }

        File[] files = directory.listFiles();
        if (files == null) {
            return null;
        }

        // Check this directory
        for (File file : files) {
            if (file.isFile() && file.getName().equals(filename)) {
                return file;
            }
        }

        // Recursively check subdirectories
        for (File subDir : files) {
            if (subDir.isDirectory()) {
                File found = findFileRecursively(subDir, filename);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    /**
     * Register trajectory parameters with the TrajectoryPlaceholderRegistry
     */
    /**
     * Enhanced method to register trajectory parameters for proper
     * cross-platform reconstruction
     */
    private void registerTrajectoryParameters(File placeholderFile, String structureName) {
        TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();

        // Extract real path information from concatenated paths if needed
        String sourcePattern = placeholderFile.getAbsolutePath();
        if (PathSanitizer.containsConcatenatedPath(sourcePattern)) {
            sourcePattern = PathSanitizer.extractDominantPath(sourcePattern);
        }

        // Register clean, sanitized source pattern
        registry.registerSourcePattern(structureName, PathSanitizer.sanitizePath(sourcePattern));

        // Register the original PDB file explicitly
        File originalPdbFile = findOriginalPdbFile(placeholderFile, structureName);
        if (originalPdbFile != null && originalPdbFile.exists()) {
            registry.registerPdbFile(structureName, originalPdbFile);
            log.info("Registered original PDB file for trajectory reconstruction: " + originalPdbFile.getAbsolutePath());
        }

        // Extract amplitude if possible
        String fileName = placeholderFile.getName();
        Pattern pattern = Pattern.compile("(.+\\.pdb)-([0-9]+\\.[0-9]+).*");
        Matcher matcher = pattern.matcher(fileName);

        if (matcher.matches()) {
            try {
                float amplitude = Float.parseFloat(matcher.group(2));
                registry.registerAmplitude(structureName, amplitude);
                log.info("Registered amplitude " + amplitude + " for structure " + structureName);
            } catch (NumberFormatException e) {
                log.debug("Could not extract amplitude from filename: " + fileName);
            }
        }
    }

    /**
     * Gets high-priority import directories for faster searching.
     */
    private List<File> getHighPriorityImportDirectories() {
        List<File> importDirs = new ArrayList<>();

        // Add user nmanalyst import dir
        File userHome = new File(System.getProperty("user.home"));
        File userImport = new File(new File(userHome, "nmanalyst"), "import");
        if (userImport.exists()) {
            importDirs.add(userImport);

            // Add recent dated subdirectories
            File[] subdirs = userImport.listFiles(file
                    -> file.isDirectory() && file.getName().matches("\\d{14}"));
            if (subdirs != null) {
                Arrays.sort(subdirs, (f1, f2)
                        -> Long.compare(f2.lastModified(), f1.lastModified()));
                for (int i = 0; i < Math.min(5, subdirs.length); i++) { // Limit to 5 most recent
                    importDirs.add(subdirs[i]);
                }
            }
        }

        // Add CAVER_HOME import dir if available
        String caverHomeStr = (String) configuration.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        if (caverHomeStr != null && !caverHomeStr.isEmpty()) {
            File caverImport = new File(caverHomeStr, "import");
            if (caverImport.exists()) {
                importDirs.add(caverImport);

                // Add recent dated subdirectories
                File[] subdirs = caverImport.listFiles(file
                        -> file.isDirectory() && file.getName().matches("\\d{14}"));
                if (subdirs != null) {
                    Arrays.sort(subdirs, (f1, f2)
                            -> Long.compare(f2.lastModified(), f1.lastModified()));
                    for (int i = 0; i < Math.min(5, subdirs.length); i++) { // Limit to 5 most recent
                        importDirs.add(subdirs[i]);
                    }
                }
            }
        }

        return importDirs;
    }

    /**
     * Enhanced method to find the original PDB file with improved
     * case-insensitive matching.
     */
    private File findOriginalPdbFile(File placeholderFile, String structureName) {
        log.info("Finding original PDB file for " + structureName + " from placeholder: "
                + (placeholderFile != null ? placeholderFile.getAbsolutePath() : "null"));

        // Check cache first
        File cachedFile = PathSanitizer.getCachedPdbFilePath(structureName);
        if (cachedFile != null) {
            log.info("Using cached PDB file path for " + structureName + ": " + cachedFile.getAbsolutePath());
            return cachedFile;
        }

        // Direct case-insensitive check for files in the most likely locations
        String[] possibleFilenames = {
            structureName + ".pdb",
            structureName.toUpperCase() + ".pdb",
            structureName.toLowerCase() + ".pdb"
        };

// Handle chain ID variations (e.g., 2rch_a -> 2rch_A)
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                possibleFilenames = new String[]{
                    structureName + ".pdb",
                    parts[0].toLowerCase() + "_" + parts[1].toUpperCase() + ".pdb", // Most common format
                    parts[0] + "_" + parts[1].toUpperCase() + ".pdb",
                    structureName.toUpperCase() + ".pdb",
                    structureName.toLowerCase() + ".pdb"
                };
            }
        }

// Check import directories directly first (fastest path)
        List<File> highPriorityDirs = getHighPriorityImportDirectories();
        for (File dir : highPriorityDirs) {
            for (String filename : possibleFilenames) {
                File directFile = new File(dir, filename);
                if (directFile.exists() && directFile.isFile()) {
                    log.info("Found PDB file directly in import directory: " + directFile.getAbsolutePath());
                    PathSanitizer.cachePdbFilePath(structureName, directFile);
                    return directFile;
                }
            }
        }

        // Handle any special characters in the structure name
        structureName = PathSanitizer.handleSpecialCharacters(structureName);

        // Create normalized structure name for consistent matching
        String normalizedName = PathSanitizer.normalizeStructureName(structureName);

        // Try to find embedded PDB in workspace data first
        File extraDataDir = new File(workspaceController.getTempDataFolder(), "extra");
        if (extraDataDir.exists()) {
            File loaderDir = new File(extraDataDir, "LoaderController");
            if (loaderDir.exists()) {
                // Search for files using case variations
                File embeddedPdb = findFileWithCaseVariations(loaderDir, structureName, ".pdb", 2);
                if (embeddedPdb != null) {
                    log.info("Found embedded PDB file: " + embeddedPdb.getAbsolutePath());
                    PathSanitizer.cachePdbFilePath(structureName, embeddedPdb);
                    return embeddedPdb;
                }
            }
        }

        // Check registry for previously registered PDB file
        File registryFile = TrajectoryPlaceholderRegistry.getInstance().getOriginalPdbFile(structureName);
        if (registryFile != null && registryFile.exists()) {
            log.info("Found original PDB file via registry: " + registryFile.getAbsolutePath());
            PathSanitizer.cachePdbFilePath(structureName, registryFile);
            return registryFile;
        }

        // Look in standard locations with optimized search
        List<File> standardDirs = getStandardSearchDirectories();

        // Generate variations of PDB filename to try
        String[] filenameVariations = generatePdbFilenameVariations(structureName);
        List<File> searchedLocations = new ArrayList<>();

        for (File dir : standardDirs) {
            if (!dir.exists()) {
                continue;
            }

            // Try each filename variation
            for (String filename : filenameVariations) {
                // Look for direct match first
                File directMatch = new File(dir, filename);
                searchedLocations.add(directMatch);

                if (directMatch.exists() && PathSanitizer.canAccessFile(directMatch)) {
                    log.info("Found PDB file directly: " + directMatch.getAbsolutePath());
                    PathSanitizer.cachePdbFilePath(structureName, directMatch);
                    return directMatch;
                }

                // Then try in subdirectories with a reasonable depth limit
                try {
                    Optional<File> found = findFileInDirectoryWithVariations(dir, filename, 3);
                    if (found.isPresent()) {
                        File foundFile = found.get();
                        searchedLocations.add(foundFile);

                        if (PathSanitizer.canAccessFile(foundFile)) {
                            log.info("Found PDB file in standard directory: " + foundFile.getAbsolutePath());
                            PathSanitizer.cachePdbFilePath(structureName, foundFile);
                            return foundFile;
                        }
                    }
                } catch (IOException e) {
                    log.warn("Error searching directory: " + e.getMessage());
                }
            }
        }

        // Last resort: try deep file search
        Optional<File> deepSearchResult = deepFileSearch(structureName, ".pdb");
        if (deepSearchResult.isPresent()) {
            File foundFile = deepSearchResult.get();
            log.info("Found PDB file with deep search: " + foundFile.getAbsolutePath());
            PathSanitizer.cachePdbFilePath(structureName, foundFile);
            return foundFile;
        }

        // If we reach here, we've failed to find the file
        generateLoadingDiagnostics(structureName, searchedLocations);
        log.warn("Could not find original PDB file for " + structureName);
        return null;
    }

    /**
     * Finds a file with different case variations of the filename.
     */
    private File findFileWithCaseVariations(File directory, String baseName, String extension, int maxDepth) {
        if (directory == null || !directory.exists() || !directory.isDirectory() || maxDepth < 0) {
            return null;
        }

        // Generate filename variations to try
        String[] variations = generatePdbFilenameVariations(baseName);

        // Try each variation
        for (String filename : variations) {
            File target = new File(directory, filename);
            if (target.exists() && target.isFile()) {
                return target;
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
        File[] subdirs = directory.listFiles(File::isDirectory);
        if (subdirs != null) {
            for (File subdir : subdirs) {
                // Skip problematic directories
                if (skipDirs.contains(subdir.getName())) {
                    continue;
                }

                try {
                    File found = findFileWithCaseVariations(subdir, baseName, extension, maxDepth - 1);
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
     * Finds a file in a directory tree with filename variations and improved
     * error handling.
     */
    private Optional<File> findFileInDirectoryWithVariations(File startDir, String filename, int maxDepth) throws IOException {
        if (!startDir.exists() || !startDir.isDirectory()) {
            return Optional.empty();
        }

        // Create path matcher that's case-insensitive
        final String filenamePattern = filename.toLowerCase();

        // Use Files.find with case-insensitive matching
        return Files.find(startDir.toPath(), maxDepth, (path, attrs) -> {
            if (!attrs.isRegularFile()) {
                return false;
            }

            // Case-insensitive comparison
            String pathFilename = path.getFileName().toString().toLowerCase();
            return pathFilename.equals(filenamePattern);
        })
                .map(Path::toFile)
                .findFirst();
    }

    /**
     * Generates variations of PDB filenames to try.
     */
    private String[] generatePdbFilenameVariations(String structureName) {
        List<String> variations = new ArrayList<>();

        // Start with exact matches (most likely)
        variations.add(structureName + ".pdb");

        // For PDB structures with chain identifiers, try uppercase chain ID first
        // (this is the most common convention)
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                // Most common PDB naming convention: lowercase PDB ID, uppercase chain ID
                variations.add(parts[0].toLowerCase() + "_" + parts[1].toUpperCase() + ".pdb");
            }
        }

        // Then try other common variations
        variations.add(structureName.toLowerCase() + ".pdb");
        variations.add(structureName.toUpperCase() + ".pdb");

        // Add more variations for chain ID after the common ones
        if (structureName.contains("_")) {
            String[] parts = structureName.split("_", 2);
            if (parts.length == 2) {
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toUpperCase() + "_" + parts[1].toLowerCase() + ".pdb");

                // Add chain ID with no underscore (less common)
                variations.add(parts[0] + parts[1].toUpperCase() + ".pdb");
                variations.add(parts[0].toUpperCase() + parts[1].toUpperCase() + ".pdb");
            }
        }

        return variations.toArray(new String[0]);
    }

    /**
     * Deep search as a last resort, using glob pattern matching.
     */
    private Optional<File> deepFileSearch(String structureName, String extension) {
        // Only use as a last resort due to performance impact
        log.info("Attempting deep search for " + structureName + extension);

        List<File> rootDirs = getStandardSearchDirectories();
        String normalizedName = PathSanitizer.normalizeStructureName(structureName);

        for (File rootDir : rootDirs) {
            if (!rootDir.exists() || !rootDir.isDirectory()) {
                continue;
            }

            try {
                // Use glob pattern to find files matching the pattern anywhere in the tree
                Optional<Path> found = Files.find(rootDir.toPath(), 5, // Limit depth
                        (path, attr) -> {
                            if (!attr.isRegularFile()) {
                                return false;
                            }

                            String filename = path.getFileName().toString().toLowerCase();
                            return filename.contains(normalizedName.toLowerCase())
                            && filename.endsWith(extension.toLowerCase());
                        })
                        .findFirst();

                if (found.isPresent()) {
                    return Optional.of(found.get().toFile());
                }
            } catch (IOException e) {
                log.warn("Error during deep search: " + e.getMessage());
            }
        }

        return Optional.empty();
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
        if (workspaceController.getTempDataFolder() != null) {
            dirs.add(workspaceController.getTempDataFolder());
        }

        // Then add other platform-specific user directories
        if (PathSanitizer.isWindowsOS()) {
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
     * Generates a diagnostic report for structure loading issues.
     */
    private void generateLoadingDiagnostics(String structureName, List<File> searchedLocations) {
        StringBuilder report = new StringBuilder();
        report.append("==== Structure Loading Diagnostics ====\n");
        report.append("Structure Name: ").append(structureName).append("\n");
        report.append("System Information: \n");
        report.append("  OS: ").append(System.getProperty("os.name")).append(" ")
                .append(System.getProperty("os.version")).append("\n");
        report.append("  User Home: ").append(System.getProperty("user.home")).append("\n");

        report.append("\nSearched Locations:\n");
        for (int i = 0; i < searchedLocations.size(); i++) {
            File location = searchedLocations.get(i);
            report.append("  ").append(i + 1).append(". ")
                    .append(location.getAbsolutePath())
                    .append(" (exists: ").append(location.exists())
                    .append(", directory: ").append(location.isDirectory())
                    .append(")\n");
        }

        log.info(report.toString());

        // Save diagnostic report to file
        try {
            File logDir = new File(System.getProperty("user.home"), "nmanalyst_logs");
            if (!logDir.exists()) {
                logDir.mkdirs();
            }

            File reportFile = new File(logDir, "loading_diagnostics_"
                    + structureName + "_" + System.currentTimeMillis() + ".txt");

            try (FileWriter writer = new FileWriter(reportFile)) {
                writer.write(report.toString());
            }

            log.info("Diagnostic report saved to: " + reportFile.getAbsolutePath());
        } catch (IOException e) {
            log.warn("Failed to save diagnostic report: " + e.getMessage());
        }
    }

    /**
     * Checks if a filename matches the trajectory placeholder pattern. Enhanced
     * to be more robust with case variations.
     */
    public static boolean isTrajectoryPlaceholderFilename(String filename) {
        if (filename == null || filename.isEmpty()) {
            return false;
        }

        // Robust pattern matching for trajectory files with case insensitivity
        Pattern pattern = Pattern.compile("(.+\\.pdb)(-|_2_|\\+)?([+-]?\\d+\\.\\d+).*", Pattern.CASE_INSENSITIVE);
        return pattern.matcher(filename).matches();
    }

    /**
     * Handles loading the base structure for trajectories represented by
     * placeholders. It prioritizes finding the real source PDB via the
     * ExtraDataSourceRegistry or CrossPlatformWorkspaceManager before
     * attempting to load. It no longer creates fake PDB files.
     *
     * @param ss The StorableStructure containing metadata (name, active
     * status).
     * @param sources The list of source files potentially containing
     * placeholders.
     * @param context The LoadContext for adding the loaded structure object.
     * @return true if the placeholder structure was successfully detected AND
     * loaded, false otherwise.
     */
    private boolean handleTrajectoryPlaceholders(StorableStructure ss, List<File> sources, LoadContext context) {
        // Basic validation
        if (ss == null || ss.name == null || sources == null || sources.isEmpty()) {
            return false;
        }

        String structureName = ss.name;
        TrajectoryPlaceholderRegistry placeholderRegistry = TrajectoryPlaceholderRegistry.getInstance(); // Get placeholder specific registry instance

        // 1. Detect if this entry represents a placeholder scenario
        boolean hasPlaceholderSources = sources.stream()
                .anyMatch(src -> src != null && isTrajectoryPlaceholderFilename(src.getName()));

        if (!hasPlaceholderSources) {
            log.debug("Structure [" + structureName + "] does not appear to use placeholder sources. Skipping placeholder handling.");
            return false; // Not a placeholder case
        }

        log.info("Detected placeholder sources for structure: [" + structureName + "]. Attempting to find original PDB.");

        // 2. Find the *single* original PDB file using the reliable methods
        File originalPdbFile = null;

        // Priority 1: Check Extra Data Registry (for PDB extracted from workspace 'extra' data)
        Optional<File> extraSourceOpt = getRegisteredExtraSource(structureName);
        if (extraSourceOpt.isPresent()) {
            File potentialPdb = extraSourceOpt.get();
            // Verify it looks like a PDB file
            if (potentialPdb.exists() && potentialPdb.isFile() && potentialPdb.getName().toLowerCase().endsWith(".pdb")) {
                originalPdbFile = potentialPdb;
                log.info("Found original PDB for placeholder structure [" + structureName + "] via ExtraDataSourceRegistry: " + originalPdbFile.getAbsolutePath());
            } else {
                log.warn("ExtraDataSourceRegistry contained a file for [" + structureName + "] but it doesn't seem to be a PDB: " + potentialPdb.getAbsolutePath());
            }
        }

        // Priority 2: Fallback using StorableStructure.sources (less reliable)
        if (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null) {
            File firstSource = ss.sources.get(0);
            // We need the *original* PDB, not the placeholder file itself.
            // This fallback is difficult without the manager. Can we derive the expected PDB name?
            String expectedPdbName = structureName + ".pdb";
            File potentialPdb = new File(firstSource.getParent(), expectedPdbName); // Guess location based on placeholder
            if (potentialPdb.exists()) {
                log.warn("Using FALLBACK PDB path derived from placeholder sources for [" + structureName + "]: " + potentialPdb.getAbsolutePath());
                originalPdbFile = potentialPdb;
            } else {
                log.error("Cannot find original PDB for placeholder [" + structureName + "] using fallback mechanism.");
            }
        }

        // Priority 3: Prompt User if Still Not Found
        if (originalPdbFile == null) {
            log.warn("Automated checks failed to find original PDB for placeholder [" + structureName + "]. Prompting user.");
            Set<File> missingSet = new LinkedHashSet<>();
            String expectedFilename = structureName + ".pdb";
            String hintPath = (ss.sources != null && !ss.sources.isEmpty() && ss.sources.get(0) != null)
                    ? ss.sources.get(0).getParent()
                    : workspaceController.getCaverHomeFolder().getAbsolutePath();
            missingSet.add(new File(hintPath, expectedFilename));

            Optional<File> userProvidedFile = showMissingSourceDialogOnEDT(structureName, missingSet);
            if (userProvidedFile.isPresent()) {
                originalPdbFile = userProvidedFile.get();
                log.info("Using user-provided original PDB for placeholder [" + structureName + "]: " + originalPdbFile.getAbsolutePath());
            } else {
                log.error("Could not find or get original PDB file for placeholder structure [" + structureName + "]. Cannot load.");
                return false; // Failed to handle
            }
        }

        // --- Removed the old findOriginalPdbFile call and the fake PDB creation logic ---
        // 3. Load the Structure from the found original PDB
        if (originalPdbFile != null && originalPdbFile.exists()) {
            log.info("Attempting to load base structure for placeholder [" + structureName + "] from: " + originalPdbFile.getAbsolutePath());
            try {
                // Load structure synchronously (as done in the main loop)
                List<Structure> loadedStructures = loadStructureSync(originalPdbFile, StructureFileFormat.PDB); // Assuming PDB format

                if (loadedStructures != null && !loadedStructures.isEmpty() && loadedStructures.get(0) != null) {
                    Structure structure = loadedStructures.get(0);
                    String initialName = structure.getName(); // Name assigned by loader

                    // 4. Rename, Set Sources, Update Context, Activate
                    final String nameToAssign = structureName; // Use name from StorableStructure
                    log.info("Preparing to rename loaded placeholder base structure [" + initialName + "] to [" + nameToAssign + "]");
                    EventQueueUtils.invokeAndWait(() -> {
                        boolean renameSuccess = structureController.renameStructure(structure, nameToAssign);
                        if (!renameSuccess) {
                            log.error("Failed to rename placeholder base structure to [" + nameToAssign + "]!");
                        }
                    });

                    // Set the *original placeholder sources* list on the loaded structure
                    // This is crucial for later reconstruction logic
                    structure.setSources(sources);
                    log.info("Set placeholder sources (count: " + sources.size() + ") on loaded structure [" + nameToAssign + "]");

                    // Add to context
                    context.addObject(ss, structure);
                    log.info("Added placeholder structure [" + nameToAssign + "] to LoadContext.");

                    // Activate if necessary
                    if (ss.active) {
                        log.info("Marking placeholder structure [" + nameToAssign + "] for activation.");
                        // Activation happens later in the main load loop's final step
                        // We just need to ensure it's handled there.
                        // We can add it to a temporary list here if needed, but the main loop already does this.
                    }

                    // 5. Register with TrajectoryPlaceholderRegistry (Optional but recommended)
                    // This confirms the link between the name, the loaded object, and the placeholder files.
                    placeholderRegistry.registerPdbFile(structureName, originalPdbFile); // Register the *real* PDB used
                    placeholderRegistry.registerPlaceholderFiles(structureName, sources); // Register the list of placeholders
                    placeholderRegistry.markStructureLoaded(structureName, structure); // Mark as loaded
                    log.info("Registered placeholder information with TrajectoryPlaceholderRegistry for [" + structureName + "].");

                    log.info("Successfully loaded base structure [" + structureName + "] using placeholder workflow.");
                    return true; // Successfully handled

                } else {
                    log.error("Loading structure from found original PDB [" + originalPdbFile.getAbsolutePath() + "] failed or returned empty list for [" + structureName + "].");
                }
            } catch (Exception e) {
                log.error("Error during structure loading or processing within handleTrajectoryPlaceholders for [" + structureName + "]", e);
            }
        } else {
            log.error("Could not find the original PDB file for placeholder structure [" + structureName + "] using any method. Cannot load.");
            // Show error to user?
            final String finalStructureName = structureName;
            showGenericFileNotFoundDialog(finalStructureName, "pdb (original for placeholder)");
        }

        // If we reach here, handling failed
        return false;
    }

    @Override
    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception {
        List<List<File>> dataFiles = new ArrayList<>();

        if (!saveInputData) {
            return dataFiles; // usuer actually does not want to store the input data
        }

        File exportDir = workspaceController.createTempDirectory("export");
        PDBStructureExporter exporter = new PDBStructureExporter();

        for (Structure s : structureController.getStructures()) {
            File exported = null;

            if (s.isInternallyModified() && !s.isDynamic()) {
                exported = new File(exportDir, s.getName() + ".pdb");
                exporter.exportStructure(s, exported);
                log.info(String.format("Structure %s is modified and it was therefore exported to: %s", s.getName(), exportDir.getName()));
            }

            // FIXME what to do with modified MD?
            if (s.getTopologySource() != null) {
                Set<File> files = new HashSet<>();
                files.add(s.getTopologySource());
                files.addAll(LoaderUtils.getTrajectoryFiles(s.getSources()));

                dataFiles.add(new ArrayList<>(files));
            } else {
                dataFiles.add(exported == null ? s.getSources() : Arrays.asList(exported));
            }
        }

        return dataFiles;
    }

    /**
     * Creates a temporary directory for placeholder files
     */
    private File createPlaceholderDirectory(String structureName) {
        try {
            String tempDirPath = System.getProperty("java.io.tmpdir");
            File baseDir = new File(tempDirPath, "nmanalyst_placeholders");
            if (!baseDir.exists()) {
                baseDir.mkdirs();
            }

            File tempDir = new File(baseDir, structureName + "_placeholders");
            if (!tempDir.exists()) {
                tempDir.mkdirs();
            }

            log.info("Created temporary directory for " + structureName + ": " + tempDir.getAbsolutePath());
            return tempDir;
        } catch (Exception e) {
            log.error("Error creating temporary directory: " + e.getMessage());
            return null;
        }
    }

    /**
     * Extracts the source pattern from a placeholder filename
     */
    private String extractSourcePatternFromPlaceholder(File placeholder) {
        // Try to read from the placeholder file content first
        try (BufferedReader reader = new BufferedReader(new FileReader(placeholder))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("SOURCE_PATTERN=")) {
                    return line.substring("SOURCE_PATTERN=".length());
                }
            }
        } catch (IOException e) {
            // Ignore and try other methods
        }

        // Try to derive from placeholder filename
        String filename = placeholder.getName();

        // Check for common patterns
        if (filename.contains(".pdb-")) {
            // This looks like a pattern from a trajectory
            int dashIndex = filename.indexOf('-');
            if (dashIndex > 0) {
                String baseName = filename.substring(0, dashIndex + 1);
                return placeholder.getParentFile().getAbsolutePath() + File.separator + baseName;
            }
        }

        // Use the file path as a fallback
        return placeholder.getAbsolutePath();
    }

    /**
     * Checks if a file is a trajectory placeholder that should be skipped
     */
    private boolean isTrajectoryPlaceholder(File file) {
        try {
            // Check file size first (placeholders should be tiny)
            if (file.length() > 100) {
                return false;
            }

            // Check if registered in TrajectoryPlaceholderRegistry
            if (TrajectoryPlaceholderRegistry.getInstance().isPlaceholder(file)) {
                return true;
            }

            // Check content directly as fallback
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String content = reader.readLine();
                return content != null && content.trim().equals(TrajectoryPlaceholderRegistry.PLACEHOLDER_MARKER);
            }
        } catch (IOException e) {
            // If we can't read the file, it's not a valid placeholder
            return false;
        }
    }

// --- loadExtraData Implementation (Revised) ---
    @Override
    public void loadExtraData(File loaderControllerExtraDir) throws Exception {
        // Receives the specific directory, e.g., .../extra_processing_.../LoaderController/
        log.info("LoaderController.loadExtraData: Processing extra data from directory: " + loaderControllerExtraDir.getAbsolutePath());

        // Clear registry at the start of processing extra data for this load session
        // Ensure this is called ONLY ONCE per workspace load, typically here.
        clearRegistry();

        // Prepare the target import directory
        File importBaseDir = new File(workspaceController.getCaverHomeFolder(), "import");
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()); // Use current time for import subfolder
        File targetImportDir = new File(importBaseDir, timestamp);
        if (!targetImportDir.exists() && !targetImportDir.mkdirs()) {
            log.error("Failed to create target import directory: " + targetImportDir.getAbsolutePath());
            return; // Cannot proceed without target directory
        }
        log.info("loadExtraData: Target import directory for moved files: " + targetImportDir.getAbsolutePath());

        Map<String, File> foundSourcesMap = new HashMap<>();

        File[] indexedDirs = loaderControllerExtraDir.listFiles();
        if (indexedDirs == null) {
            log.warn("loadExtraData: No indexed directories ('0', '1', ...) found within: " + loaderControllerExtraDir.getAbsolutePath());
            return;
        }

        log.debug("loadExtraData: Found " + indexedDirs.length + " indexed directories to process.");
        for (File indexedDir : indexedDirs) {
            if (!indexedDir.isDirectory()) {
                continue;
            }
            log.debug("loadExtraData: Processing indexed directory: " + indexedDir.getName());
            File[] filesInIndexedDir = indexedDir.listFiles();
            if (filesInIndexedDir == null || filesInIndexedDir.length == 0) {
                continue;
            }

            File sourceStructureFile = null;
            String derivedStructureName = null;
            for (File f : filesInIndexedDir) {
                String fNameLower = f.getName().toLowerCase();
                // Identify primary topology files based on common extensions
                if (f.isFile() && (fNameLower.endsWith(".pdb") || fNameLower.endsWith(".pqr")
                        || fNameLower.endsWith(".mol") || fNameLower.endsWith(".mol2")
                        || fNameLower.endsWith(".cif") || fNameLower.endsWith(".pdbx")
                        || fNameLower.endsWith(".gro")
                        || fNameLower.endsWith(".top")
                        || fNameLower.endsWith(".psf"))) {
                    sourceStructureFile = f;
                    derivedStructureName = f.getName().replaceAll("\\.[^.]*$", "");
                    log.debug("loadExtraData: Identified source file [" + f.getName() + "] with derived name [" + derivedStructureName + "] in index dir [" + indexedDir.getName() + "]");
                    break;
                }
            }

            if (sourceStructureFile != null && derivedStructureName != null) {
                File targetFile = new File(targetImportDir, sourceStructureFile.getName());
                try {
                    // Ensure parent directory exists
                    targetFile.getParentFile().mkdirs();
                    // Move the file, replacing if it somehow exists (though timestamp should make it unique)
                    Files.move(sourceStructureFile.toPath(), targetFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    log.info("loadExtraData: Moved extra source file [" + sourceStructureFile.getName() + "] to import dir: " + targetFile.getAbsolutePath());
                    // Add the FINAL path to the map
                    foundSourcesMap.put(derivedStructureName, targetFile);
                } catch (IOException moveEx) {
                    log.error("loadExtraData: Failed to move extra source file [" + sourceStructureFile.getName() + "] to import dir.", moveEx);
                }
            } else {
                log.warn("loadExtraData: Could not find a primary structure file in indexed directory: " + indexedDir.getAbsolutePath());
            }
            // TODO: Decide if other files (e.g., trajectory files) from indexedDir should also be moved/registered.
        }

        // Register all found sources at once
        if (!foundSourcesMap.isEmpty()) {
            registerExtraSources(foundSourcesMap);
        }
        log.info("loadExtraData: Finished processing. Registered " + foundSourcesMap.size() + " sources.");
    }

    private void moveDirectory(File dirFrom, File dirTo) throws Exception {
        if (dirFrom.isDirectory()) {
            dirTo.mkdir();
            for (File f : dirFrom.listFiles()) {
                moveDirectory(f, new File(dirTo, f.getName()));
            }
        } else {
            Files.move(dirFrom.toPath(), dirTo.toPath());
        }
    }

}
