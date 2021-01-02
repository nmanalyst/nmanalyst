package cz.visitlab.visualization.data.provider;

import cz.visitlab.core.controller.AbstractController;
import cz.visitlab.core.controller.AbstractDataController;
import cz.visitlab.core.controller.progress.ListenableRunnable;
import lombok.NonNull;

/**
 * The default implementation of the {@link IDataProvider} interface that can be used as a base class all data
 * providers. The data provider extends {@link AbstractController} to run the asynchronous tasks.
 *
 * @param <T> the type of arguments that are accepted by this data provider
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public abstract class AbstractDataProvider<T extends IDataProviderArgs> extends AbstractDataController implements IDataProvider<T> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The message that will be used by the progress handle during the computation.
     */
    protected String message = "Computing data for the visualization.";

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs a controller with a single asynchronous request allowed to run at a time.
     */
    protected AbstractDataProvider() {
        this(1);
    }

    /**
     * Constructs a new {@link AbstractDataProvider} with defined amount of asynchronous requests allowed to run in
     * parallel.
     *
     * @param throughtput the maximal number of asynchronous requests allowed to run in parallel
     */
    protected AbstractDataProvider(int throughtput) {
        super(throughtput);
    }
//==============================================================================
// IDataProvider
//==============================================================================

//    @Override
//    public void process() {
//        throw new UnsupportedOperationException("Not supported yet.");
//    }

    /**
     * {@inheritDoc}
     * <p>
     * The actual computation is deferred to the {@link #compute} method. After the computation the method fires
     * {@link IDataProviderListener#onDataComputed()} event.
     */
    @Override
    public void computeSync(@NonNull T args) {
        compute(args);
        IDataProviderEventListener.fireOnDataComputed(this); // TODO figure this out
    }

    /**
     * {@inheritDoc}
     * <p>
     * The actual computation is deferred to the {@link #compute} method. After the computation the method fires
     * {@link IDataProviderListener#onDataComputed()} event.
     *
     * @throws NullPointerException if {@code args} is {@code null}
     */
    @Override
    public void computeAsync(@NonNull T args) {
        int workunits = 10; // TODO
        ListenableRunnable runnable = new ListenableRunnable(workunits) {
            @Override
            public void run() throws InterruptedException {
                compute(args);
                IDataProviderEventListener.fireOnDataComputed(AbstractDataProvider.this);
            }
        };

        //return controller.computeAsyncTask(message, runnable).thenApply(r -> null);
        computeAsyncTask(message, runnable);
    }

//==============================================================================
// Abstract Methods
//==============================================================================
    /**
     * This method is invoked from {@link #computeSync} and {@link #computeAsync} methods and handles the actual data
     * computation.
     *
     * @param args the arguments used for the computation
     */
    protected abstract void compute(T args);
}
