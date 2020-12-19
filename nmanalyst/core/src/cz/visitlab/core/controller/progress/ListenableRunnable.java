package cz.visitlab.core.controller.progress;

import cz.visitlab.core.controller.progress.ListenableCallable;
import java.util.Collections;
import java.util.List;

/**
 * An convenience implementation of {@link ListenableCallable} that does not return any result.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid ">Adam Jurčík</a>
 */
public abstract class ListenableRunnable extends ListenableCallable<Void> {

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a new {@link ListenableRunnable} with an expected number of workunits.
     *
     * @param workunits the expected number of workunits
     */
    public ListenableRunnable(int workunits) {
        super(workunits);
    }

//==============================================================================
// Callable
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link #run()} will be called.
     */
    @Override
    public List<Void> call() throws Exception {
        run();
        return Collections.emptyList();
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Computes a result, or throws an exception if unable to do so.
     */
    public abstract void run() throws Exception;

}
