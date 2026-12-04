package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * (apply 226, card R232; apply 225's review, R3) A structure's mode list, and its list of mode combinations, are read
 * by one get without the controller's lock, while other structures' lists are put under it. A put that makes the map
 * grow moves every entry to a larger table; a plain map shows the larger table before it has moved the entries, so a
 * get in between finds nothing for a structure whose list is there. The test reads one present structure's list
 * without a pause while another thread puts many structures' lists into a map that starts small, round after round,
 * and counts the reads that found nothing: there must be none. The present structure's id puts it in the last bucket
 * of every table up to 65,536 buckets (a structure hashes to 469 + its id), which a growing plain map moves last. Each round runs on
 * a fresh map of the kind the controller holds, put in the controller's field by reflection; the controller's own map
 * is put back at the end, so the class leaves nothing behind.
 */
public class ModeMapReadWhileGrowingTest {

    private static final int ROUNDS = 30, PUTS = 8_192, PRESENT_ID = 65_066;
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
    public void aReadDuringPutsThatGrowTheModeListMapFindsThePresentList() throws Exception {
        readsWhileGrowing(false);
    }

    @Test
    public void aReadDuringPutsThatGrowTheCombinationListMapFindsThePresentList() throws Exception {
        readsWhileGrowing(true);
    }

    private static void put(Structure s, boolean combinations) {
        if (combinations) {
            nma.setNMACombinationListByStruct(s, new ArrayList<NMACombination>());
        } else {
            nma.setNmaListByStruct(s, new ArrayList<NMA>());
        }
    }

    private static Object got(Structure s, boolean combinations) {
        return combinations ? NMAController.getNMACombinationListByStruct(s) : NMAController.getNmaListByStruct(s);
    }

    private static void readsWhileGrowing(boolean combinations) throws Exception {
        Field field = NMAController.class.getDeclaredField(combinations ? "nmaCombinationsMapByStruct" : "nmasMapByStruct");
        field.setAccessible(true);
        Object own = field.get(null);
        assertTrue("the controller holds its map", own != null);
        assertEquals("the present structure hashes to 65535", 65_535, structure(PRESENT_ID).hashCode());
        Structure present = structure(PRESENT_ID);
        List<Structure> others = new ArrayList<>();
        for (int i = 0; i < PUTS; i++) {
            others.add(structure(914_000 + i));
        }
        AtomicLong reads = new AtomicLong(), misses = new AtomicLong(), readsDuringPuts = new AtomicLong();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                field.set(null, own.getClass().newInstance());
                put(present, combinations);
                AtomicBoolean putting = new AtomicBoolean(), done = new AtomicBoolean();
                CountDownLatch reading = new CountDownLatch(1);
                Thread reader = new Thread(() -> {
                    reading.countDown();
                    while (!done.get()) {
                        boolean during = putting.get();
                        reads.incrementAndGet();
                        if (during) {
                            readsDuringPuts.incrementAndGet();
                        }
                        if (got(present, combinations) == null) {
                            misses.incrementAndGet();
                        }
                    }
                }, "mode-map-reader");
                reader.setDaemon(true);
                reader.start();
                try {
                    assertTrue("the reader started", reading.await(10, TimeUnit.SECONDS));
                    putting.set(true);
                    for (Structure s : others) {
                        put(s, combinations);
                    }
                    putting.set(false);
                } finally {
                    done.set(true); // a round that fails stops its reader too (apply 226's review, R5)
                    reader.join(10_000);
                }
                assertTrue("the reader ended", !reader.isAlive());
            }
        } finally {
            field.set(null, own);
        }
        System.out.println("MAPREAD|" + (combinations ? "combinations" : "modes") + "|reads " + reads + "|during the puts "
                + readsDuringPuts + "|found nothing " + misses);
        assertTrue("the reader read while the map grew (" + readsDuringPuts + " reads)", readsDuringPuts.get() > ROUNDS);
        assertEquals("reads of a present structure's list that found nothing, of " + reads + " reads", 0, misses.get());
    }
}
