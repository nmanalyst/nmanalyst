package com.caversoft.loader;

import com.caversoft.loader.exception.StructureExportException;
import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.loader.io.ConcatAtomPositionsInput;
import com.caversoft.loader.pdb.PDBStructureExporter;
import com.caversoft.structure.Structure;
import com.caversoft.structure.exception.StructureInconsistenceException;
import com.caversoft.structure.io.RandomAccessAtomPositionsInput;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.tertiary.BufferedAtomPositions;
import java.awt.EventQueue;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import javax.vecmath.Vector3f;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.awt.StatusDisplayer;

/**
 * Implements common dynamic loader methods.
 * <p>
 * TODO comment
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurcik</a>
 */
public abstract class AbstractDynamicsLoader extends AbstractStructureLoader
        implements DynamicsLoader, DynamicsConverter {
    
    /**
     * Number of checked snapshots when reading trajectory.
     */
    private static final int CHECK_SNAPSHOT_COUNT = 4;
    
    // FIXME move convert to LoaderController
    private ProgressHandle convertProgress;
    private int convertedSnapshotCount;
    
    /**
     * @inhreritDoc
     * <p>
     * This implementation throws {@link UnsuportedOperationException} directly,
     * and it has to be overriden by an implemetation which supports loading
     * dynamics from a single file.
     */
    @Override
    public Future<DynamicsResult> loadDynamics(File file, int snapshotLimit) {
        // do not start "unsupported" load task, throw directly instead
        throw new UnsupportedOperationException("Loading dynamics from single file is not supported");
    }
    
    @Override
    public DynamicsResult loadDynamicsSync(File file, int snapshotLimit)
            throws StructureLoaderException {
        // do not start "unsupported" load task, throw directly instead
        throw new UnsupportedOperationException("Loading dynamics from single file is not supported");
    }
    
    @Override
    public Future<DynamicsResult> loadDynamics(File topology, File[] trajectoryFiles, int snapshotLimit) {
        if (topology == null) {
            throw new IllegalArgumentException("topology is null");
        }
        if (trajectoryFiles == null || trajectoryFiles.length == 0) {
            throw new IllegalArgumentException("trajectoryFiles is null or empty");
        }
        
        return submitLoadDynamicsTask(topology, trajectoryFiles, snapshotLimit);
    }
    
    @Override
    public DynamicsResult loadDynamicsSync(File topology, File[] trajectoryFiles, int snapshotLimit)
            throws StructureLoaderException {
        
        try {
            return loadDynamics(topology, trajectoryFiles, snapshotLimit).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }
    
    protected Future<DynamicsResult> submitLoadDynamicsTask(final File topology, final File[] trajectoryFiles, final int snapshotLimit) {
        Callable<DynamicsResult> c =
                () -> loadDynamicsImpl(topology, trajectoryFiles, snapshotLimit);
        
        return submitLoadTask(c, topology, trajectoryFiles);
    }
    
    protected abstract DynamicsResult loadDynamicsImpl(File topology, File[] trajectoryFiles, int snapshotLimit)
            throws Exception;
    
    protected Future<DynamicsResult> submitLoadTask(Callable<DynamicsResult> callable, final File topology, final File[] trajectoryFiles) {
        final FutureTask<DynamicsResult> future = new FutureTask<>(callable);
        
        task = rp.create(future);
        task.addTaskListener(t -> {
            try {
                DynamicsResult result = future.get();
                int trimmedAtoms = result.getTopologyAtoms() - result.getTrajectoryAtoms();
                fireStructureLoaded(StructureLoaderEvent.dynamicsLoaded(topology, trajectoryFiles, trimmedAtoms, result.getStructure()));
            } catch (InterruptedException ex) {
                // task already finished
            } catch (ExecutionException ex) {
                fireStructureLoadingFailed(StructureLoaderEvent.dynamicsFailed(topology, trajectoryFiles, ex.getCause()));
            }
        });
        task.schedule(0);
        
        return future;
    }
    
    protected Structure loadTopology(File file) throws StructureLoaderException, InterruptedException {
        Structure structure = loadStructureImpl(file).get(0);
        structure.setTopologySource(file);
        
        return structure;
    }
    
    /**
     * Loads topology data from the source file and adds them to given
     * structure.
     *
     * @param file source topology file
     * @param structure structure to which the topology data will be added
     * @param snapshotLimit maximal number of loaded snapshots; if -1, no limit
     * is set
     * 
     * @throws StructureLoaderException
     * @throws StructureInconsistenceException
     * @throws InterruptedException loading was canceled
     */
    protected void loadTrajectory(File file, Structure structure, int snapshotLimit)
            throws StructureLoaderException, StructureInconsistenceException, InterruptedException {
        
        try {
            loadOrExportTrajectory(file, structure, snapshotLimit, null);
        } catch (StructureExportException ex) {
            // does not happen, not exporting here
        }
    }

    /**
     * Loads topology data from the source file and adds them to given
     * structure.
     *
     * @param file
     * @param structure
     * @param snapshotLimit
     * @param exportDir
     * 
     * @throws StructureLoaderException
     * @throws StructureInconsistenceException
     * @throws StructureExportException
     * @throws InterruptedException
     */
    protected abstract void loadOrExportTrajectory(File file, Structure structure, int snapshotLimit, File exportDir)
            throws StructureLoaderException, StructureInconsistenceException, StructureExportException, InterruptedException;
    
    @Override
    public void convertDynamicsToPDBSequence(final File topology, final File[] trajectoryFiles, final File dir) {
        convertProgress = ProgressHandleFactory.createHandle("Exporting into PDBs (analyzing)", () -> {
            boolean state = false;
            if (task != null) {
                state = task.cancel();
            }
            return state;
        });

        final MutableBoolean succeeded = new MutableBoolean(true);
        
        Runnable r = () -> {
            convertProgress.start();
            try {
                Structure structure = loadStructureImpl(topology).get(0);
                int totalSnapCount = countSnapshots(structure, trajectoryFiles);
                
                convertedSnapshotCount = 0;
                convertProgress.switchToDeterminate(totalSnapCount);
                convertProgress.setDisplayName("Exporting into PDBs (" + totalSnapCount + " snapshots)");
                
                for (File file : trajectoryFiles) {
                    loadOrExportTrajectory(file, structure, -1, dir);
                }
            } catch (StructureLoaderException | StructureInconsistenceException | StructureExportException ex) {
                succeeded.setValue(false);
                String trajectories = StringUtils.join(trajectoryFiles, ", ");
                log.error("Exporting to PDBs failed: " + trajectories + ". " + ex.getMessage());
            } catch (InterruptedException ex) {
                String trajectories = StringUtils.join(trajectoryFiles, ", ");
                log.info("Exporting to PDBs cancelled: " + trajectories + ".");
            }
        };

        task = rp.create(r);
        task.addTaskListener(t -> {
            EventQueue.invokeLater(() -> {
                if (succeeded.booleanValue()) {
                    StatusDisplayer.getDefault().setStatusText("Exporting into PDBs finished: " + dir.getPath() + ".");
                } else {
                    StatusDisplayer.getDefault().setStatusText("Exporting into PDBs failed: " + dir.getPath() + ".");
                }
            });
            convertProgress.finish();
            convertProgress = null;
        });

        // start the task
        task.schedule(0);
    }
    
    protected void exportStructureToPDB(Structure structure, File dir) throws StructureExportException {
        // export snapshot to PDB
        File file = new File(dir, PDBStructureExporter.getFileName(structure, convertedSnapshotCount++));
        new PDBStructureExporter().exportStructure(structure, structure.getSnapshotCount() - 1, file);
        // change progress
        convertProgress.progress(convertedSnapshotCount);
    }
    
    /**
     * Counts snapshots of a trajectory. The implementation of the method might
     * not be optimal in a way that whole trajectory files might be read to count
     * the snapshots.
     * 
     * @param structure
     * @param trajectoryFiles
     * 
     * @return snapshot count
     * 
     * @throws StructureLoaderException
     * @throws StructureInconsistenceException 
     * @throws InterruptedException 
     */
    protected abstract int countSnapshots(Structure structure, File[] trajectoryFiles)
            throws StructureLoaderException, StructureInconsistenceException, InterruptedException;
    
    /**
     * Checks first CHECK_SNAPSHOT_COUNT snapshots of trajectory. The method can
     * be used to test trajectory data, e.g., its format, before the loader
     * returns the loaded structure. The method is useful when employing random
     * access to the trajectory data.
     * 
     * @param in trajectory data input
     * 
     * @throws StructureLoaderException
     */
    protected void checkTrajectory(RandomAccessAtomPositionsInput in) throws StructureLoaderException {
        try {
            int snapshotCount = Math.min(in.getSnapshotCount(), CHECK_SNAPSHOT_COUNT);
            for (int s = 0; s < snapshotCount; s++) {
                in.readPositions(s);
            }
        } catch (Exception ex) {
            throw new StructureLoaderException("Input corrupted", ex);
        }
    }
    
    /**
     * Trims a structure so that it contains at most {@code maxAtoms} atoms.
     * 
     * @param structure
     * @param maxAtoms
     */
    protected void trimStructure(Structure structure, int maxAtoms) {
        if (maxAtoms < 0) {
            throw new IllegalArgumentException("Invalid limit number of atoms: " + maxAtoms);
        }
        List<Atom> allAtoms = structure.getAllAtoms();
        int na = allAtoms.size();
        if (na > maxAtoms) {
            log.warn("Removing " + (na - maxAtoms) + " trailing atoms"
                    + " from the structure " + structure.getName()
                    + " because their positions are not in the trajectory file.");
            structure.removeAtoms(new ArrayList<>(allAtoms.subList(maxAtoms - 1, na)));
        }
    }
    
    /**
     * Creates new {@link BufferedAtomPositions}. If there are two or more
     * inputs they are concatenated using {@link ConcatAtomPositionsInput}.
     * 
     * @param structure
     * @param inputs
     * 
     * @return
     * 
     * @throws IOException 
     */
    protected BufferedAtomPositions newBufferedAtomPositions(Structure structure,
            List<RandomAccessAtomPositionsInput> inputs) throws IOException {
        
        if (inputs.isEmpty()) {
            throw new IllegalArgumentException("inputs is empty");
        }
        if (inputs.size() > 1) {
            return new BufferedAtomPositions(new ConcatAtomPositionsInput(inputs), structure);
        } else {
            return new BufferedAtomPositions(inputs.get(0), structure);
        }
    }
    
    protected List<File> getTrajectorySources(File[] trajectories, List<RandomAccessAtomPositionsInput> inputs)
            throws IOException {
        
        List<File> sources = new ArrayList<>();
        for (int i = 0; i < trajectories.length; i++) {
            String trajectoryPath = trajectories[i].getPath();
            int snapshots = inputs.get(i).getSnapshotCount();
            for (int s = 0; s < snapshots; s++) {
                sources.add(new File(trajectoryPath  + "[" + s + "]"));
            }
        }
        return sources;
    }
    
    /**
     * Adds a snapshot to a structure.
     * 
     * @param structure
     * @param positions
     * @param index
     * @param source
     * 
     * @throws StructureInconsistenceException 
     */
    protected void addSnapshot(Structure structure, List<Vector3f> positions, int index, File source)
            throws StructureInconsistenceException {
        
        try {
            addOrExportSnapshot(structure, positions, index, source, null);
        } catch (StructureExportException ex) {
            // never happens, we are not exporting
        }
    }
    
    /**
     * Exports the first snapshot of the structure to a file.
     * 
     * @param structure
     * @param positions
     * @param source
     * @param exportDir
     * 
     * @throws StructureInconsistenceException
     * @throws StructureExportException 
     */
    protected void exportSnapshot(Structure structure, List<Vector3f> positions, File source, File exportDir)
            throws StructureInconsistenceException, StructureExportException {
        
        if (exportDir == null) {
            throw new IllegalArgumentException("exportDir is null");
        }
        addOrExportSnapshot(structure, positions, 0, source, exportDir);
    }
    
    /**
     * Adds a snapshot to a structure or exports it to a file.
     * 
     * @param structure
     * @param positions
     * @param index
     * @param source
     * @param exportDir
     * 
     * @throws StructureInconsistenceException
     * @throws StructureExportException 
     */
    protected void addOrExportSnapshot(Structure structure, List<Vector3f> positions, int index, File source, File exportDir)
            throws StructureInconsistenceException, StructureExportException {
        
        if (structure.getAtomCount() != positions.size()) {
            throw new StructureInconsistenceException("Count of atoms in topology and trajectory differ!");
        }

        structure.addSource(new File(source.getName() + "[" + index + "]"));
        structure.addSnapshot(positions);

        if (exportDir != null) {
            exportStructureToPDB(structure, exportDir);
            structure.removeSnapshot(0);
        }
    }
    
    @Override
    public void close() throws IOException {
        // default implementation for loaders that do not need to close their resources
    }
    
}
