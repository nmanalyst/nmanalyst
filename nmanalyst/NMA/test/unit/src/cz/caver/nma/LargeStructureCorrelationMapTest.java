package cz.caver.nma;

import com.caversoft.core.vecmath.VecmathUtils;
import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.computation.CancellationToken;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAsCorrelationChartResult;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;
import static cz.caver.nma.CorrelationPairsFixture.CHAINS;
import static cz.caver.nma.CorrelationPairsFixture.controller;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;

/**
 * (apply 235's review R8) A computed structure over 1,000 residues, whose matrix the batch path processes, has its
 * correlation map filled as the computation runs, with the values the computation found: the sticks read each pair
 * from that map. For one positive and one negative pair over their thresholds (more than 8 A apart), the value read is
 * the computation's own double, bit for bit, right after the computation and after its result is processed. Before,
 * the batch path left the map empty: it read 0 until the result's processing rebuilt the map from the heat map's
 * floats.
 * <p>
 * A helix of 1,001 residues; the real computation; the matrix it found is computed again by the same public steps.
 */
public class LargeStructureCorrelationMapTest {

    private static final List<Integer> NONE = Collections.emptyList();

    private Structure structure;
    private LongSupplier availableHeap;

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
    public void rightAfterTheComputationTheMapHoldsTheValuesItFound() throws Exception {
        NMAResult result = computeALargeStructure();
        assertPairsOverTheirThresholdsReadTheFoundValues(result, "right after the computation");
    }

