package cz.caver.nma;

import java.lang.reflect.InvocationTargetException;
import javax.swing.SwingUtilities;

/**
 * Runs a task on the screen's thread and waits for its end, as StructureController tells its listeners of a removal
 * in the application (every removal there runs on the screen's thread). A test that removes a structure by calling a
 * listener's structureRemoved itself does it through here, so the removal never overlaps what the screen's thread runs.
 * An exception of the task is thrown here as the task threw it.
 */
public final class OnScreen {

    private OnScreen() {
    }

    public static void run(Runnable task) {
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
            return;
        }
        try {
            SwingUtilities.invokeAndWait(task);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new IllegalStateException(cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while the screen's thread ran the task", e);
        }
    }
}
