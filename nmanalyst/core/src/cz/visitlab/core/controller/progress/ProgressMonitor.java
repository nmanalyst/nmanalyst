package cz.visitlab.core.controller.progress;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.util.Cancellable;

/**
 * A custom implementation of {@link ProgressListener} allowing to track the
 * progress of the currently running asynchronous tasks.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid ">Adam Jurčík</a>
 */
public class ProgressMonitor implements ProgressListener {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The list of task that are monitored.
     */
    protected final List<ListenableCallable<?>> listenableTasks;
    /**
     * The progress handle that is used for the output.
     */
    protected final ProgressHandle ph;
    /**
     * The progress counter.
     */
    volatile int progress = 0;
    /**
     * The flag determining whether there is a running task.
     */
    volatile boolean running = true;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ProgressMonitor}.
     *
     * @param message the default message for the progress handle
     * @param tasks the list of task to be monitored
     * @param cancellation either {@code null}, if the task cannot be cancelled
     * or an instance of {@link Cancellable} that will be called when user
     * triggers cancel of the task
     */
    public ProgressMonitor(String message, Collection<? extends Callable<?>> tasks, Cancellable cancellation) {
        // Gets tasks that will report progress.
        listenableTasks = tasks.stream()
                .filter(t -> t instanceof ListenableCallable<?>)
                .map(t -> (ListenableCallable<?>) t)
                .collect(Collectors.toList());

        // Starts listening to tasks that will report progress.
        listenableTasks.forEach(t -> t.registerListener(this));

        // Creates progress handle.
        ph = ProgressHandleFactory.createHandle(message, cancellation);
        ph.start();

        // Switches to determinate if there are workunits to report.
        int workunits = listenableTasks.stream()
                .mapToInt(t -> t.getWorkunits())
                .sum();
        if (workunits > 0) {
            ph.switchToDeterminate(workunits);
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Finish the tracking of the associated tasks and removes progress bar from
     * the UI.
     */
    public void finish() {
        synchronized (this) {
            running = false;
            ph.finish();
        }
    }

    @Override
    protected void finalize() throws Throwable {
        finish();
        super.finalize();
    }

//==============================================================================
// ProgressListener
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the cumulative number of workunits completed so far by all
     * traced tasks is computed. If the obtained number is larger then the
     * previously reported amount, the progress bar is updated.
     */
    @Override
    public void progressChanged(int progress) {
        synchronized (this) {
            if (running) {
                int totalProgress = listenableTasks.stream()
                        .mapToInt(t -> t.getProgress())
                        .sum();

                if (totalProgress > this.progress) {
                    this.progress = totalProgress;
                    ph.progress(this.progress);
                }
            }
        }
    }
}
