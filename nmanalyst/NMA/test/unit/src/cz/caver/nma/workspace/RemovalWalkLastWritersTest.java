package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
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
 * The last writers of the maps a structure's removal walks keep apart from the walk, as RemovalWalkWritersTest's do:
 * the mode-combination proposals that the lining selection's error path clears (Suggest Modes stores them too). Each test holds the removal's walk at a known
 * point in the written map (a key that waits when the walk meets it, hash 0, and a second key, hash 15, so the walk
 * goes on after it) and runs the writer from another thread meanwhile; the writer either ends there or waits for the
 * walk (read from its thread's state), and only then is the walk let go. No sleeps and no timing.
 */
public class RemovalWalkLastWritersTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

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

    private static final class HeldTunnel extends Tunnel {

        final Hold hold;
        final int hash;

        HeldTunnel(Hold hold, int hash) {
            super(hash + 900);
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

    /** Removes through the harness, holds the walk, runs the writer until it ends or waits for the walk, lets go. */
    private static String removeWhileWriting(Structure removed, Hold hold, Runnable writer) throws Exception {
        AtomicReference<Throwable> failed = new AtomicReference<>();
        AtomicReference<Throwable> writerFailed = new AtomicReference<>();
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
            writing = new Thread(() -> {
                try {
                    writer.run();
                } catch (Throwable t) {
                    writerFailed.set(t);
                }
            }, "writer (test)");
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
        assertEquals("the writer did not fail", "null", String.valueOf(writerFailed.get()));
        return where(failed.get()) + "; the writer waited for the walk: " + waited;
    }

    private static cz.caver.nma.model.NMAResult lastResult;

    /** The case-study structure and tunnel, as CaseStudyRankingPinTest loads them (the tunnel's lining resolves). */
    private static Tunnel caseStudy(String name) throws Exception {
        Structure outp = NetworkFixture.open(NetworkFixture.outp(), name);
        org.openide.util.Lookup.getDefault().lookup(cz.caver.controller.selection.SelectionController.class)
                .structureAdded(new StructureEvent(RoundTrip.structures, outp));
        lastResult = NetworkFixture.modes(outp);
        NetworkFixture.nma.getInitialPositionMapByStruct(outp, 0);
        RoundTrip.structures.setActiveStructure(outp);
        Tunnel tunnel = ReferenceNetData.caseStudyTunnel(outp);
        tunnel.setTunnelResult(new com.caversoft.tunnel.model.TunnelResult());
        NetworkFixture.nma.setActiveTunnel(tunnel, true);
        return tunnel;
    }

    private static void closeAll() throws Exception {
        for (Structure s : new java.util.ArrayList<>(RoundTrip.structures.getStructures())) {
            NetworkFixture.close(s);
        }
    }

    /** The lining selection's error path clears another structure's proposals while a removal walks. */
    @Test
    public void theLiningErrorPathWaitsForTheRemovalsWalk() throws Exception {
        Structure removed = NetworkFixture.open(NetworkFixture.t3r(), "lw_lin_removed", "A");
        Structure other = new Structure();
        other.setId(Integer.MAX_VALUE - 7);
        Map<Structure, Map<?, ?>> proposals = map("nmaCombinationMapByStruct");
        Hold hold = new Hold();
        HeldStructure held = new HeldStructure(hold, 0);
        HeldStructure tail = new HeldStructure(null, 15);
        proposals.put(held, new HashMap<>());
        proposals.put(tail, new HashMap<>());
        proposals.put(other, new HashMap<>());
        Method error = NMAController.class.getDeclaredMethod("callLiningResiduesError", Structure.class);
        error.setAccessible(true);
        try {
            String outcome = removeWhileWriting(removed, hold, () -> {
                try {
                    error.invoke(NetworkFixture.nma, other);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            assertEquals("the removal ran to its end (" + outcome + ")", "null", outcome.split(";")[0]);
            assertFalse("the error path cleared the other structure's proposals", proposals.containsKey(other));
        } finally {
            proposals.remove(held);
            proposals.remove(tail);
            proposals.remove(other);
            if (RoundTrip.structures.getStructures().contains(removed)) {
                NetworkFixture.close(removed);
            }
        }
    }
}