    @Test
    public void afterItsResultIsProcessedTheMapStillHoldsTheValuesItFound() throws Exception {
        NMAResult result = computeALargeStructure();
        CorrelationDataset dataset = controller.getPrecomputedCorrelationDatasetMap()
                .get(controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS));
        assertTrue("the computation stored its dataset", dataset != null && !dataset.isEmpty());
        controller.processComputationResult(dataset, structure, CHAINS);
        assertPairsOverTheirThresholdsReadTheFoundValues(result, "after the result's processing");
    }

    /**
     * The batch path and the smaller structures' path store the same correlation map for the same structure and
     * pairs, bit for bit: a helix of 150 residues computed by compCorrs (the smaller structures' path), and the batch
     * method called on the same matrix and residues with a map of its own.
     */
    @Test
    public void bothPathsStoreTheSameMapForTheSameStructure() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(150), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        compute(result);
        Map<Residue, Map<Residue, Double>> small = controller.getCorrMap()
                .get(controller.getNMAsCorrelationChartResult(result.getNMAs(), structure, CHAINS));
        assertTrue("the smaller structures' path filled its map", small != null && !small.isEmpty());

        List<Residue> residues = controller.getChainListResidues(structure, CHAINS);
        double[][] found = controller._standardize(controller._expected_inner_product(result), residues.size());
        Map<Residue, Map<Residue, Double>> batch = new HashMap<>();
        NMAsCorrelationChartResult other = new NMAsCorrelationChartResult(null, structure,
                Collections.singletonList("other"));
        Method method = NMAController.class.getDeclaredMethod("processCorrelationMatrixInBatches", double[][].class,
                List.class, NMAsCorrelationChartResult.class, Map.class, Structure.class, HashSet.class, Map.class,
                reporterClass(), CancellationToken.class);
        method.setAccessible(true);
        ProgressHandle handle = ProgressHandleFactory.createHandle("batch path of " + structure.getName());
        try {
            method.invoke(controller, found, residues, other, batch, structure, new HashSet<>(), new HashMap<>(),
                    reporter(handle), null);
        } finally {
            controller.getCorrListPosMap().remove(other);
            controller.getCorrListNegMap().remove(other);
        }

        assertTrue("both maps have the same rows: " + small.size() + " and " + batch.size(),
                small.keySet().equals(batch.keySet()));
        int pairs = 0;
        for (Map.Entry<Residue, Map<Residue, Double>> row : small.entrySet()) {
            Map<Residue, Double> batchRow = batch.get(row.getKey());
            assertTrue("both rows have the same columns", row.getValue().keySet().equals(batchRow.keySet()));
            for (Map.Entry<Residue, Double> cell : row.getValue().entrySet()) {
                double a = cell.getValue();
                double b = batchRow.get(cell.getKey());
                assertTrue("a pair holds " + a + " on one path and " + b + " on the other",
                        Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b));
                pairs++;
            }
        }
        assertTrue("every pair compared", pairs == residues.size() * residues.size());
    }

    /** A helix of 1,001 residues and its modes, its correlations computed (the result not processed yet). */
    private NMAResult computeALargeStructure() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(1001), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        compute(result);
        return result;
    }

    /** The real compCorrs on the result (its result not processed). */
    private void compute(NMAResult result) throws Exception {
        ProgressHandle handle = ProgressHandleFactory.createHandle("correlations of " + structure.getName());
        handle.start(100);
        Method compCorrs = NMAController.class.getMethod("compCorrs", NMAResult.class, List.class, reporterClass());
        try {
            compCorrs.invoke(controller, result, CHAINS, reporter(handle));
        } finally {
            handle.finish();
        }
    }

    private static Class<?> reporterClass() throws ClassNotFoundException {
        return Class.forName(NMAController.class.getName() + "$CorrelationProgressReporter");
    }

    private Object reporter(ProgressHandle handle) throws Exception {
        Constructor<?> newReporter = reporterClass().getDeclaredConstructor(
                Structure.class, ProgressHandle.class, CorrelationComputationManager.class);
        newReporter.setAccessible(true);
        return newReporter.newInstance(structure, handle, new CorrelationComputationManager());
    }

    /**
     * The matrix the computation found (the same public steps), one positive and one negative pair over the sticks'
     * thresholds and more than 8 A apart, and what the sticks read for each: the found double, bit for bit.
     */
    private void assertPairsOverTheirThresholdsReadTheFoundValues(NMAResult result, String when) throws Exception {
        List<Residue> residues = controller.getChainListResidues(structure, CHAINS);
        assertTrue("the batch path's size", residues.size() > 1000);
        double[][] found = controller._standardize(controller._expected_inner_product(result), residues.size());
        float positiveThreshold = controller.getCorrelationThresholdPos(structure);
        float negativeThreshold = controller.getCorrelationThresholdNeg(structure);
        int snapshot = controller.getActiveInitialStructureSnapshotIdByStruct(structure);
        int[] positive = null;
        int[] negative = null;
        for (int i = 0; i < residues.size() && (positive == null || negative == null); i++) {
            for (int j = i + 1; j < residues.size() && (positive == null || negative == null); j++) {
                Residue a = residues.get(i);
                Residue b = residues.get(j);
                if (VecmathUtils.distance(a.getAlphaCarbon().getPosition(snapshot),
                        b.getAlphaCarbon().getPosition(snapshot)) <= 8) {
                    continue;
                }
                float value = (float) found[i][j];
                if (positive == null && value > positiveThreshold && value <= 1f) {
                    positive = new int[]{i, j};
                } else if (negative == null && value < negativeThreshold && value >= -1f) {
                    negative = new int[]{i, j};
                }
            }
        }
        assertTrue("a positive pair over its threshold exists", positive != null);
        assertTrue("a negative pair over its threshold exists", negative != null);
        for (int[] pair : new int[][]{positive, negative}) {
            double expected = found[pair[0]][pair[1]];
            double read = controller.getCorrelation(structure, residues.get(pair[0]), residues.get(pair[1]));
            assertTrue(when + ": the pair " + pair[0] + "-" + pair[1] + " reads " + read + ", the computation found "
                    + expected, Double.doubleToRawLongBits(read) == Double.doubleToRawLongBits(expected));
        }
    }
}
