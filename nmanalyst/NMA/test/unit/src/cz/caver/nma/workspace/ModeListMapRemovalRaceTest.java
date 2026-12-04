package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * (apply 223, card R222) A structure's removal walks the map of the structures' mode lists while the mode load's worker
 * writes it. Both ran outside the controller's lock of the per-structure maps, and the walk threw a
 * ConcurrentModificationException (StopWorkTest#s3SweepModeLoadStructureRemoved in apply 222's gate). The test forces
 * that interleaving: the map holds keys whose equals, called by the walk, lets a writer thread put a new structure's mode
 * list and waits, at most two seconds, until the writer has written or stands at the map lock, before the walk goes on.
 * With the walk and the writers under the lock, the writer waits at the lock for the walk's end: no exception, the
 * removed structure's list is gone and the new one's is there; a writer that never met the walk fails the test. The
 * class removes what it put.
 */
public class ModeListMapRemovalRaceTest {

    private static NMAController nma;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        nma = NetworkFixture.nma;
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static Structure structure(int id) {
        Structure s = new Structure();
        s.setId(id);
        return s;
    }

    @Test
    public void aWriterDuringTheRemovalsWalkWaitsForTheWalksEnd() throws Exception {
        walkAndWrite(false, nma);
    }

    /**
     * (apply 225, card R227; apply 223's review, R9) The maps are static, held by the class, and the lock was one per
     * controller. The application builds one controller (the platform's lookup keeps one instance of a class), but
     * some thirty test classes build their own beside the lookup's: a writer through a second controller took another
     * lock than the removal's walk through the first, and the walk threw. With one lock for the class, the second
     * controller's writer waits for the walk's end. The second controller is made without its constructor, which would
     * register it with every controller of the session and empty the static maps; while the lock is a field of each
     * controller, the test gives it its own, as the constructor's field initializer does.
     */
    @Test
    public void aSecondControllersWriterDuringTheRemovalsWalkWaitsForTheWalksEnd() throws Exception {
        walkAndWrite(false, secondController());
    }

    private static NMAController secondController() throws Exception {
        Field theUnsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        NMAController other = (NMAController) ((sun.misc.Unsafe) theUnsafe.get(null)).allocateInstance(NMAController.class);
        Field lock = NMAController.class.getDeclaredField("structureMapsLock");
        if (!Modifier.isStatic(lock.getModifiers())) {
            lock.setAccessible(true);
            lock.set(other, new Object());
        }
        return other;
    }

    /**
     * (apply 223's review, R3) The same for the sibling map of the structures' mode combinations, which the removal
     * walks too and the CNMV's load and computation write (setNMACombinationListByStruct).
     */
    @Test
    public void aCombinationListWriterDuringTheRemovalsWalkWaitsForTheWalksEnd() throws Exception {
        walkAndWrite(true, nma);
    }

    private static void put(NMAController through, Structure s, boolean combinations) {
        if (combinations) {
            through.setNMACombinationListByStruct(s, new ArrayList<cz.caver.nma.model.NMACombination>());
        } else {
            through.setNmaListByStruct(s, new ArrayList<NMA>());
        }
    }

    private static Object got(Structure s, boolean combinations) {
        return combinations ? NMAController.getNMACombinationListByStruct(s) : NMAController.getNmaListByStruct(s);
    }

    /** The lock a writer through {@code through} takes: the class's, or, while it is a field of each controller, its own. */
    private static Object mapLock(NMAController through) throws Exception {
        Field f = NMAController.class.getDeclaredField("structureMapsLock");
        f.setAccessible(true);
        return f.get(Modifier.isStatic(f.getModifiers()) ? null : through);
    }

    /** Whether the thread is blocked entering a synchronized block on that very object. */
    private static boolean waitsAt(Thread t, Object lock) {
        if (t == null) {
            return false;
        }
        ThreadInfo info = ManagementFactory.getThreadMXBean().getThreadInfo(t.getId());
        return info != null && info.getThreadState() == Thread.State.BLOCKED && info.getLockInfo() != null
                && info.getLockInfo().getIdentityHashCode() == System.identityHashCode(lock);
    }

    /** The removal walks through the lookup's controller; the writer writes through {@code writerSide}. */
    private static void walkAndWrite(boolean combinations, NMAController writerSide) throws Exception {
        int base = writerSide != nma ? 912_400 : combinations ? 912_200 : 912_000;
        Structure removed = structure(base + 1);
        Structure written = structure(base + 2);
        Object lock = mapLock(writerSide);
        CountDownLatch walking = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicBoolean hooked = new AtomicBoolean();
        AtomicBoolean writerDoneDuringTheWalk = new AtomicBoolean();
        AtomicBoolean writerAtTheLockDuringTheWalk = new AtomicBoolean();
        AtomicReference<Thread> writerThread = new AtomicReference<>();
        List<Structure> keys = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            final int id = base + 100 + i;
            keys.add(new Structure() {
                {
                    setId(id);
                }

                /** The walk asks each key whether it is the removed structure: the first time, the writer writes. */
                @Override
                public boolean equals(Object other) {
                    if (other == removed && hooked.compareAndSet(false, true)) {
                        walking.countDown();
                        try {
                            // until the writer has written or stands at the map lock, at most 2 s (apply 225's review,
                            // R2): a writer scheduled late is then one that never met the walk, not one that waited
                            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
                            while (writerDone.getCount() > 0 && !waitsAt(writerThread.get(), lock)
                                    && System.nanoTime() < end) {
                                Thread.sleep(5);
                            }
                            writerAtTheLockDuringTheWalk.set(waitsAt(writerThread.get(), lock));
                            writerDoneDuringTheWalk.set(writerDone.getCount() == 0);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    return super.equals(other);
                }

                @Override
                public int hashCode() {
                    return super.hashCode();
                }
            });
        }
        AtomicReference<Throwable> writerFailed = new AtomicReference<>();
        Thread writer = new Thread(() -> {
            try {
                if (walking.await(30, TimeUnit.SECONDS)) {
                    put(writerSide, written, combinations);
                }
            } catch (Throwable t) {
                writerFailed.set(t);
            } finally {
                writerDone.countDown();
            }
        }, "mode-list-writer");
        writerThread.set(writer);
        try {
            put(nma, removed, combinations);
            for (Structure k : keys) {
                put(nma, k, combinations);
            }
            writer.start();
            nma.removeFromModeDataMapsByStruct(removed);
            writer.join(30_000);
            assertTrue("the walk reached a key that lets the writer write", hooked.get());
            assertNull("the writer failed: " + writerFailed.get(), writerFailed.get());
            assertEquals("the writer is done", 0, writerDone.getCount());
            assertFalse("the writer wrote during the removal's walk", writerDoneDuringTheWalk.get());
            assertTrue("the writer waited at the map lock during the removal's walk", writerAtTheLockDuringTheWalk.get());
            assertNull("the removed structure's list is gone", got(removed, combinations));
            assertNotNull("the list written during the removal is there", got(written, combinations));
        } finally {
            writer.join(30_000);
            nma.removeFromModeDataMapsByStruct(written);
            for (Structure k : keys) {
                nma.removeFromModeDataMapsByStruct(k);
            }
            nma.removeFromModeDataMapsByStruct(removed);
        }
    }
}
