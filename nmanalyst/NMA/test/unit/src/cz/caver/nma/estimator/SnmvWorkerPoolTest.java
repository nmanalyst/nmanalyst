package cz.caver.nma.estimator;

import cz.caver.nma.NMAController;
import cz.caver.nma.util.MemoryMonitor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * TRIPWIRE for a fact that comments and a log line state: the SNMV batch pool runs the mode tasks ONE AT A TIME.
 *
 * <p><b>WHY THIS EXISTS.</b> {@code createAdaptiveThreadPool} builds a {@code ThreadPoolExecutor} with core size 1, the
 * requested count as maximum and an unbounded {@code LinkedBlockingQueue}. A ThreadPoolExecutor only starts a thread
 * beyond the core size when the queue REFUSES a task, and an unbounded queue never does, so the pool never grows: one
 * worker, {@code SphereChartWorker-1}, runs the batch's tasks in submission order. The log line "Creating thread pool
 * with N threads" and several comments called it parallel, which it never was (core size 1 since commit 6e294fa3a,
 * 2025-05-21).</p>
 *
 * <p>This test pins the real method to that behaviour. If it fails the pool has been widened, and then the SNMV mode
 * tasks DO overlap: every mode writes the same keys of {@code sphereAtomMap}, so each task must read back its own
 * selection (a per-task map) before the change is safe, and the pool log line and the comments must be updated.</p>
 */
public class SnmvWorkerPoolTest {

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        controller = SphereMapsFixture.installController();
    }

    @Test
    public void theBatchPoolHasOneWorkerWhateverMaximumIsRequested() throws Exception {
        Method create = NMAController.class.getDeclaredMethod("createAdaptiveThreadPool", MemoryMonitor.class, int.class);
        create.setAccessible(true);
        Method submit = NMAController.class.getDeclaredMethod("submitWithRetry", ExecutorService.class, Callable.class, int.class);
        submit.setAccessible(true);
        MemoryMonitor monitor = new MemoryMonitor(0.75f);

        for (int requested : new int[]{1, 2, 6}) {
            ThreadPoolExecutor pool = (ThreadPoolExecutor) create.invoke(controller, monitor, requested);
            try {
                assertEquals("core size, requested " + requested, 1, pool.getCorePoolSize());
                assertEquals("maximum size, requested " + requested, requested, pool.getMaximumPoolSize());
                assertTrue("queue must be the unbounded LinkedBlockingQueue that keeps the pool at its core size",
                        pool.getQueue() instanceof LinkedBlockingQueue && pool.getQueue().remainingCapacity() == Integer.MAX_VALUE);

                final Set<String> threadNames = ConcurrentHashMap.newKeySet();
                final AtomicInteger running = new AtomicInteger();
                final AtomicInteger maxRunning = new AtomicInteger();
                List<Future<?>> futures = new ArrayList<>();
                for (int i = 0; i < 24; i++) {
                    Callable<Integer> task = () -> {
                        threadNames.add(Thread.currentThread().getName());
                        maxRunning.accumulateAndGet(running.incrementAndGet(), Math::max);
                        Thread.sleep(15);
                        running.decrementAndGet();
                        return 0;
                    };
                    futures.add((Future<?>) submit.invoke(controller, pool, task, 2));
                }
                for (Future<?> future : futures) {
                    future.get();
                }
                assertEquals("distinct worker threads for 24 tasks, requested " + requested + ": " + new TreeSet<>(threadNames),
                        1, threadNames.size());
                assertEquals("tasks running at the same instant, requested " + requested, 1, maxRunning.get());
                assertTrue("worker thread name", threadNames.iterator().next().startsWith("SphereChartWorker-"));
                assertEquals("largest pool size, requested " + requested, 1, pool.getLargestPoolSize());
            } finally {
                pool.shutdownNow();
            }
        }
    }
}
