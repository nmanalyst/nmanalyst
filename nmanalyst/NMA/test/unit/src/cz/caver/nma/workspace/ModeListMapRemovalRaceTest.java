package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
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
 * list and waits for it, at most two seconds, before the walk goes on. With the walk and the writers under the lock, the
 * writer waits for the walk's end: no exception, the removed structure's list is gone and the new one's is there. The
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
        walkAndWrite(false);
    }

    /**
     * (apply 223's review, R3) The same for the sibling map of the structures' mode combinations, which the removal
     * walks too and the CNMV's load and computation write (setNMACombinationListByStruct).
     */
    @Test
    public void aCombinationListWriterDuringTheRemovalsWalkWaitsForTheWalksEnd() throws Exception {
        walkAndWrite(true);
    }

    private static void put(Structure s, boolean combinations) {
        if (combinations) {
            nma.setNMACombinationListByStruct(s, new ArrayList<cz.caver.nma.model.NMACombination>());
        } else {
            nma.setNmaListByStruct(s, new ArrayList<NMA>());
        }
    }

    private static Object got(Structure s, boolean combinations) {
        return combinations ? NMAController.getNMACombinationListByStruct(s) : NMAController.getNmaListByStruct(s);
    }

    private static void walkAndWrite(boolean combinations) throws Exception {
        Structure removed = structure(combinations ? 912_201 : 912_001);
        Structure written = structure(combinations ? 912_202 : 912_002);
        CountDownLatch walking = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicBoolean hooked = new AtomicBoolean();
        AtomicBoolean writerDoneDuringTheWalk = new AtomicBoolean();
        List<Structure> keys = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            final int id = (combinations ? 912_300 : 912_100) + i;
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
                            writerDoneDuringTheWalk.set(writerDone.await(2, TimeUnit.SECONDS));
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
                    put(written, combinations);
                }
            } catch (Throwable t) {
                writerFailed.set(t);
            } finally {
                writerDone.countDown();
            }
        }, "mode-list-writer");
        try {
            put(removed, combinations);
            for (Structure k : keys) {
                put(k, combinations);
            }
            writer.start();
            nma.removeFromModeDataMapsByStruct(removed);
            writer.join(30_000);
            assertTrue("the walk reached a key that lets the writer write", hooked.get());
            assertNull("the writer failed: " + writerFailed.get(), writerFailed.get());
            assertEquals("the writer is done", 0, writerDone.getCount());
            assertFalse("the writer wrote during the removal's walk", writerDoneDuringTheWalk.get());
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
