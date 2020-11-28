package cz.caver.core.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class ListenableCallable<T> implements Callable<List<T>> {
    /**
     * Total workunits of this callable.
     */
    private final int workunits;
    /**
     * Current progress. Volatile = writes will be visible to other threads.
     */
    private volatile int progress = 0;
    /**
     * Progress listeners. <b>Note:</b> The listeners will be notified on the callable's thread.
     */
    private List<ProgressListener> progressListeners;
    /**
     * Chunk listeners. <b>Note:</b> The listeners will be notified on the callable's thread.
     */
    private List<ChunkListener<T>> chunkListeners;

    public ListenableCallable(int workunits) {
        this.workunits = workunits;
    }

    public int getWorkunits() {
        return workunits;
    }

    public int getProgress() {
        return progress;
    }

    public void addChunkListener(ChunkListener<T> listener) {
        if (chunkListeners == null) {
            chunkListeners = new ArrayList<>();
        }
        chunkListeners.add(listener);
    }

    public void addProgressListener(ProgressListener listener) {
        if (progressListeners == null) {
            progressListeners = new ArrayList<>();
        }
        progressListeners.add(listener);
    }

    protected void publish(List<T> chunks) {
        if (chunkListeners != null) {
            chunkListeners.forEach(l -> l.chunksAvailable(chunks));
        } else {
            // TODO add log.
            //log.warn("No chunk listener available, notification was ignored.");
        }
    }

    protected void progress(int workunits) {
        progress += workunits;
        progressListeners.forEach(l -> l.progressChanged(progress));
    }

}
