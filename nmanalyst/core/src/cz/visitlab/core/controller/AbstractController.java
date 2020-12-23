package cz.visitlab.core.controller;

import cz.visitlab.core.controller.progress.ListenableRunnable;
import cz.visitlab.core.controller.progress.ProgressMonitor;
import cz.visitlab.core.events.NotificationBroadcasterAdapter;
import com.caversoft.core.utilities.PromiseUtils;
import cz.visitlab.core.assertion.Assert;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.NonNull;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.MultitargetException;
import net.tascalate.concurrent.Promise;
import org.openide.util.RequestProcessor;
import org.openide.windows.WindowManager;

/**
 * The abstract base class for all controllers. It extends {@link NotificationBroadcasterAdapter} to ensure that each
 * controller can register event listeners. In addition it provides means to run asynchronous requests through a request
 * processor.
 * <p>
 * Note that a proper @ServiceProvider(service = XXX.class) annotation has to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 * @author <a href="mailto:author06@nmanalyst.invalid ">Adam Jurčík</a>
 */
public abstract class AbstractController extends NotificationBroadcasterAdapter {

//==============================================================================
// Factory Template
//==============================================================================
//    /**
//     * Returns a default instance of this controller using the lookup API.
//     *
//     * @return the default instance of this controller
//     */
//    public final static AbstractController getDefault() {
//        return Lookup.getDefault().lookup(AbstractController.class);
//    }
//==============================================================================
// Variables
//==============================================================================
    /**
     * Logging.
     */
    protected final Logger Log = Logger.getLogger(getClass().getName());
    /**
     * The request processor which is capable to perform asynchronous requests in a dedicated thread pool.
     */
    protected final RequestProcessor requestProcessor;
    /**
     * The currently running asynchronous tasks.
     * <p>
     * Retrieving both {@link RequestProcessor.Task} and {@link Promise} interfaces for a task would be hard and dirty.
     * Moreover, {@link Promise}s are more general than {@link RequestProcessor#Task}s.
     */
    protected Set<Promise<?>> tasks = ConcurrentHashMap.newKeySet();

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link AbstractController} with a single asynchronous request allowed to run at a time.
     */
    protected AbstractController() {
        this(1);
    }

    /**
     * Constructs a new {@link AbstractController} with defined amount of asynchronous requests allowed to run in
     * parallel.
     *
     * @param throughtput the maximal number of asynchronous requests allowed to run in parallel
     */
    protected AbstractController(int throughtput) {
        requestProcessor = new RequestProcessor(getClass().getSimpleName() + "-Tasks", throughtput, true);
    }

