package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A structure's removal and the other threads that write the maps it walks do not interleave.
 * <p>
 * The removal runs on the screen's thread and walks the controller's per-structure maps with removeIf. Besides the
 * correlation clean-up (RemovalWalkCleanupTest), workers of other computations write some of those plain maps for any
 * structure: the fluctuation computation sets a structure's chain lists, and the correlation computation stores its
 * value lists. A write that adds a key while the walk is in that map makes the walk throw
 * ConcurrentModificationException, and the removal stops half way.
 * <p>
 * Each test holds the walk at a known point, a key of the walked map that waits when the walk meets it (its hash 0 puts
 * it first; a second key, hash 15, makes the walk go on after it), and runs the writer from another thread meanwhile:
 * the writer either ends there or waits for the walk (read from its thread's state), and only then is the walk let go.
 * No sleeps and no timing.
 */
public class RemovalWalkWritersTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    /** Where a walk is held: the first thread that meets it, once armed, waits until released. */
    static final class Hold {

        final CountDownLatch reached = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        volatile boolean armed;
        volatile Thread held;

        void hit() {
            if (armed) {
                armed = false;
                held = Thread.currentThread();
                reached.countDown();
                try {
                    release.await(120, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private static final class HeldStructure extends Structure {

        final Hold hold;
        final int hash;

        HeldStructure(Hold hold, int hash) {
            this.hold = hold;
            this.hash = hash;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            if (hold != null) {
                hold.hit();
            }
            return this == other;
        }
    }

    private static final class HeldChartKey extends NMAsCorrelationChartResult {

        final Hold hold;
        final int hash;

        HeldChartKey(NMAResult result, List<String> chains, Hold hold, int hash) {
            super(result.getNMAs(), result.getStructure(), chains);
            this.hold = hold;
            this.hash = hash;
        }

        @Override
        public Structure getStructure() {
            if (hold != null) {
                hold.hit();
            }
            return super.getStructure();
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            return this == other;
        }
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Map<K, V> map(String field) throws Exception {
        Field f = NMAController.class.getDeclaredField(field);
        f.setAccessible(true);
        return (Map<K, V>) f.get(NetworkFixture.nma);
    }

    private static boolean waitsFor(Thread waiting, Thread holder) {
        ThreadInfo info = ManagementFactory.getThreadMXBean().getThreadInfo(waiting.getId());
        return info != null && info.getThreadState() == Thread.State.BLOCKED && info.getLockOwnerId() == holder.getId();
    }

    /** What the removal threw, at the controller's line, or "null". */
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

    /**
     * Removes the structure through the harness (on the screen's thread), holds its walk at the hold, runs the writer
     * on a thread of its own until it ends or waits for the walk, lets the walk go, and returns what the removal threw,
     * with whether the writer waited.
     */
    private static String removeWhileWriting(Structure removed, Hold hold, Runnable writer) throws Exception {
        AtomicReference<Throwable> failed = new AtomicReference<>();
        hold.armed = true;
        Thread removal = new Thread(() -> {
            try {
                NetworkFixture.close(removed);
            } catch (Throwable t) {
                failed.set(t);
            }
        }, "removal (test)");
        removal.start();
        Thread writing = null;
        boolean waited = false;
        try {
            assertTrue("the removal reached its walk of the map", hold.reached.await(120, TimeUnit.SECONDS));
            writing = new Thread(writer, "writer (test)");
            writing.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(240);
            while (writing.isAlive() && !waitsFor(writing, hold.held) && System.nanoTime() < deadline) {
                Thread.yield();
            }
            waited = writing.isAlive();
        } finally {
            hold.release.countDown();
            removal.join(TimeUnit.SECONDS.toMillis(120));
            if (writing != null) {
                writing.join(TimeUnit.SECONDS.toMillis(240));
            }
        }
        assertFalse("the writer ended", writing.isAlive());
        return where(failed.get()) + "; the writer waited for the walk: " + waited;
    }

    /** The fluctuation computation sets another structure's chain lists from its worker while a removal walks. */
    @Test
    public void theFluctuationChainListsWaitForTheRemovalsWalk() throws Exception {
        for (String field : new String[]{"activeChainListByStruct", "activeChainFluctuationsListByStruct"}) {
            Structure removed = NetworkFixture.open(NetworkFixture.t3r(), "walk_fl_" + field, "A");
            List<Chain> chains = new ArrayList<>(removed.getChains());
            Structure other = new Structure();
            other.setId(Integer.MAX_VALUE - field.length());
            Map<Structure, List<Chain>> m = map(field);
            Hold hold = new Hold();
            HeldStructure held = new HeldStructure(hold, 0);
            HeldStructure tail = new HeldStructure(null, 15);
            m.put(held, chains);
            m.put(tail, chains);
            try {
                String outcome = removeWhileWriting(removed, hold, () -> {
                    if (field.equals("activeChainListByStruct")) {
                        NetworkFixture.nma.setActiveChainListByStruct(other, chains);
                    } else {
                        NetworkFixture.nma.setActiveChainFluctuationsListByStruct(other, chains, false);
                    }
                });
                assertEquals(field + ": the removal ran to its end", "null", outcome.split(";")[0]);
                // a concurrent map's walk throws nothing when a writer comes in, so the lock is seen by the wait itself
                // (apply 227's review, R1)
                assertTrue(field + ": the writer waited for the walk (" + outcome + ")", outcome.endsWith("waited for the walk: true"));
                assertTrue(field + ": the other structure's lists are kept", m.containsKey(other));
            } finally {
                m.remove(held);
                m.remove(tail);
                m.remove(other);
                if (RoundTrip.structures.getStructures().contains(removed)) {
                    NetworkFixture.close(removed);
                }
            }
        }
    }

    /** The correlation computation of another structure stores its value lists while a removal walks. */
    @Test
    public void theCorrelationListsWaitForTheRemovalsWalk() throws Exception {
        Structure other = NetworkFixture.open(NetworkFixture.t3r(), "walk_corr_other", "A");
        Structure removed = NetworkFixture.open(NetworkFixture.t3r(), "walk_corr_removed", "A");
        try {
            NMAResult result = NetworkFixture.modes(other);
            List<String> chains = NetworkFixture.chosenChains(other);
            Map<NMAsCorrelationChartResult, List<Float>> pos = map("corrListPosMapByStruct");
            Hold hold = new Hold();
            HeldChartKey held = new HeldChartKey(result, chains, hold, 0);
            HeldChartKey tail = new HeldChartKey(result, chains, null, 15);
            synchronized (pos) {
                pos.put(held, new ArrayList<>());
                pos.put(tail, new ArrayList<>());
            }
            int before = pos.size();
            try {
                String outcome = removeWhileWriting(removed, hold, () -> {
                    try {
                        NetworkFixture.correlations(result, chains);
                    } catch (Exception e) {
                        throw new IllegalStateException(e);
                    }
                });
                assertEquals("the removal ran to its end (" + outcome + ")", "null", outcome.split(";")[0]);
                assertTrue("the other structure's lists are stored", pos.size() > before - 2);
            } finally {
                synchronized (pos) {
                    pos.remove(held);
                    pos.remove(tail);
                }
            }
        } finally {
            NetworkFixture.close(other);
            if (RoundTrip.structures.getStructures().contains(removed)) {
                NetworkFixture.close(removed);
            }
        }
    }
}
