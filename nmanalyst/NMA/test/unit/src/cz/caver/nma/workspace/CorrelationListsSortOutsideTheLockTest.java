package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * (apply 223's review, R2) The controller's lock of the per-structure maps is held for map work only: the screen's thread
 * takes it too (a structure's removal, a chain change writing the structure's mode list), so a worker must not compute
 * inside it. The correlation computation's worker sorted its two value lists inside it; it now sorts them before. The
 * test holds the worker where the lists are about to be sorted (the safe point correlations.lists-sort) and takes the
 * lock from another thread meanwhile: it must get it at once. The class removes the structure it opened.
 */
public class CorrelationListsSortOutsideTheLockTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
    }

    @Test
    public void theLockIsFreeWhileTheCorrelationListsAreSorted() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "corr_sort", "A");
        try {
            NMAResult result = NetworkFixture.modes(s);
            List<String> chains = NetworkFixture.chosenChains(s);
            Field f = NetworkFixture.nma.getClass().getDeclaredField("structureMapsLock");
            f.setAccessible(true);
            Object lock = f.get(NetworkFixture.nma);
            SafePoints.Hold hold = SafePoints.hold("correlations.lists-sort", s.getName());
            AtomicReference<Throwable> failed = new AtomicReference<>();
            Thread worker = new Thread(() -> {
                try {
                    NetworkFixture.correlations(result, chains);
                } catch (Throwable t) {
                    failed.set(t);
                }
            }, "correlation-worker");
            worker.start();
            boolean reached = hold.awaitReached(120);
            CountDownLatch taken = new CountDownLatch(1);
            Thread taker = new Thread(() -> {
                synchronized (lock) {
                    taken.countDown();
                }
            }, "lock-taker");
            taker.start();
            boolean free = taken.await(2, TimeUnit.SECONDS);
            hold.release();
            worker.join(120_000);
            taker.join(10_000);
            assertTrue("the worker reached the sorting of its lists", reached);
            assertTrue("another thread takes the lock while the worker sorts its lists", free);
            assertNull("the correlation computation failed: " + failed.get(), failed.get());
        } finally {
            SafePoints.clear();
            NetworkFixture.close(s);
        }
    }
}
