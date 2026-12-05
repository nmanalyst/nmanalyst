package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.computation.CancellationToken;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.LongSupplier;
import static cz.caver.nma.CorrelationPairsFixture.CHAINS;
import static cz.caver.nma.CorrelationPairsFixture.controller;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;

/**
 * A stopped correlation computation discards only what it stored itself: the threshold lists and the correlation map a
 * newer load published under the same chart result, after the computation's puts and before its stop check, stay (the
 * very objects, even when the lists hold the same values), and so does that load's dataset. A computation stopped
 * before it stored its lists removes no list; one stopped with nobody else publishing still leaves nothing of its own.
 * <p>
 * The real computation (compCorrs) of the pairs fixture's structures, small (the 1,000-or-fewer path) and over 1,000
 * residues (the batch path). Its token's generation supplier, read at each of its checks, is the hook: at the first
 * check once the computation's lists (or its correlation map) are stored, it publishes as a load would, then answers
 * that the computation is stopped, so the computation's own cleanup runs right after the publish, on the same thread.
 */
public class StoppedCorrelationKeepsNewerResultsTest {

    private static final List<Integer> NONE = Collections.emptyList();

    private Structure structure;
    private LongSupplier availableHeap;

    // what the hook saw stored by the computation, and what it published
    private boolean stopped;
    private List<Float> ownPositive;
    private List<Float> ownNegative;
    private List<Float> newerPositive;
    private List<Float> newerNegative;
    private Map<Residue, Map<Residue, Double>> newerMap;
    private CorrelationDataset newerDataset;

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    /** The memory check is not what this test is about. */
    @Before
    public void theMemoryCheckLetsTheMatrixThrough() {
        availableHeap = CorrelationMemoryEstimate.availableHeap;
        CorrelationMemoryEstimate.availableHeap = () -> Long.MAX_VALUE;
    }

    @After
    public void forgetTheStructure() {
        CorrelationMemoryEstimate.availableHeap = availableHeap;
        CorrelationPairsFixture.forget(structure);
    }

    @Test
    public void aSmallStructuresStoppedComputationKeepsANewerLoadsListsMapAndDataset() throws Exception {
        NMAsCorrelationChartResult key = stopAfterTheLists(12, true);
        assertTheNewerLoadStays(key);
    }

    @Test
    public void aStoppedBatchComputationKeepsANewerLoadsListsMapAndDataset() throws Exception {
        NMAsCorrelationChartResult key = stopAfterTheLists(1001, true);
        assertTheNewerLoadStays(key);
    }

