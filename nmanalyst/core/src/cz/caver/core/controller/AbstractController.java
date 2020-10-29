package cz.caver.core.controller;

import cz.caver.core.events.NotificationBroadcasterAdapter;
import com.caversoft.core.utilities.CodeUtils;
import com.caversoft.core.utilities.PromiseUtils;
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
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.MultitargetException;
import net.tascalate.concurrent.Promise;
import org.netbeans.api.progress.*;
import org.openide.util.Cancellable;
import org.openide.util.RequestProcessor;
import org.openide.windows.WindowManager;

/**
 * The abstract base class for all controllers in CAVER Analyst. It extends {@link NotificationBroadcasterAdapter} to
 * ensure that each controller can register event listeners. In addition it provides means to run asynchronous requests
 * through a request processor.
 * <p>
 * Note that a proper @ServiceProvider(service = XXX.class) annotation has to be still defined in the extending class.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractController extends NotificationBroadcasterAdapter {
//    /**
//     * THE TAMPLATE ONLY.
//     * Returns a default instance of this controller using the lookup API.
//     *
//     * @return the instance of this controller
//     */
//    public final static AbstractController getDefault() {
//        return Lookup.getDefault().lookup(AbstractController.class);
//    }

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

    /**
     * Constructs a controller with a single asynchronous request allowed to run at a time.
     */
    protected AbstractController() {
        this(1);
    }

    /**
     * Constructs a controller with defined amount of asynchronous requests allowed to run in parallel.
     *
     * @param throughtput the maximal number of asynchronous requests allowed to run in parallel
     */
    protected AbstractController(int throughtput) {
        requestProcessor = new RequestProcessor(getClass().getSimpleName() + "-Tasks", throughtput, true);
    }

    /**
     * This method is invoked after an asynchronous task is finished. The method is called on UI thread.
     * <p>
     * The default implementation does nothing.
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
     *
     * @throws IllegalArgumentException if {@code message} is {@code null}
     * @throws IllegalArgumentException if {@code callable} is {@code null}
     */
    protected <T> Promise<T> computeAsyncTask(String message, Callable<T> callable) {
        CodeUtils.requireNonNull(message, "message");
        CodeUtils.requireNonNull(callable, "callable");

        return computeAsyncTask(message, Collections.singleton(callable))
                .thenApply(r -> r.get(0));
    }

    /**
     * The starting point for running any asynchronous code in this controller. This method can be used to execute
     * subtasks as {@code callables} in parallel.
     * <p>
     * @TODO allow running of multiple task sets with multiple progress handles
     *
     * @param <T>       the type of the computation result
     * @param message   the initial message for progress handle
     * @param callables the callables that should be executed on dedicated threads
     *
     * @return promise which can be used to cancel the task or chain other tasks
     *
     * @throws IllegalArgumentException if {@code message} is {@code null}
     * @throws IllegalArgumentException if {@code callables} is {@code null} or empty
     */
    protected <T> Promise<List<T>> computeAsyncTask(String message, Collection<? extends Callable<T>> callables) {
        CodeUtils.requireNonNull(message, "message");
        CodeUtils.checkNullOrEmpty(callables, "callables");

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
     * @throws IllegalArgumentException if {@code message} is {@code null}
     * @throws IllegalArgumentException if {@code runable} is {@code null}
     *
     * @see #computeAsyncTask(String, Callable)
     */
    protected Promise<Void> runAsyncTask(String message, Runnable runnable) {
        CodeUtils.requireNonNull(message, "message");
        CodeUtils.requireNonNull(runnable, "runnable");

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
     * @throws IllegalArgumentException if {@code message} is {@code null}
     * @throws IllegalArgumentException if {@code runables} is {@code null} or empty
     *
     * @see #computeAsyncTask(String, int, Collection<? extends Callable>)
     */
    protected Promise<Void> runAsyncTask(String message, Collection<? extends Runnable> runnables) {
        CodeUtils.checkNullOrEmpty(runnables, "runnables");

        List<Callable<List<Void>>> callables = runnables.stream()
                .map(AbstractController::toCallable)
                .collect(Collectors.toList());

        return computeAsyncTask(message, callables)
                .thenApply(r -> null); // merge all void results into one
    }

    /**
     * Converts the specied {@link Runnable} to a {@link Callable} instance.
     *
     * @param runnable the runable to convert
     *
     * @return the converted callable instance
     */
    private static Callable<List<Void>> toCallable(Runnable runnable) {
        if (runnable instanceof ListenableRunnable) {
            return (ListenableRunnable) runnable;
        } else {
            return () -> {
                runnable.run();
                return Collections.emptyList();
            };
        }
    }

    /**
     * Checks if the specified throwable was thrown because an asynchronous task was canceled.
     *
     * @param ex the throwable to check
     *
     * @return {@code true} if the throwable was thrown because an asynchronous task was canceled; {@code false}
     *         othwervise
     */
    private boolean cancelled(Throwable ex) {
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
     * Reports the error from the specified throwable.
     *
     * @param ex the throwable to report
     */
    private void reportError(Throwable ex) {
        if (ex instanceof CompletionException) {
            // unwrap probable completion exception
            ex = ((CompletionException) ex).getCause();
        }
        // this will show error dialog, no need for EventQueueUtils.throwLater(...)
        LOG.log(Level.SEVERE, "The asynchronous task failed", ex);
    }

    /**
     * Returns {@code true} if there is <b>any</b> asynchronous task pending or {@code false} otherwise.
     * <p>
     * TODO mark tasks
     *
     * @return {@code true} if there is a pending task, {@code false} otherwise
     */
    public boolean isAsyncTaskPending() {
        return !tasks.isEmpty();
    }

    /**
     * Cancels <b>any</b> pending asynchronous task.
     * <p>
     * TODO mark tasks
     *
     * @return {@code true} if the task was cancelled, {@code false} otherwise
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

    /**
     * A custom implementation of {@link ProgressListener} allowing to track the progress of the currently running
     * asynchronous tasks.
     */
    private static class ProgressMonitor implements ProgressListener {

        /**
         * The list of task that are monitored.
         */
        List<ListenableCallable<?>> listenableTasks;
        /**
         * The progress handle that is used for the output.
         */
        ProgressHandle ph;
        /**
         * The progress counter.
         */
        volatile int progress = 0;
        /**
         * The flag determining whether there is a running task.
         */
        volatile boolean running = true;

        /**
         * Creates a progress monitor.
         *
         * @param message      the default message for the progress handle
         * @param tasks        the list of task to be monitored
         * @param cancellation either null, if the task cannot be cancelled or an instance of {@link Cancellable} that
         *                     will be called when user triggers cancel of the task
         *
         */
        ProgressMonitor(String message, Collection<? extends Callable<?>> tasks, Cancellable cancellation) {
            // get tasks that will report progress
            listenableTasks = tasks.stream()
                    .filter(t -> t instanceof ListenableCallable<?>)
                    .map(t -> (ListenableCallable<?>) t)
                    .collect(Collectors.toList());

            // listen to tasks that will report progress
            listenableTasks.forEach(t -> t.addProgressListener(this));

            // create progress handle
            ph = ProgressHandleFactory.createHandle(message, cancellation);
            ph.start();

            // switch to determinate if there are workunits to report
            int workunits = listenableTasks.stream()
                    .mapToInt(t -> t.getWorkunits())
                    .sum();
            if (workunits > 0) {
                ph.switchToDeterminate(workunits);
            }
        }

        /**
         * {@inheritDoc}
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

        /**
         * {@inheritDoc}
         */
        void finish() {
            synchronized (this) {
                running = false;
                ph.finish();
            }
        }

    }

}
