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

    /**
     * (apply 234's review R3) A stop at the last check, the one before the dataset is stored, leaves none of the
     * computation's objects: neither its map nor its two lists (before, the whole map and both lists stayed).
     */
    @Test
    public void aStopAtTheLastCheckLeavesNoneOfTheComputationsObjects() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(12), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        boolean[] armed = {false};
        runStopped(result, () -> {
            if (stopped) {
                return 1;
            }
            if (armed[0]) {
                stopped = true; // the next check: the last one, before the dataset is stored
                return 1;
            }
            if (controller.getCorrListNegMap().get(key) != null) {
                armed[0] = true; // the first check once both lists are stored passes
            }
            return 0;
        });
        assertTrue("the stop came at the check after the lists' one", stopped);
        assertNothingUnder("after a stop at the last check", key);
    }

    /**
     * (apply 234's review R4) A stop inside the batch method (a structure over 1,000 residues, at its first batch's
     * check) leaves no correlation map the computation made (before, the empty map it made stayed).
     */
    @Test
    public void aStopInsideTheBatchMethodLeavesNoMapItMade() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(1001), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        runStopped(result, () -> {
            if (controller.getCorrMap().get(key) != null) {
                stopped = true; // the first check once the map is made: the batch method's first
            }
            return stopped ? 1 : 0;
        });
        assertTrue("the stop came once the map was made", stopped);
        assertNothingUnder("after a stop inside the batch method", key);
    }

    /**
     * (apply 234's review R5) An exception inside the loop (thrown here by the progress reporter's manager at row 21 of
     * 150, the test's own code) leaves no map the computation made, and reaches the caller as before: the very exception.
     */
    @Test
    public void anExceptionInsideTheLoopLeavesNoMapItMadeAndReachesTheCaller() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(150), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        IllegalStateException failure = new IllegalStateException("a failure inside the correlation loop (test)");
        boolean[] thrown = {false};
        CorrelationComputationManager manager = new CorrelationComputationManager() {
            @Override
            public boolean isCurrentProgressHandle(Structure s, ProgressHandle h) {
                return true;
            }

            @Override
            public void updateProgress(Structure s, int percentage, String message) {
                if (!thrown[0] && message != null && message.startsWith("Processing residue 21/")) {
                    thrown[0] = true;
                    throw failure;
                }
            }
        };
        Throwable ended = runToItsEnd(result, () -> 0, manager);
        assertTrue("the failure was thrown inside the loop", thrown[0]);
        assertTrue("the caller gets the very exception: " + ended, ended == failure);
        assertNothingUnder("after an exception inside the loop", key);
    }

    /**
     * (review R2) A map and two lists found under the key (no dataset beside them: a dataset-only removal leaves them) are
     * not the computation's: stopped at its last check, after its own lists replaced the found ones, the computation
     * puts the found lists back, and keeps the found map.
     */
    @Test
    public void aStopAtTheLastCheckPutsBackTheListsItsOwnReplaced() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(12), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        Map<Residue, Map<Residue, Double>> found = new HashMap<>();
        List<Float> foundPositive = new ArrayList<>(Collections.singletonList(0.5f));
        List<Float> foundNegative = new ArrayList<>(Collections.singletonList(-0.5f));
        controller.getCorrMap().put(key, found);
        controller.getCorrListPosMap().put(key, foundPositive);
        controller.getCorrListNegMap().put(key, foundNegative);
        boolean[] armed = {false};
        runStopped(result, () -> {
            if (stopped) {
                return 1;
            }
            if (armed[0]) {
                stopped = true; // the next check: the last one, before the dataset is stored
                return 1;
            }
            if (controller.getCorrListNegMap().get(key) != foundNegative) {
                armed[0] = true; // the first check once the computation's own lists replaced the found ones passes
            }
            return 0;
        });
        assertTrue("the stop came after the computation's own lists were put", stopped);
        assertHolds("the found correlation map stays", found, controller.getCorrMap().get(key));
        assertHolds("the found positive list is put back", foundPositive, controller.getCorrListPosMap().get(key));
        assertHolds("the found negative list is put back", foundNegative, controller.getCorrListNegMap().get(key));
        assertTrue("a stopped computation leaves no dataset",
                controller.getPrecomputedCorrelationDatasetMap().get(key) == null);
    }

    /**
     * (review R1) Once the dataset is stored the computation's result is whole: a failure after that (thrown here by the
     * reporter's manager at the last progress message, the test's own code) still reaches the caller, and the result
     * stays as on c0e876014, dataset, map and both lists, beside the sticks' flag the computation set.
     */
    @Test
    public void aFailureAfterTheResultIsStoredKeepsTheWholeResult() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(12), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        NMAsCorrelationChartResult key = controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS);
        IllegalStateException failure = new IllegalStateException("a failure after the dataset is stored (test)");
        boolean[] thrown = {false};
        CorrelationComputationManager manager = new CorrelationComputationManager() {
            @Override
            public boolean isCurrentProgressHandle(Structure s, ProgressHandle h) {
                return true;
            }

            @Override
            public void updateProgress(Structure s, int percentage, String message) {
                if (!thrown[0] && "Correlation computation complete".equals(message)) {
                    thrown[0] = true;
                    throw failure;
                }
            }
        };
        Throwable ended = runToItsEnd(result, () -> 0, manager);
        assertTrue("the failure was thrown after the dataset was stored", thrown[0]);
        assertTrue("the caller gets the very exception: " + ended, ended == failure);
        assertTrue("the dataset stays", controller.getPrecomputedCorrelationDatasetMap().get(key) != null);
        assertTrue("the correlation map stays", controller.getCorrMap().get(key) != null);
        assertTrue("the positive list stays", controller.getCorrListPosMap().get(key) != null);
        assertTrue("the negative list stays", controller.getCorrListNegMap().get(key) != null);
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
        keepsACorrelationMapItFound(150);
    }

    /**
     * (apply 236's review R1) The same on the batch path (1,001 residues), which fills the map since apply 236: stopped
     * at its first check once it wrote into the found map (after its first batch), it keeps the map and the lists.
     */
    @Test
    public void aStoppedBatchComputationKeepsACorrelationMapItFoundUnderItsKey() throws Exception {
        keepsACorrelationMapItFound(1001);
    }

    private void keepsACorrelationMapItFound(int residues) throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(residues), NONE);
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
        writesNoRowIntoANewerMap(150);
    }

    /**
     * (apply 236's review R1) The same on the batch path (1,001 residues): a newer map published at the batch method's
     * first check gets none of the rows of its first batch, and stays after the stop at the next check.
     */
    @Test
    public void aStoppedBatchComputationWritesNoRowIntoANewerLoadsMap() throws Exception {
        writesNoRowIntoANewerMap(1001);
    }

    private void writesNoRowIntoANewerMap(int residues) throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(residues), NONE);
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
        Throwable ended = runToItsEnd(result, generation, new CorrelationComputationManager());
        assertTrue("the computation ends stopped: " + ended, ended instanceof CancellationException);
    }

    /**
     * Runs compCorrs with a token whose generation supplier is the given one and a reporter reporting to the given
     * manager; returns what compCorrs threw to its caller, or fails when it returned.
     */
    private Throwable runToItsEnd(NMAResult result, LongSupplier generation, CorrelationComputationManager manager)
            throws Exception {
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
        Object reporter = newReporter.newInstance(structure, handle, manager);
        Method compCorrs = NMAController.class.getMethod("compCorrs", NMAResult.class, List.class, reporterClass,
                CancellationToken.class);
        try {
            compCorrs.invoke(controller, result, CHAINS, reporter, token);
            fail("the computation ended normally");
            return null;
        } catch (InvocationTargetException e) {
            return e.getCause();
        } finally {
            handle.finish();
        }
    }

    /** Nothing of the computation is left under the key: no map, no list, no dataset (none was there before it). */
    private static void assertNothingUnder(String when, NMAsCorrelationChartResult key) {
        assertTrue(when + ": no correlation map is left", controller.getCorrMap().get(key) == null);
        assertTrue(when + ": no positive list is left", controller.getCorrListPosMap().get(key) == null);
        assertTrue(when + ": no negative list is left", controller.getCorrListNegMap().get(key) == null);
        assertTrue(when + ": no dataset is left", controller.getPrecomputedCorrelationDatasetMap().get(key) == null);
    }
}
