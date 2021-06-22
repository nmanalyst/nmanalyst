package cz.visitlab.core.controller.progress;

import cz.visitlab.core.events.IGenericEventListener;
import java.util.List;

/**
 * A functional interface allowing to publish already computed chunks of data from any asynchronous task.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid ">Adam Jurčík</a>
 */
@FunctionalInterface
public interface ChunkListener<T> extends IGenericEventListener {

    /**
     * Invoked when there are any chunks of computed data available.
     *
     * @param chunks the available chunks of data
     */
    void chunksAvailable(List<T> chunks);

}
