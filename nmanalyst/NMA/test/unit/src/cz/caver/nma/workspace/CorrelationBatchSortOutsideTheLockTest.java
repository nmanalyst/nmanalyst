package cz.caver.nma.workspace;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import cz.caver.nma.computation.CancellationToken;
import cz.caver.nma.computation.SafePoints;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.api.progress.ProgressHandleFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * (apply 233, card R244; apply 232's review, R6) A structure over 1,000 residues has its two correlation value lists
 * stored by the batch path, which sorted each list by absolute value while holding that list map's lock. Since the maps
 * are synchronized maps (apply 232), every read of them, the screen's thread's included, takes that lock, so a read
 * waited for the sort of a list of millions of values. Each list is now sorted before its lock is taken, and only the
 * put happens under it. The test runs the batch path on an ordinary structure (the size test is its caller's), holds
 * it where each list is about to be sorted (the safe points correlations.batch-sort-positive and
 * correlations.batch-sort-negative) and reads that list's map from another thread meanwhile: the read must end within
 * two seconds. The safe points are passed inside the sort's own helper, so they move with the sort (apply 233's review,
 * R2). While a list is sorted neither list is stored yet: both are sorted first and put one after the other (R1). The
 * stored lists hold the positive and the negative values, each sorted by absolute value, one for each pair of the
 * made-up matrix more than 8 A apart (R8). The class removes what it put in the maps and the structure it opened.
 */
public class CorrelationBatchSortOutsideTheLockTest {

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

    /** Whether the read, from a thread of its own, ends within two seconds. */
    private static boolean readEnds(Runnable read) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        Thread reader = new Thread(() -> {
            read.run();
            done.countDown();
        }, "list-map-reader");
        reader.setDaemon(true);
        reader.start();
        return done.await(2, TimeUnit.SECONDS);
    }

    private static void assertSortedByAbsoluteValue(String what, List<Float> list, boolean positive) {
        for (int i = 0; i < list.size(); i++) {
            assertTrue(what + " holds only " + (positive ? "positive" : "negative") + " values",
                    positive ? list.get(i) > 0 : list.get(i) < 0);
            if (i > 0) {
                assertTrue(what + " is sorted by absolute value at " + i,
                        Math.abs(list.get(i - 1)) <= Math.abs(list.get(i)));
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    public void aReadOfTheListMapsEndsWhileTheBatchPathSortsItsLists() throws Exception {
        NMAController nma = NetworkFixture.nma;
        Structure s = NetworkFixture.open(NetworkFixture.cqw(), "batch_sort");
        List<String> chains = NetworkFixture.chosenChains(s);
        NMAsCorrelationChartResult key = new NMAsCorrelationChartResult(null, s, chains);
        NMAsCorrelationChartResult other = new NMAsCorrelationChartResult(null, s, Collections.singletonList("other"));
        try {
            Method residuesOf = NMAController.class.getDeclaredMethod("getChainListResidues", Structure.class, List.class);
            residuesOf.setAccessible(true);
            List<Residue> residues = (List<Residue>) residuesOf.invoke(nma, s, chains);
            int n = residues.size();
            assertTrue("the structure has residues", n > 10);
            // a correlation for every pair, positive and negative in turn, of varied sizes
            double[][] correlations = new double[n][n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    double size = 0.05 + ((i * 31 + j * 17) % 90) / 100.0;
                    correlations[i][j] = (i + j) % 2 == 0 ? size : -size;
                }
            }
            // the batch path's progress reporter, a bar that is not the structure's current one: it reports nothing
            Class<?> reporterType = Class.forName(NMAController.class.getName() + "$CorrelationProgressReporter");
            Field managerField = NMAController.class.getDeclaredField("correlationManager");
            managerField.setAccessible(true);
            Constructor<?> make = reporterType.getDeclaredConstructors()[0];
            make.setAccessible(true);
            Object reporter = make.newInstance(s, ProgressHandleFactory.createHandle("batch sort test"), managerField.get(nma));
            Method batch = NMAController.class.getDeclaredMethod("processCorrelationMatrixInBatches", double[][].class,
                    List.class, NMAsCorrelationChartResult.class, Map.class, Structure.class, HashSet.class, Map.class,
                    reporterType, CancellationToken.class);
            batch.setAccessible(true);

            SafePoints.Hold positive = SafePoints.hold("correlations.batch-sort-positive", s.getName());
            SafePoints.Hold negative = SafePoints.hold("correlations.batch-sort-negative", s.getName());
            AtomicReference<Throwable> failed = new AtomicReference<>();
            Thread worker = new Thread(() -> {
                try {
                    batch.invoke(nma, correlations, residues, key, new HashMap<>(), s, new HashSet<>(), new HashMap<>(),
                            reporter, null);
                } catch (Throwable t) {
                    failed.set(t);
                }
            }, "batch-correlation-worker");
            worker.setDaemon(true); // a worker the test leaves held cannot outlive the class's JVM
            worker.start();
            boolean reachedPositive = positive.awaitReached(120);
            boolean positiveFree = readEnds(() -> nma.getCorrListPosMap().get(other));
            positive.release();
            boolean reachedNegative = negative.awaitReached(120);
            boolean negativeFree = readEnds(() -> nma.getCorrListNegMap().get(other));
            // (review R1) while a list is sorted neither is stored yet: a reader never finds the new positive list
            // without its negative one for longer than the two puts take
            boolean positiveStored = nma.getCorrListPosMap().get(key) != null;
            boolean negativeStored = nma.getCorrListNegMap().get(key) != null;
            negative.release();
            worker.join(120_000);

            assertNull("the batch path failed: " + failed.get(), failed.get());
            assertTrue("the batch path reached the sort of its positive list", reachedPositive);
            assertTrue("the batch path reached the sort of its negative list", reachedNegative);
            assertTrue("a read of the positive list map ends while the positive list is sorted", positiveFree);
            assertTrue("a read of the negative list map ends while the negative list is sorted", negativeFree);
            assertEquals("while the negative list is sorted, the positive list is stored only with the negative one",
                    negativeStored, positiveStored);
            List<Float> pos = nma.getCorrListPosMap().get(key);
            List<Float> neg = nma.getCorrListNegMap().get(key);
            assertTrue("the positive list is stored and not empty", pos != null && !pos.isEmpty());
            assertTrue("the negative list is stored and not empty", neg != null && !neg.isEmpty());
            assertSortedByAbsoluteValue("the positive list", pos, true);
            assertSortedByAbsoluteValue("the negative list", neg, false);
            // (review R8) one value for each pair of the made-up matrix that counts: both residues with a C-alpha,
            // more than 8 A apart at the structure's active initial snapshot, positive or negative
            int snapshot = nma.getActiveInitialStructureSnapshotIdByStruct(s);
            int expectedPositive = 0;
            int expectedNegative = 0;
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    Residue a = residues.get(i);
                    Residue b = residues.get(j);
                    if (a.getAlphaCarbon() != null && b.getAlphaCarbon() != null && VecmathUtils.distance(
                            a.getAlphaCarbon().getPosition(snapshot), b.getAlphaCarbon().getPosition(snapshot)) > 8) {
                        if (correlations[i][j] > 0) {
                            expectedPositive++;
                        } else if (correlations[i][j] < 0) {
                            expectedNegative++;
                        }
                    }
                }
            }
            assertTrue("the made-up matrix has pairs of each sign more than 8 A apart",
                    expectedPositive > 0 && expectedNegative > 0);
            assertEquals("the positive list holds one value per positive pair more than 8 A apart",
                    expectedPositive, pos.size());
            assertEquals("the negative list holds one value per negative pair more than 8 A apart",
                    expectedNegative, neg.size());
            assertEquals("the reads asked for another key, which holds nothing", null, nma.getCorrListPosMap().get(other));
        } finally {
            SafePoints.clear();
            nma.getCorrListPosMap().remove(key);
            nma.getCorrListNegMap().remove(key);
            NetworkFixture.close(s);
        }
    }
}
