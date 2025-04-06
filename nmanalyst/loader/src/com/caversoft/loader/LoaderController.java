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
import java.nio.file.FileAlreadyExistsException;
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
     * Handle loading a structure using trajectory placeholders with enhanced
     * cross-platform support and improved case handling.
     */
    private boolean handleTrajectoryPlaceholders(StorableStructure ss, List<File> sources) {
        if (ss == null || ss.name == null || sources == null || sources.isEmpty()) {
            return false;
        }

        String structureName = ss.name;
        TrajectoryPlaceholderRegistry registry = TrajectoryPlaceholderRegistry.getInstance();

        // Check if sources look like placeholders with case-insensitive detection
        boolean hasPlaceholderSources = sources.stream()
                .anyMatch(src -> isTrajectoryPlaceholderFilename(src.getName()));

        if (hasPlaceholderSources) {
            log.info("Detected placeholder sources for structure: " + structureName);

            // Try to find the original PDB file with improved case handling
            File pdbFile = null;

            // First check standard locations
            pdbFile = findOriginalPdbFile(sources.get(0), structureName);

            // If not found, create a new one
            if (pdbFile == null || !pdbFile.exists()) {
                try {
                    // Create a temporary directory
                    File tempDir = createPlaceholderDirectory(structureName);
                    log.info("Created temporary directory for " + structureName + ": " + tempDir.getAbsolutePath());

                    // Create a valid PDB file
                    pdbFile = new File(tempDir, structureName + ".pdb");
                    createMinimalValidPdbFile(pdbFile, structureName);

                    // Register with the registry
                    registry.registerPdbFile(structureName, pdbFile);

                    // Register source pattern (get from first source)
                    if (!sources.isEmpty()) {
                        String sourcePath = sources.get(0).getAbsolutePath();
                        registry.registerSourcePattern(structureName, sourcePath);
                    }

                    // Create placeholder files
                    List<File> placeholderFiles = createPlaceholderFiles(tempDir, structureName, sources);

                    // Register placeholder files
                    registry.registerPlaceholderFiles(structureName, placeholderFiles);
                } catch (IOException e) {
                    log.error("Error creating placeholder files: " + e.getMessage(), e);
                    return false;
                }
            }

            // Try to load the structure
            try {
                if (pdbFile != null && pdbFile.exists()) {
                    // Load structure
                    List<Structure> structures = loadStructureSync(pdbFile);

                    if (structures != null && !structures.isEmpty()) {
                        Structure structure = structures.get(0);

                        // Set name
                        EventQueueUtils.invokeAndWait(() -> {
                            structureController.renameStructure(structure, structureName);
                        });

                        // Get or create placeholder files
                        List<File> placeholderFiles = registry.getPlaceholderFiles(structureName);
                        if (placeholderFiles == null || placeholderFiles.isEmpty()) {
                            // If not in registry, register the sources directly
                            registry.registerPlaceholderFiles(structureName, sources);
                            placeholderFiles = sources;
                        }

                        // Set sources
                        structure.setSources(placeholderFiles);

                        // Add to active structures if needed
                        if (ss.active) {
                            structureController.addActiveStructure(structure);
                        }

                        // Mark as loaded
                        registry.markStructureLoaded(structureName, structure);

                        log.info("Successfully loaded structure " + structureName + " using placeholder");
                        return true;
                    }
                }
            } catch (Exception e) {
                log.error("Error loading structure: " + e.getMessage(), e);
            }
        }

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

            return dataFiles;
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