    @Test
    public void aComputationStoppedBeforeItStoredItsListsRemovesNoList() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(12), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        // the first check once the computation's correlation map is made: the loop's first, before any list is stored
        computeUntilStopped(result, () -> controller.getCorrMap().get(key) != null, key, true);
        assertNull("the computation stored no list before its stop", ownPositive);
        assertNull("the computation stored no list before its stop", ownNegative);
        assertTheNewerLoadStays(key);
    }

    @Test
    public void aStoppedComputationWithNobodyElsePublishingLeavesNothingOfItsOwn() throws Exception {
        NMAsCorrelationChartResult key = stopAfterTheLists(12, false);
        assertNull("the stopped computation's positive list is discarded", controller.getCorrListPosMap().get(key));
        assertNull("the stopped computation's negative list is discarded", controller.getCorrListNegMap().get(key));
        assertNull("the stopped computation's correlation map is discarded", controller.getCorrMap().get(key));
        assertNull("a stopped computation stores no dataset", controller.getPrecomputedCorrelationDatasetMap().get(key));
    }

    /**
     * (review R1) A correlation map already under the key with no dataset beside it (a dataset-only removal leaves
     * one, NMAController's cache validation) is not the computation's own: a computation of 150 residues that writes
     * its first 100 rows into it and is stopped at its row check keeps it, with the lists beside it.
     */
    @Test
    public void aStoppedComputationKeepsACorrelationMapItFoundUnderItsKey() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(150), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        Map<Residue, Map<Residue, Double>> found = new HashMap<>();
        List<Float> foundPositive = new ArrayList<>(Collections.singletonList(0.5f));
        List<Float> foundNegative = new ArrayList<>(Collections.singletonList(-0.5f));
        controller.getCorrMap().put(key, found);
        controller.getCorrListPosMap().put(key, foundPositive);
        controller.getCorrListNegMap().put(key, foundNegative);
        // stopped at the first check after the computation wrote into the map: the row check at row 100
        runStopped(result, () -> {
            if (!found.isEmpty()) {
                stopped = true;
            }
            return stopped ? 1 : 0;
        });
        assertTrue("the computation wrote into the map it found before its stop", stopped);
        assertHolds("a correlation map the stopped computation found under its key stays", found,
                controller.getCorrMap().get(key));
        assertHolds("the positive list beside it stays", foundPositive, controller.getCorrListPosMap().get(key));
        assertHolds("the negative list beside it stays", foundNegative, controller.getCorrListNegMap().get(key));
    }

    /**
     * (review R2) The computation writes its rows into its own correlation map only: a newer load that replaced the map
     * under the key at the loop's first row check gets none of the rows of the computation, which is stopped at its
     * next row check (row 100 of 150), and keeps its map.
     */
    @Test
    public void aStoppedComputationWritesNoRowIntoANewerLoadsMap() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(150), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        newerMap = new HashMap<>();
        boolean[] published = {false};
        runStopped(result, () -> {
            if (stopped) {
                return 1;
            }
            if (published[0]) {
                stopped = true; // the next check: row 100
                return 1;
            }
            if (controller.getCorrMap().get(key) != null) {
                // the first check once the computation's map is made: row 0's; a newer load publishes its map
                controller.getCorrMap().put(key, newerMap);
                published[0] = true;
            }
            return 0;
        });
        assertTrue("the newer load published at row 0 and the computation was stopped after", published[0] && stopped);
        assertTrue("the newer load's map holds none of the stopped computation's rows: it holds " + newerMap.size(),
                newerMap.isEmpty());
        assertHolds("the newer load's map stays", newerMap, controller.getCorrMap().get(key));
    }

    /** A computation of a helix of the given size stopped at its first check once both its lists are stored. */
    private NMAsCorrelationChartResult stopAfterTheLists(int residues, boolean publish) throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(residues), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        computeUntilStopped(result, () -> controller.getCorrListNegMap().get(key) != null, key, publish);
        assertNotNull("the computation stored its positive list before its stop", ownPositive);
        assertNotNull("the computation stored its negative list before its stop", ownNegative);
        assertFalse(ownPositive.isEmpty());
        assertFalse(ownNegative.isEmpty());
        return key;
    }

    private void assertTheNewerLoadStays(NMAsCorrelationChartResult key) {
        assertHolds("a newer load's positive list stays after the stopped computation's cleanup", newerPositive,
                controller.getCorrListPosMap().get(key));
        assertHolds("a newer load's negative list stays after the stopped computation's cleanup", newerNegative,
                controller.getCorrListNegMap().get(key));
        assertHolds("a newer load's correlation map stays after the stopped computation's cleanup", newerMap,
                controller.getCorrMap().get(key));
        assertHolds("a newer load's dataset stays after the stopped computation's cleanup", newerDataset,
                controller.getPrecomputedCorrelationDatasetMap().get(key));
    }

    /** The very object, with a short message (a list's text would be a million values long). */
    private static void assertHolds(String what, Object expected, Object held) {
        assertTrue(what + ": the map holds " + (held == null ? "nothing" : "another object"), held == expected);
    }

    /**
     * Runs compCorrs with a token that answers "stopped" at the first check once {@code due} holds; just before, when
     * {@code publish}, a newer load's results are put under the key: copies of the computation's own lists (equal, not
     * the same), or one value each when it stored none, a new correlation map and a new dataset.
     */
    private void computeUntilStopped(NMAResult result, java.util.function.BooleanSupplier due,
            NMAsCorrelationChartResult key, boolean publish) throws Exception {
        LongSupplier generation = () -> {
            if (stopped) {
                return 1;
            }
            if (!due.getAsBoolean()) {
                return 0;
            }
            stopped = true;
            ownPositive = controller.getCorrListPosMap().get(key);
            ownNegative = controller.getCorrListNegMap().get(key);
            if (publish) {
                newerPositive = ownPositive != null ? new ArrayList<>(ownPositive) : new ArrayList<>(Collections.singletonList(0.5f));
                newerNegative = ownNegative != null ? new ArrayList<>(ownNegative) : new ArrayList<>(Collections.singletonList(-0.5f));
                newerMap = new HashMap<>();
                newerDataset = new CorrelationDataset();
                controller.getCorrMap().put(key, newerMap);
                controller.getCorrListPosMap().put(key, newerPositive);
                controller.getCorrListNegMap().put(key, newerNegative);
                controller.getPrecomputedCorrelationDatasetMap().put(key, newerDataset);
                if (ownPositive != null) {
                    assertTrue("the newer load's lists hold the computation's values",
                            ownPositive.equals(newerPositive) && ownNegative.equals(newerNegative));
                }
            }
            return 1;
        };
        runStopped(result, generation);
        assertTrue("the hook ran", stopped);
    }

    /** Runs compCorrs with a token whose generation supplier is the given one; the computation must end stopped. */
    private void runStopped(NMAResult result, LongSupplier generation) throws Exception {
        Constructor<CancellationToken> newToken = CancellationToken.class.getDeclaredConstructor(
                long.class, LongSupplier.class, String.class);
        newToken.setAccessible(true);
        CancellationToken token = newToken.newInstance(0L, generation, "stopped correlations of " + structure.getName());

        Class<?> reporterClass = Class.forName(NMAController.class.getName() + "$CorrelationProgressReporter");
        Constructor<?> newReporter = reporterClass.getDeclaredConstructor(
                Structure.class, ProgressHandle.class, CorrelationComputationManager.class);
        newReporter.setAccessible(true);
        ProgressHandle handle = ProgressHandleFactory.createHandle("correlations of " + structure.getName());
        handle.start(100);
        Object reporter = newReporter.newInstance(structure, handle, new CorrelationComputationManager());
        Method compCorrs = NMAController.class.getMethod("compCorrs", NMAResult.class, List.class, reporterClass,
                CancellationToken.class);
        try {
            compCorrs.invoke(controller, result, CHAINS, reporter, token);
            fail("the computation was not stopped");
        } catch (InvocationTargetException e) {
            assertTrue("the computation ends stopped: " + e.getCause(), e.getCause() instanceof CancellationException);
        } finally {
            handle.finish();
        }
    }
}
