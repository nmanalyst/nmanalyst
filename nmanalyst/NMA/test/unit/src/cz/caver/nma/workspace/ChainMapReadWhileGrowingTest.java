package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Chain;
import cz.caver.nma.NMAController;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
 * (apply 227, card R236; apply 226's review, R4) The controller's maps of each structure's active chains and of the
 * chains its fluctuation chart shows are read by one get without a lock, while other structures' lists are put. A put
 * that makes a plain map grow moves every entry to a larger table, and a get in between finds nothing for a structure
 * whose list is there; the readers then fall back to the chains the modes were computed for, or leave the structure
 * out, without saying so. As apply 226's ModeMapReadWhileGrowingTest: a reader reads one present structure's list
 * through the controller's getter without a pause while the test puts 8,192 other structures' lists into a fresh map
 * of the kind the controller holds, round after round, and counts the reads that found nothing: there must be none.
 * The puts go straight into the map (the chain setter also fires an event to the windows each time). The present
 * structure's id gives it the hash 65,535 (a structure hashes to 469 + its id), the last bucket of every table up to
 * 65,536 buckets, which a growing plain map moves last. Each round's map is put in the controller's field by
 * reflection; the controller's own map is put back at the end, so the class leaves nothing behind.
 */
public class ChainMapReadWhileGrowingTest {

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
    public void aReadDuringPutsThatGrowTheActiveChainMapFindsThePresentList() throws Exception {
        readsWhileGrowing(false);
    }

    @Test
    public void aReadDuringPutsThatGrowTheFluctuationChainMapFindsThePresentList() throws Exception {
        readsWhileGrowing(true);
    }

    private static Object got(Structure s, boolean fluctuations) {
        return fluctuations ? nma.getActiveChainFluctuationsListByStruct(s) : nma.getActiveChainListByStruct(s);
    }

    @SuppressWarnings("unchecked")
    private static void readsWhileGrowing(boolean fluctuations) throws Exception {
        Field field = NMAController.class.getDeclaredField(
                fluctuations ? "activeChainFluctuationsListByStruct" : "activeChainListByStruct");
        field.setAccessible(true);
        Object own = field.get(nma);
        assertTrue("the controller holds its map", own != null);
        assertEquals("the present structure hashes to 65535", 65_535, structure(PRESENT_ID).hashCode());
        Structure present = structure(PRESENT_ID);
        List<Structure> others = new ArrayList<>();
        for (int i = 0; i < PUTS; i++) {
            others.add(structure(915_000 + i));
        }
        AtomicLong reads = new AtomicLong(), misses = new AtomicLong(), readsDuringPuts = new AtomicLong();
        try {
            for (int round = 0; round < ROUNDS; round++) {
                Map<Structure, List<Chain>> map = (Map<Structure, List<Chain>>) own.getClass().newInstance();
                field.set(nma, map);
                map.put(present, new ArrayList<Chain>());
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
                        if (got(present, fluctuations) == null) {
                            misses.incrementAndGet();
                        }
                    }
                }, "chain-map-reader");
                reader.setDaemon(true);
                reader.start();
                try {
                    assertTrue("the reader started", reading.await(10, TimeUnit.SECONDS));
                    putting.set(true);
                    for (Structure s : others) {
                        map.put(s, new ArrayList<Chain>());
                    }
                    putting.set(false);
                } finally {
                    done.set(true); // a round that fails stops its reader too
                    reader.join(10_000);
                }
                assertTrue("the reader ended", !reader.isAlive());
            }
        } finally {
            field.set(nma, own);
        }
        System.out.println("CHAINREAD|" + (fluctuations ? "fluctuation chains" : "active chains") + "|reads " + reads
                + "|during the puts " + readsDuringPuts + "|found nothing " + misses);
        assertTrue("the reader read while the map grew (" + readsDuringPuts + " reads)", readsDuringPuts.get() > ROUNDS);
        assertEquals("reads of a present structure's list that found nothing, of " + reads + " reads", 0, misses.get());
    }
}
