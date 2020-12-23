package com.caversoft.loader;

import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import org.openide.util.RequestProcessor;

/**
 * Abstract structure loader.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public abstract class AbstractStructureLoader implements StructureLoader {

    /**
     * Log.
     */
    protected final Log log = new Log(getClass().getName());
    
    /**
     * Support for running loading in background.
     */
    protected RequestProcessor rp = new RequestProcessor("CA-Loader", 1, true);
    protected RequestProcessor.Task task;
    
    /**
     * Listeners.
     */
    protected List<StructureLoaderListener> listeners = new ArrayList<>();

    /**
     * Cancels currently processed task.
     *
     * @return true in case of success, false otherwise
     */
    @Override
    public boolean cancel() {
        if (task == null) {
            return false;
        }
        return task.cancel();
    }

    @Override
    public void addStructureLoaderListener(StructureLoaderListener l) {
        listeners.add(l);
    }

    @Override
    public void removeStructureLoaderListener(StructureLoaderListener l) {
        listeners.remove(l);
    }

    @Override
    public Future<List<Structure>> loadStructure(File file) {
        if (file == null) {
            throw new IllegalArgumentException("file is null");
        }
        
        Callable<List<Structure>> c = () -> loadStructureImpl(file);
        
        return submitLoadTask(c, file);
    }
    
    /**
     * Loads the structure file and creates structure(s).
     *
     * @param file source topology file
     * 
     * @return list of loaded structures
     * 
     * @throws StructureLoaderException on error in data
     * @throws InterruptedException on cancellation
     */
    protected abstract List<Structure> loadStructureImpl(File file)
            throws StructureLoaderException, InterruptedException;
    
    @Override
    public List<Structure> loadStructureSync(File file) throws StructureLoaderException {
        try {
            return loadStructure(file).get();
        } catch (InterruptedException | ExecutionException ex) {
            throw new StructureLoaderException("Structure loading failed", ex);
        }
    }
    
    protected Future<List<Structure>> submitLoadTask(Callable<List<Structure>> callable, final File topology) {
        FutureTask<List<Structure>> future = new FutureTask<>(callable);
        
        task = rp.create(future);
        task.addTaskListener(t -> {
            try {
                List<Structure> structures = future.get();
                fireStructureLoaded(StructureLoaderEvent.structuresLoaded(topology, structures));
            } catch (InterruptedException ex) {
                // never happens since loading is already finished
            } catch (ExecutionException ex) {
                fireStructureLoadingFailed(StructureLoaderEvent.structureFailed(topology, ex.getCause()));
            }
        });
        task.schedule(0);
        
        return future;
    }
    
    protected void fireStructureLoaded(StructureLoaderEvent e) {
        for (StructureLoaderListener l : listeners) {
            l.structureLoaded(e);
        }
    }
    
    protected void fireStructureLoadingFailed(StructureLoaderEvent e) {
        for (StructureLoaderListener l : listeners) {
            l.structureLoadingFailed(e);
        }
    }
    
    /**
     * Utility method to close resource without throwing an exception.
     * 
     * @param closeable 
     */
    protected void closeQuietly(AutoCloseable closeable) {
        try {
            closeable.close();
        } catch (Exception ex) {
            // ignore
        }
    }
    
}
