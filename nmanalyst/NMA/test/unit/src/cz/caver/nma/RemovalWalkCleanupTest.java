package cz.caver.nma;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.tunnel.controller.TunnelController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * A structure's removal and the cleanup of a correlation computation it stopped do not interleave.
 * <p>
 * The removal runs on the screen's thread, as StructureController tells its listeners, and walks the controller's
 * per-structure maps with removeIf. It first cancels the structure's computations; a correlation computation then ends,
 * in its finally on its worker, with cleanupAllCorrelationCachesForStructure, which takes the same structure out of the
 * same plain HashMaps. Landing during the walk, that cleanup made the walk throw ConcurrentModificationException, and
 * the removal stopped half way, its later clearing skipped.
 * <p>
 * The walk is held at a known point, the first key of the correlation filter map (a key that waits in its equals, its
 * hash 0 so the walk meets it first), and the cleanup is run from another thread while it is held: it either ends there
 * or waits for the walk, and the walk is released only then. No sleeps and no timing.
 */
public class RemovalWalkCleanupTest {

    private static NMAController controller;

    /** Same recipe and reasoning as {@code SphereRadiusClearanceTest}: see its {@code @BeforeClass}. */
    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);

        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-removal-walk-test").toString());

        controller = new NMAController();
    }

    /** A key that holds the walk at itself once, on the thread set in {@code holding}, until released. */
    private static final class HeldKey extends Structure {

        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        volatile Thread holding;

        @Override
        public int hashCode() {
            return 0;
        }

        @Override
        public boolean equals(Object other) {
            if (holding != null && Thread.currentThread() == holding) {
                holding = null;
                reached.countDown();
                try {
                    release.await(120, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return this == other;
        }
    }

    /** Whether the thread waits for a lock the other thread holds. */
    private static boolean waitsFor(Thread waiting, Thread holder) {
        ThreadInfo info = ManagementFactory.getThreadMXBean().getThreadInfo(waiting.getId());
        return info != null && info.getThreadState() == Thread.State.BLOCKED && info.getLockOwnerId() == holder.getId();
    }

    /** The throwable and the controller's line it was thrown from, or "null". */
    private static String where(Throwable t) {
        if (t == null) {
            return "null";
        }
        for (StackTraceElement e : t.getStackTrace()) {
            if (e.getClassName().equals(NMAController.class.getName())) {
                return t + " at " + e.getMethodName() + ":" + e.getLineNumber();
            }
        }
        return String.valueOf(t);
    }

    @Test
    public void aStoppedComputationsCleanupWaitsForTheRemovalsWalk() throws Exception {
        Structure structure = new Structure();
        structure.setId(7201);
        Map<Structure, Boolean> filtered = controller.getIsCorrelationMatrixFilteredMapByStruct();
        Map<Structure, Boolean> reset = controller.getIsCorrelationResetMapByStruct();
        HeldKey held = new HeldKey();
        filtered.put(held, false);
        // as structureAdded puts them
        filtered.put(structure, false);
        reset.put(structure, false);
        controller.setModeRangeSliderValue(structure, 7, 33);

        AtomicReference<Throwable> removalFailed = new AtomicReference<>();
        AtomicReference<Thread> screen = new AtomicReference<>();
        CountDownLatch removalEnded = new CountDownLatch(1);
        Thread cleanup = null;
        try {
            SwingUtilities.invokeLater(() -> {
                screen.set(Thread.currentThread());
                held.holding = Thread.currentThread();
                try {
                    controller.structureRemoved(new StructureEvent(Lookup.getDefault().lookup(StructureController.class), structure));
                } catch (Throwable t) {
                    removalFailed.set(t);
                } finally {
                    removalEnded.countDown();
                }
            });
            assertTrue("the removal reached its walk of the filter map", held.reached.await(120, TimeUnit.SECONDS));

            // the stopped correlation computation's cleanup, as processStructureCorrelation's finally runs it on its worker
            cleanup = new Thread(() -> controller.cleanupAllCorrelationCachesForStructure(structure), "correlation worker (test)");
            cleanup.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
            while (cleanup.isAlive() && !waitsFor(cleanup, screen.get()) && System.nanoTime() < deadline) {
                Thread.yield();
            }
            boolean cleanupWaited = cleanup.isAlive();

            held.release.countDown();
            assertTrue("the removal ended", removalEnded.await(120, TimeUnit.SECONDS));
            cleanup.join(TimeUnit.SECONDS.toMillis(120));
            assertFalse("the cleanup ended", cleanup.isAlive());

            String left = "filter key " + filtered.containsKey(structure) + ", reset key " + reset.containsKey(structure)
                    + ", slider state " + (controller.getModeRangeSliderValue(structure) != null)
                    + "; the cleanup waited for the walk: " + cleanupWaited;
            assertEquals("the removal ran to its end (" + left + ")", "null", where(removalFailed.get()));
            assertFalse("the filter map keeps nothing of the removed structure (" + left + ")", filtered.containsKey(structure));
            assertFalse("the reset map keeps nothing of it (" + left + ")", reset.containsKey(structure));
            assertEquals("its slider state went with the removal's later steps (" + left + ")",
                    null, controller.getModeRangeSliderValue(structure));
        } finally {
            held.release.countDown();
            if (cleanup != null) {
                cleanup.join(TimeUnit.SECONDS.toMillis(120));
            }
            removalEnded.await(120, TimeUnit.SECONDS);
            filtered.remove(held);
            filtered.remove(structure);
            reset.remove(structure);
            controller.clearSliderStateForStructure(structure);
        }
    }
}
