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
import com.caversoft.loader.util.CrossPlatformPathResolver;
import com.caversoft.loader.util.PathResolverFactory;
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
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.tascalate.concurrent.DependentPromise;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.apache.commons.lang3.mutable.MutableObject;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;

/**
 * Controller for the loader module.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@ServiceProvider(service = LoaderController.class)
@WorkspaceMember(uuid = "642fdd8a-4eed-4820-bad1-c81a0992483c")
public class LoaderController implements StructureListener, WorkspaceListener, WorkspaceDataListener {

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

    @Override
    @SuppressWarnings("unchecked")
    public void load(Object data, LoadContext context) throws Exception {
        Map<StorableStructure, StructureFileFormat> storables;

        if (data instanceof List<?>) {
            // migrated structures stored without file formats
            List<StorableStructure> woFormats = (List<StorableStructure>) data;
            storables = new HashMap<>();
            for (StorableStructure storable : woFormats) {
                storables.put(storable, null);
            }
        } else {
            // current version stores structures in a map
            storables = (Map<StorableStructure, StructureFileFormat>) data;
        }

        EventQueueUtils.invokeAndWait(() -> {
            // remove all current structures
            structureController.clearStructures();
            structureController.resetStructureIdCounter();
        });

        // Process structures with placeholders first
        List<StorableStructure> processedStructures = new ArrayList<>();
        for (StorableStructure ss : new ArrayList<>(storables.keySet())) {
            // Try to handle with placeholder registry
            if (handleTrajectoryPlaceholders(ss, ss.sources)) {
                log.info("Structure " + ss.name + " loaded using trajectory placeholders");
                processedStructures.add(ss);

                // Add to context
                Structure structure = structureController.getStructure(ss.name);
                if (structure != null) {
                    context.addObject(ss, structure);
                }
            }
        }

        // Remove processed structures from regular loading
        for (StorableStructure processed : processedStructures) {
            storables.remove(processed);
        }

        // Continue with the existing load process for remaining structures
        // determine added and active structures
        List<Structure> active = new ArrayList<>();
        int i = 0;
        for (StorableStructure ss : storables.keySet()) {
            // load from modified sources if present
            List<File> sources = modifiedSources == null || (storables.size() != modifiedSources.size())
                    ? ss.sources : modifiedSources.get(i);

            // get source files
            List<File> sourceFiles = new ArrayList<>();
            for (File source : sources) {
                if (!source.getName().endsWith("]")) {
                    sourceFiles.add(source);
                }
            }

            // check whether the topology file is missing
            MutableBoolean skip = new MutableBoolean(false);
            final Set<File> missing = new LinkedHashSet<>();
            if (ss.topologyFile != null && !ss.topologyFile.exists()) {
                missing.add(ss.topologyFile);

                EventQueueUtils.invokeAndWait(() -> {
                    WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(ss.name, missing);
                    dlg.setVisible(true);
                    if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                        // FIXME make sure that user can load only one file?
                        File file = dlg.getFiles()[0];
                        ss.topologyFile = file;
                    } else {
                        skip.setValue(true);
                    }
                });
            }

            // check whether we have some missing sources
            missing.clear();
            boolean singleFilePDBDynamics = ss.topologyFile == null && sourceFiles.size() == 1 && sources.size() > 1;
            for (int j = 0; j < sources.size(); j++) {
                File source = sources.get(j);
                // exclude artifical sources from one file PDB dynamics
                if (!singleFilePDBDynamics || j == 0) {
                    if (!source.exists()) {
                        missing.add(source);
                    }
                }
            }

            // ask user to provide missing sources
            if (!missing.isEmpty()) {
                Map<File, File> provided = new HashMap<>();
                EventQueueUtils.invokeAndWait(() -> {
                    WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(ss.name, missing);
                    dlg.setVisible(true);
                    if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                        // FIXME provide a way how to map the files or do it one by one
                        int index = 0;
                        for (File ms : missing) {
                            provided.put(ms, dlg.getFiles()[index++]);
                        }
                    } else {
                        skip.setValue(true);
                    }
                });

                // fix the sources if there were some missing files
                List<File> fixed = new ArrayList<>();
                for (File f : sources) {
                    if (missing.remove(f)) {
                        fixed.add(provided.get(f));
                    } else {
                        fixed.add(f);
                    }
                }

                if (skip.booleanValue() || !missing.isEmpty()) {
                    // skip structure
                    log.info("Structure " + ss.name + " not loaded. Missing sources");
                    continue;
                }

                sources = fixed; // FIXME should we modify ss.sources or ss.modifiedSources directly as it was referenced later causing a bug?
            }

            List<Structure> structures = Collections.emptyList();
            if (singleFilePDBDynamics) {
                File topologyFile = sources.get(0);
                structures = Collections.singletonList(loadDynamicsFromPDBSync(topologyFile).getStructure());
            } else if (ss.topologyFile == null) { // PDB, PQR, 3DM, ...
                File topologyFile = sources.get(0);
                if (sources.size() > 1) {
                    File[] trajectoryFiles = sources.subList(1, sources.size()).toArray(new File[]{});

                    // Check if this is a trajectory placeholder file
                    File file = trajectoryFiles[0];

                    if (isTrajectoryPlaceholder(file)) {
                        log.info("Detected trajectory placeholders for " + ss.name);

                        // CRITICAL FIX: We need to find the original PDB file
                        File originalPdbFile = findOriginalPdbFile(topologyFile, ss.name);

                        if (originalPdbFile != null && originalPdbFile.exists()) {
                            log.info("Found original PDB file: " + originalPdbFile.getAbsolutePath());

                            // Load structure from original PDB file
                            structures = loadStructureSync(originalPdbFile);

                            // Get the structure we just loaded
                            if (!structures.isEmpty()) {
                                Structure structure = structures.get(0);

                                // Set placeholder files as sources for later trajectory reconstruction
                                structure.setSources(sources);

                                // Extract and register trajectory parameters
                                registerTrajectoryParameters(topologyFile, structure.getName());

                                log.info("Structure loaded for trajectory reconstruction: " + structure.getName());
                            }
                        } else {
                            log.warn("Could not find original PDB file for " + ss.name + ", asking user");

                            // Create a placeholder file for the dialog
                            File missingPdb = new File(topologyFile.getParentFile(), ss.name + ".pdb");
                            Set<File> missingFiles = new HashSet<>();
                            missingFiles.add(missingPdb);

                            // Use the WorkspaceFileNotFoundDialog instead of JFileChooser directly
                            MutableObject<File> selectedFile = new MutableObject<>();

                            EventQueueUtils.invokeAndWait(() -> {
                                WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(ss.name, missingFiles);
                                dlg.setVisible(true);

                                if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                                    File[] files = dlg.getFiles();
                                    if (files != null && files.length > 0) {
                                        selectedFile.setValue(files[0]);
                                    }
                                }
                            });

                            if (selectedFile.getValue() != null) {
                                // Load structure from user-selected PDB file
                                structures = loadStructureSync(selectedFile.getValue());

                                if (!structures.isEmpty()) {
                                    Structure structure = structures.get(0);

                                    // Set placeholder files as sources
                                    structure.setSources(sources);

                                    // Register with placeholder registry
                                    TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();
                                    registry.registerPdbFile(ss.name, selectedFile.getValue());

                                    // Register parameters
                                    registerTrajectoryParameters(topologyFile, structure.getName());

                                    log.info("Structure loaded from user-selected PDB for trajectory reconstruction: " + structure.getName());
                                }
                            } else {
                                log.warn("User canceled PDB selection, skipping trajectory structure: " + ss.name);
                            }
                        }
                    } else {
                        // Normal dynamics loading for regular files
                        structures = Collections.singletonList(
                                loadDynamicsSync(topologyFile, trajectoryFiles, StructureFileFormat.PDB).getStructure());
                    }
                } else {
                    structures = loadStructureSync(topologyFile);
                }
            } else { // AMBER, GROMACS, CHARMM
                StructureFileFormat format = storables.get(ss);

                if (format == null) {
                    if (ss.topologyFile.getName().toLowerCase().endsWith(".gro")
                            || ss.topologyFile.getName().toLowerCase().contains(".gro.")) {
                        format = StructureFileFormat.GROMACS;
                    } else if (ss.topologyFile.getName().toLowerCase().endsWith(".top")
                            || ss.topologyFile.getName().toLowerCase().contains(".top.")) {
                        format = StructureFileFormat.AMBER;
                    } else if (ss.topologyFile.getName().toLowerCase().endsWith(".psf")
                            || ss.topologyFile.getName().toLowerCase().contains(".psf.")) {
                        format = StructureFileFormat.CHARMM;
                    }
                }

                if (format != null) {
                    structures = Collections.singletonList(
                            loadDynamicsSync(ss.topologyFile, sources.toArray(new File[0]), format).getStructure());
                }
            }

            for (Structure s : structures) {
                s.setCurrentFrame(ss.curFrame);

                if (ss.active) {
                    active.add(s);
                }

                // rename loaded structure with stored name
                EventQueueUtils.invokeAndWait(() -> {
                    structureController.renameStructure(s, ss.name);
                });

                // add structure to load context
                context.addObject(ss, s);
            }

            i++;
        }

        modifiedSources = null;

        EventQueueUtils.invokeAndWait(() -> {
            // add and activate structures from workspace
            structureController.clearActiveStructures();
            if (!active.isEmpty()) {
                structureController.addActiveStructures(active);
            }
        });
    }

    /**
     * Create a directory structure for placeholders
     */
    private File createPlaceholderDirectory(String structureName) throws IOException {
        // Create a unique temp directory for this structure's placeholders
        File baseDir = new File(System.getProperty("java.io.tmpdir"), "nmanalyst_placeholders");
        baseDir.mkdirs();

        File structDir = new File(baseDir, structureName + "_placeholders");
        structDir.mkdirs();

        return structDir;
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
     * Find the original PDB file based on trajectory placeholder information
     * with enhanced cross-platform support
     *
     * @param placeholderFile The placeholder file
     * @param structureName The structure name
     * @return The original PDB file or null if not found
     */
    private File findOriginalPdbFile(File placeholderFile, String structureName) {
        log.info("Finding original PDB file for " + structureName + " from placeholder: "
                + (placeholderFile != null ? placeholderFile.getAbsolutePath() : "null"));

        // First check if sourcePattern contains a concatenated path
        String sourcePath = TrajectoryPlaceholderRegistry.getInstance().getSourcePattern(structureName);
        if (sourcePath != null) {
            log.info("Found source pattern: " + sourcePath);

            // Clean up concatenated paths
            if (sourcePath.contains(":\\") && sourcePath.contains("/")) {
                log.warn("Source pattern contains mixed path separators: " + sourcePath);

                // Extract the Windows or Unix path based on which appears to be dominant
                if (isWindowsOS()) {
                    // On Windows, extract Windows path
                    int driveIndex = sourcePath.indexOf(":\\");
                    if (driveIndex >= 1 && Character.isLetter(sourcePath.charAt(driveIndex - 1))) {
                        String windowsPath = sourcePath.substring(driveIndex - 1);
                        log.info("Extracted Windows path: " + windowsPath);

                        File sourceFile = new File(windowsPath);
                        if (sourceFile.exists()) {
                            return sourceFile;
                        }
                    }
                } else {
                    // On macOS, extract Unix path or convert Windows path
                    if (sourcePath.startsWith("/")) {
                        // Extract Unix path (everything before Windows path)
                        int windowsIndex = sourcePath.indexOf(":\\");
                        if (windowsIndex > 0) {
                            String unixPath = sourcePath.substring(0, windowsIndex - 1);
                            log.info("Extracted Unix path: " + unixPath);

                            File sourceFile = new File(unixPath);
                            if (sourceFile.exists()) {
                                return sourceFile;
                            }
                        } else {
                            // Try the entire path as Unix
                            File sourceFile = new File(sourcePath);
                            if (sourceFile.exists()) {
                                return sourceFile;
                            }
                        }
                    } else if (sourcePath.indexOf(":\\") >= 1) {
                        // Convert Windows path to macOS path
                        String macPath = convertWindowsPathToMacOS(sourcePath);
                        if (macPath != null) {
                            log.info("Converted Windows path to macOS: " + macPath);

                            File sourceFile = new File(macPath);
                            if (sourceFile.exists()) {
                                return sourceFile;
                            }
                        }
                    }
                }
            } else {
                // Regular path, try it directly
                File sourceFile = new File(sourcePath);
                if (sourceFile.exists()) {
                    return sourceFile;
                }
            }
        }

        // Strategy 2: Try TrajectoryPlaceholderRegistry's enhanced getOriginalPdbFile
        File pdbFile = TrajectoryPlaceholderRegistry.getInstance().getOriginalPdbFile(structureName);
        if (pdbFile != null && pdbFile.exists()) {
            log.info("Found original PDB file via registry: " + pdbFile.getAbsolutePath());
            return pdbFile;
        }

        // Strategy 3: Try to find the base PDB in the same directory as placeholders
        if (placeholderFile != null) {
            File parentDir = placeholderFile.getParentFile();
            if (parentDir != null && parentDir.exists()) {
                // Look for structureName.pdb
                File candidateFile = new File(parentDir, structureName + ".pdb");
                if (candidateFile.exists()) {
                    log.info("Found PDB in placeholder directory: " + candidateFile.getAbsolutePath());
                    return candidateFile;
                }
            }
        }

        // Strategy 4: Try standard directories with structure name
        List<File> standardDirs = getStandardSearchDirectories();
        for (File dir : standardDirs) {
            if (dir.exists() && dir.isDirectory()) {
                File candidate = new File(dir, structureName + ".pdb");
                if (candidate.exists()) {
                    log.info("Found PDB in standard directory: " + candidate.getAbsolutePath());
                    return candidate;
                }
            }
        }

        // Strategy 5: Use CrossPlatformPathResolver as a last resort
        try {
            CrossPlatformPathResolver resolver
                    = (CrossPlatformPathResolver) PathResolverFactory.getInstance();

            Optional<File> resolved = resolver.findFileByName(structureName + ".pdb", structureName);
            if (resolved.isPresent()) {
                log.info("Found PDB using CrossPlatformPathResolver: " + resolved.get().getAbsolutePath());
                return resolved.get();
            }
        } catch (Exception e) {
            log.warn("Error using CrossPlatformPathResolver: " + e.getMessage());
        }

        // Not found
        log.warn("Could not find original PDB file for " + structureName);
        return null;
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
    private void registerTrajectoryParameters(File placeholderFile, String structureName) {
        TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();

        // Register source pattern
        registry.registerSourcePattern(structureName, placeholderFile.getAbsolutePath());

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

            return dataFiles;
        }

        return dataFiles;
    }

    /**
     * Handle loading a structure using trajectory placeholders with enhanced
     * cross-platform support
     *
     * @param ss The storable structure
     * @param sources The list of source files
     * @return True if the structure was loaded successfully using placeholders
     */
    private boolean handleTrajectoryPlaceholders(StorableStructure ss, List<File> sources) throws StructureLoaderException {
        // Check inputs
        if (ss == null || sources == null || sources.isEmpty()) {
            return false;
        }

        // Get the first source (expected to be the placeholder file)
        File file = sources.get(0);

        // Skip if not a placeholder
        if (!isTrajectoryPlaceholder(file)) {
            return false;
        }

        log.info("Detected trajectory placeholders for " + ss.name);

        // Create temporary directory for placeholder files
        File tempDir = createTempDirectory(ss.name);
        if (tempDir == null) {
            log.warn("Failed to create temporary directory for " + ss.name);
            return false;
        }

        // Find the original PDB file
        File originalPdbFile = findOriginalPdbFile(file, ss.name);

        if (originalPdbFile != null && originalPdbFile.exists()) {
            log.info("Found original PDB file: " + originalPdbFile.getAbsolutePath());

            // Load structure from original PDB file
            List<Structure> structures = loadStructureSync(originalPdbFile);

            if (!structures.isEmpty()) {
                Structure structure = structures.get(0);

                // Create placeholder files
                List<File> placeholderFiles = new ArrayList<>();
                for (int i = 0; i < sources.size(); i++) {
                    File placeholder = new File(tempDir, ss.name + "_" + i + "_"
                            + sources.get(i).getAbsolutePath().replace(':', '_')
                                    .replace('\\', '_')
                                    .replace('/', '_'));
                    placeholderFiles.add(placeholder);

                    // Mark as placeholder to ensure isTrajectoryPlaceholder returns true
                    TrajectoryPlaceholderRegistry.getInstance().markAsPlaceholder(placeholder);
                }

                // Set placeholder files as sources
                structure.setSources(sources);

                // Register with placeholder registry
                TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();
                registry.registerPlaceholderFiles(ss.name, placeholderFiles);
                registry.registerPdbFile(ss.name, originalPdbFile);

                // Get source pattern from first placeholder
                String sourcePattern = extractSourcePatternFromPlaceholder(sources.get(0));
                if (sourcePattern != null) {
                    registry.registerSourcePattern(ss.name, sourcePattern);
                }

                // Mark as loaded
                registry.markStructureLoaded(ss.name, structure);

                log.info("Successfully loaded structure from trajectory placeholders: " + ss.name);
                return true;
            }
        } else {
            log.warn("Could not find original PDB file for " + ss.name + ", asking user");

            // Create a placeholder file for the dialog
            File missingPdb = new File(tempDir, ss.name + ".pdb");
            Set<File> missingFiles = new HashSet<>();
            missingFiles.add(missingPdb);

            // Use the WorkspaceFileNotFoundDialog
            MutableObject<File> selectedFile = new MutableObject<>();

            try {
                EventQueueUtils.invokeAndWait(() -> {
                    WorkspaceFileNotFoundDialog dlg = new WorkspaceFileNotFoundDialog(ss.name, missingFiles);
                    dlg.setVisible(true);

                    if (dlg.getReturnStatus() == AbstractDialog.RET_OK) {
                        File[] files = dlg.getFiles();
                        if (files != null && files.length > 0) {
                            selectedFile.setValue(files[0]);
                        }
                    }
                });
            } catch (Exception e) {
                log.error("Error showing file dialog: " + e.getMessage());
                return false;
            }

            if (selectedFile.getValue() != null) {
                // Load structure from user-selected PDB file
                List<Structure> structures = loadStructureSync(selectedFile.getValue());

                if (!structures.isEmpty()) {
                    Structure structure = structures.get(0);

                    // Set placeholder files as sources
                    structure.setSources(sources);

                    // Register with placeholder registry
                    TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();
                    registry.registerPdbFile(ss.name, selectedFile.getValue());

                    // Register parameters
                    String sourcePattern = extractSourcePatternFromPlaceholder(sources.get(0));
                    if (sourcePattern != null) {
                        registry.registerSourcePattern(ss.name, sourcePattern);
                    }

                    // Mark as loaded
                    registry.markStructureLoaded(ss.name, structure);

                    log.info("Structure loaded from user-selected PDB for trajectory reconstruction: " + structure.getName());
                    return true;
                }
            } else {
                log.warn("User canceled PDB selection, skipping trajectory structure: " + ss.name);
            }
        }

        return false;
    }

    /**
     * Creates a temporary directory for placeholder files
     */
    private File createTempDirectory(String structureName) {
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

    @Override
    public void loadExtraData(File directory) throws Exception {
        File importDir = new File(workspaceController.getCaverHomeFolder(), "import");
        File extraDataDir = new File(importDir, new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()));

        // TODO do not create the dir if not needed
        extraDataDir.mkdirs();

        modifiedSources = new ArrayList<>();
        for (File indexedDir : directory.listFiles()) {
            File[] sublist = indexedDir.listFiles();
            for (File f : sublist) {
                List<File> files = new ArrayList<>();
                File moveTo = new File(extraDataDir, f.getName());
                if (f.isDirectory()) {
                    try {
                        moveDirectory(f, moveTo);
                    } catch (FileAlreadyExistsException ex) {
                        // extra data dir should be unique
                    }
                    files.addAll(Arrays.asList(moveTo.listFiles()));
                } else {
                    try {
                        Files.move(f.toPath(), moveTo.toPath());
                    } catch (FileAlreadyExistsException ex) {
                        // extra data dir should be unique
                    }
                    files.add(moveTo);
                }
                modifiedSources.add(files);
            }
        }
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
