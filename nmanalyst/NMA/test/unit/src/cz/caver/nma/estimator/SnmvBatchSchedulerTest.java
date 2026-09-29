package cz.caver.nma.estimator;

import cz.caver.nma.NMAController;
import cz.caver.nma.util.MemoryMonitor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The memory monitor of an SNMV batch pool ends with the pool.
 *
 * <p>{@code createAdaptiveThreadPool} starts, for every batch, a scheduler ({@code Executors.newScheduledThreadPool(1)},
 * one non-daemon thread) that checks the memory every 5 s and may lower the pool's maximum size. The batch loop shuts
 * the pool down at the end of each batch (shutdown, then shutdownNow on a timeout), but nothing stopped the scheduler,
 * so every SNMV batch left one such thread polling for the rest of the session (run H: five batches, five threads).</p>
 *
 * <p>The scheduler is found as the thread the pool builder starts: the batch pool itself starts no thread until a task
 * is submitted, and the scheduler's thread waits in the scheduled executor's delay queue.</p>
 */
public class SnmvBatchSchedulerTest {

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        controller = SphereMapsFixture.installController();
    }

    private static boolean waitsInADelayQueue(Thread t) {
        for (StackTraceElement e : t.getStackTrace()) {
            if (e.getClassName().startsWith("java.util.concurrent.ScheduledThreadPoolExecutor")) {
                return true;
            }
        }
        return false;
    }

    /** Creates a batch pool as the SNMV does and returns it with the scheduler thread it started. */
    private static Object[] batchPoolAndItsScheduler() throws Exception {
        Method create = NMAController.class.getDeclaredMethod("createAdaptiveThreadPool", MemoryMonitor.class, int.class);
        create.setAccessible(true);
        Set<Thread> before = new HashSet<>(Thread.getAllStackTraces().keySet());
        ThreadPoolExecutor pool = (ThreadPoolExecutor) create.invoke(controller, new MemoryMonitor(0.75f), 6);
        List<Thread> schedulers = new ArrayList<>();
        long deadline = System.currentTimeMillis() + 5000;
        while (schedulers.isEmpty() && System.currentTimeMillis() < deadline) {
            for (Thread t : Thread.getAllStackTraces().keySet()) {
                if (!before.contains(t) && t.isAlive() && waitsInADelayQueue(t)) {
                    schedulers.add(t);
                }
            }
            if (schedulers.isEmpty()) {
                Thread.sleep(20);
            }
        }
        assertEquals("the pool builder starts one memory-monitor scheduler thread", 1, schedulers.size());
        return new Object[]{pool, schedulers.get(0)};
    }

    private static void runOneTask(ThreadPoolExecutor pool) throws Exception {
        pool.submit(() -> 0).get(10, TimeUnit.SECONDS);
    }

    /** The batch loop's way: shutdown, then awaitTermination. */
    @Test(timeout = 60000)
    public void theSchedulerOfABatchThatEndsNormallyIsShutDown() throws Exception {
        Object[] made = batchPoolAndItsScheduler();
        ThreadPoolExecutor pool = (ThreadPoolExecutor) made[0];
        Thread scheduler = (Thread) made[1];
        runOneTask(pool);

        pool.shutdown();
        assertTrue("the batch pool terminates", pool.awaitTermination(5, TimeUnit.SECONDS));

        scheduler.join(5000);
        assertFalse("the memory-monitor scheduler (" + scheduler.getName() + ") must end with its batch pool",
                scheduler.isAlive());
    }

    /** The timeout and cleanup way: shutdownNow. */
    @Test(timeout = 60000)
    public void theSchedulerOfABatchThatIsStoppedIsShutDown() throws Exception {
        Object[] made = batchPoolAndItsScheduler();
        ThreadPoolExecutor pool = (ThreadPoolExecutor) made[0];
        Thread scheduler = (Thread) made[1];
        runOneTask(pool);

        pool.shutdownNow();
        assertTrue("the batch pool terminates", pool.awaitTermination(5, TimeUnit.SECONDS));

        scheduler.join(5000);
        assertFalse("the memory-monitor scheduler (" + scheduler.getName() + ") must end with its batch pool",
                scheduler.isAlive());
    }
}
