package cz.visitlab.core.controller.progress;

import cz.visitlab.core.events.IGenericEventListener;

/**
 * A functional interface allowing to track the progress of the currently running asynchronous tasks.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid ">Adam Jurčík</a>
 */
@FunctionalInterface
public interface ProgressListener extends IGenericEventListener {

    /**
     * Invoked when there is a progress to report.
     *
     * @param progress the cumulative number of workunits completed so far
     */
    void progressChanged(int progress);
}
