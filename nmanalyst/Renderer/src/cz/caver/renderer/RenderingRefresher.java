package cz.caver.renderer;

import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;
import org.openide.util.Lookup;

/**
 * A class for efficient screen refresh scheduling.
 *
 * This class is thread-safe. Screen refresh is performed in the Swing's EDT.
 * the same as cz.caver.cavities.renderer.RenderingRefresher.
 *
 * @author Martin Manak
 */
public class RenderingRefresher {

    private static final class Refresh implements Runnable {

        private final RenderManager RM = Lookup.getDefault().lookup(RenderManager.class);
        private AtomicBoolean pending = new AtomicBoolean(false);

        public void schedule() {
            if (pending.compareAndSet(false, true)) {
                boolean ok = false;
                try {
                    SwingUtilities.invokeLater(this);
                    ok = true;
                } finally {
                    if (!ok) {
                        pending.set(false);
                    }
                }
            }
        }

        @Override
        public void run() {
            pending.set(false); // next refresh is allowed since now
            if (RM != null) {
                RM.refresh();
            }
        }
    };
    private static final Refresh REFRESH = new Refresh();
    private static boolean allowSchedule = true;

    /**
     * Schedules a screen refresh only if it is not already scheduled.
     */
    public static void requestRefresh() {
        if (allowSchedule) {
            REFRESH.schedule();
        }
    }
    
    public static void disable(){
        allowSchedule = false;
    }
    
    public static void enable(){
        allowSchedule = true;
    }
}