//==============================================================================
// Static Methods
//==============================================================================
    /**
     * Converts a specified {@link Runnable} to a {@link Callable} instance.
     *
     * @param runnable the runnable to convert
     *
     * @return the converted callable instance
     */
    private static Callable<List<Void>> toCallable(@NonNull Runnable runnable) {
        if (runnable instanceof ListenableRunnable) {
            return (ListenableRunnable) runnable;
        } else {
            return () -> {
                runnable.run();
                return Collections.emptyList();
            };
        }
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * This method is invoked after an asynchronous task is finished. The method is called on UI thread and the default
     * implementation does nothing.
     */
    protected void onAsynchronousTaskFinished() {
    }

    /**
     * The starting point for running any asynchronous code in the controller.
     *
     * @param message  the initial message for progress handle
     * @param callable the callable that should be executed on dedicated thread
     *
     * @return promise which can be used to cancel the task or chain other tasks
     */
    protected <T> Promise<T> computeAsyncTask(@NonNull String message, @NonNull Callable<T> callable) {
        return computeAsyncTask(message, Collections.singleton(callable))
                .thenApply(r -> r.get(0));
    }

    /**
     * The starting point for running any asynchronous code in this controller. This method can be used to execute
     * multiple sub tasks as {@code callables} in parallel.
     * <p>
     * @TODO allow running of multiple task sets with multiple progress handles
     *
     * @param <T>       the type of the computation result
     * @param message   the initial message for progress handle
     * @param callables the callables that should be executed on dedicated threads
     *
     * @return promise which can be used to cancel the task or chain other tasks
     *
     * @throws IllegalArgumentException if {@code callables} is empty
     */
    protected <T> Promise<List<T>> computeAsyncTask(@NonNull String message, @NonNull Collection<? extends Callable<T>> callables) {
        Assert.nonEmpty(callables, "callables");

        if (!tasks.isEmpty()) {
            Logger.getLogger(getClass().getName()).log(Level.WARNING, "there is already task running");
        }

        ProgressMonitor pm = new ProgressMonitor(message, callables, this::cancelAsyncTask);

        // TODO allow to run multiple tasks
        List<Promise<T>> promises = new ArrayList<>();
        for (Callable<T> c : callables) {
            // run tasks as promises in order to enable cancellation using Promise interface
            Promise<T> p = CompletableTask.supplyAsync(() -> {
                try {
                    return c.call();
                } catch (Exception ex) {
                    // rethrow exception as unckecked when computation failed
                    throw new CompletionException(ex);
                }
            }, requestProcessor);
            tasks.add(p);
            promises.add(p);
        }

        // wait for all promises to be completed
        Promise<List<T>> all = PromiseUtils.all(promises);

        // Clears tasks and notify listeners when all completed (or failed).
        Promise<List<T>> finished = all.whenComplete((result, ex) -> {
            // finish handle here in order to not getting overwritten ph by
            // possibly following task
            pm.finish();
            tasks.clear();

            // Logs cases when the all failed.
            WindowManager.getDefault().invokeWhenUIReady(() -> {
                if (ex != null && !cancelled(ex)) {
                    // Logs cases when the all failed and rethrows exception on EDT later.
                    if (ex instanceof MultitargetException) {
                        MultitargetException me = (MultitargetException) ex;
                        // report error for each sub task's exception
                        me.getExceptions().stream()
                                .filter(te -> te != null)
                                .forEach(this::reportError);
                    } else {
                        reportError(ex);
                    }
                }
                onAsynchronousTaskFinished();
            });
        });

        return finished;
    }

    /**
     * A shortcut to the {@link #computeAsyncTask(String, Callable)} method.
     *
     * @param message  the initial message for progress handle
     * @param runnable the runnable that should be executed on dedicated thread
     *
     * @return promise which can be used to cancel the task or chain other tasks
     *
     * @see #computeAsyncTask(String, Callable)
     */
    protected Promise<Void> runAsyncTask(@NonNull String message, @NonNull Runnable runnable) {
        return runAsyncTask(message, Collections.singleton(runnable));
    }

    /**
     * A shortcut to the {@link #computeAsyncTask(String, Collection<? extends Callable>)} method.
     *
     * @param message   the initial message for progress handle
     * @param runnables the runnables that should be executed on dedicated threads
     *
     * @return promise which can be used to cancel the task or chain other tasks
     *
     * @throws IllegalArgumentException if {@code runables} is empty
     *
     * @see #computeAsyncTask(String, int, Collection<? extends Callable>)
     */
    protected Promise<Void> runAsyncTask(@NonNull String message, @NonNull Collection<? extends Runnable> runnables) {
        Assert.nonEmpty(runnables, "runnables");

        List<Callable<List<Void>>> callables = runnables.stream()
                .map(AbstractController::toCallable)
                .collect(Collectors.toList());

        return computeAsyncTask(message, callables)
                .thenApply(r -> null); // merge all void results into one
    }

    /**
     * Checks if a specified throwable was thrown because an asynchronous task was canceled.
     *
     * @param ex the throwable to check
     *
     * @return {@code true} if the throwable was thrown because an asynchronous task was canceled; {@code false}
     *         othwervise
     */
    private boolean cancelled(@NonNull Throwable ex) {
        if (ex instanceof CancellationException) {
            return true;
        } else if (ex instanceof MultitargetException) {
            MultitargetException me = (MultitargetException) ex;
            // sub tasks exceptions are null or instances of CancellableException when cancelled
            return me.getExceptions().stream()
                    .filter(te -> te != null)
                    .allMatch(te -> te instanceof CancellationException);
        }
        return false;
    }

    /**
     * Reports an error from a specified throwable.
     *
     * @param ex the throwable to report
     */
    private void reportError(@NonNull Throwable ex) {
        if (ex instanceof CompletionException) {
            // unwrap probable completion exception
            ex = ((CompletionException) ex).getCause();
        }
        // this will show error dialog, no need for EventQueueUtils.throwLater(...)
        Log.log(Level.SEVERE, "The asynchronous task failed", ex);
    }

    /**
     * Returns {@code true} if there is <b>any</b> asynchronous task pending; {@code false} otherwise.
     * <p>
     * TODO: mark tasks
     *
     * @return {@code true} if there is a pending task; {@code false} otherwise
     */
    public boolean isAsyncTaskPending() {
        return !tasks.isEmpty();
    }

    /**
     * Cancels <b>any</b> pending asynchronous task.
     * <p>
     * TODO: mark tasks
     *
     * @return {@code true} if the task was cancelled; {@code false} otherwise
     */
    public boolean cancelAsyncTask() {
        if (tasks.isEmpty()) {
            return false;
        }

        boolean cancelled = true;
        for (Promise<?> t : tasks) {
            cancelled = cancelled && t.cancel(true);
        }
        return cancelled;
    }

}
