package cz.visitlab.core.controller.progress;

import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import cz.visitlab.core.controller.progress.ChunkListener;
import cz.visitlab.core.controller.progress.ProgressListener;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * A custom implementation of {@link Callable} interface that allows to monitor and report the progress.
 *
 * @param <T> the result type of method {@code call}, note that the call method will return List<T>
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class ListenableCallable<T> extends NotificationBroadcasterAdapter implements Callable<List<T>> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Total workunits of this callable.
     */
    private final int workunits;
    /**
     * Current progress. Volatile = writes will be visible to other threads.
     */
    private volatile int progress = 0;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ListenableCallable} with an expected number of workunits.
     *
     * @param workunits the expected number of workunits
     */
    public ListenableCallable(int workunits) {
        this.workunits = workunits;
    }

//==============================================================================
// Getters & Setters
//==============================================================================
    /**
     * Returns an expected number of workunits.
     *
     * @return the number of workunits
     */
    public int getWorkunits() {
        return workunits;
    }

    /**
     * Returns a current progress.
     *
     * @return the current progress
     */
    public int getProgress() {
        return progress;
    }

    /**
     * Notifies all registered listeners that there are new chunks of data available.
     * <b>Note:</b> The listeners will be notified on the callable's thread.
     *
     * @param chunks the chunks to publish
     */
    protected void publish(List<T> chunks) {
        getSpecificListeners(ChunkListener.class).forEach(l -> l.chunksAvailable(chunks));
        // TODO add log.
        //log.warn("No chunk listener available, notification was ignored.");
    }

    /**
     * Notify the listeners user about the completed workunits.
     * <b>Note:</b> The listeners will be notified on the callable's thread.
     *
     * @param workunits the cumulative number of workunits completed so far
     */
    protected void progress(int workunits) {
        progress += workunits;
        getSpecificListeners(ProgressListener.class).forEach(l -> l.progressChanged(progress));
    }

}
