package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.function.LongSupplier;
import static cz.caver.nma.CorrelationPairsFixture.byValue;
import static cz.caver.nma.CorrelationPairsFixture.controller;
import static cz.caver.nma.CorrelationPairsFixture.listByTheRule;
import static cz.caver.nma.CorrelationPairsFixture.negativeList;
import static cz.caver.nma.CorrelationPairsFixture.negativeListOfChainA;
import static cz.caver.nma.CorrelationPairsFixture.percentile;
import static cz.caver.nma.CorrelationPairsFixture.positiveList;
import static cz.caver.nma.CorrelationPairsFixture.positiveListOfChainA;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A correlation computation on a structure over 1,000 residues, which processes the matrix in batches, keeps the
 * threshold lists its batches build: the sticks' thresholds are taken over the pairs of a smaller structure's rule
 * (both residues with a C-alpha, more than 8 A apart, so no self pair), not over empty lists. A workspace load of the
 * computation's correlation file gives the same lists, under the structure's one chart result, and so the same
 * thresholds.
 * <p>
 * A helix of 1,001 residues; the real computation, the real writer and the real loader.
 */
public class LargeStructureThresholdListsTest {

    private static final int RESIDUES = 1001;
    private static final List<Integer> NONE = Collections.emptyList();

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private Structure structure;
    private Structure loaded;
    private LongSupplier availableHeap;

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    /** What this test is about is not the memory check, which would refuse the matrix on a machine with a small heap. */
    @Before
    public void theMemoryCheckLetsTheMatrixThrough() {
        availableHeap = CorrelationMemoryEstimate.availableHeap;
        CorrelationMemoryEstimate.availableHeap = () -> Long.MAX_VALUE;
    }

    @After
    public void forgetTheStructures() {
        CorrelationMemoryEstimate.availableHeap = availableHeap;
        CorrelationPairsFixture.forget(structure);
        CorrelationPairsFixture.forget(loaded);
    }

    @Test
    public void aStructureOverAThousandResiduesKeepsItsThresholdListsAndALoadGivesTheSameThresholds() throws Exception {
        structure = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(RESIDUES), NONE);
        NMAResult result = CorrelationPairsFixture.modes(structure);
        CorrelationDataset computed = CorrelationPairsFixture.compute(result);

        List<Float> positive = listByTheRule(computed, true);
        List<Float> negative = listByTheRule(computed, false);
        assertFalse(positive.isEmpty());
        assertFalse(negative.isEmpty());
        assertEquals(byValue(positive), byValue(positiveList(result)));
        assertEquals(byValue(negative), byValue(negativeList(result)));
        assertEquals(percentile(positive, controller.getCorrelationThresholdPosSetVariable()),
                controller.getCorrelationThresholdPos(structure), 0f);
        assertEquals(percentile(negative, controller.getCorrelationThresholdNegSetVariable()),
                controller.getCorrelationThresholdNeg(structure), 0f);

        // The load of the written file, published whole
        File file = new File(folder.getRoot(), "large_corr.dat");
        CorrelationPairsFixture.write(structure, computed, file);
        loaded = CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(RESIDUES), NONE);
        NMAResult loadedResult = CorrelationPairsFixture.modes(loaded);
        CorrelationDataset loadedHeatMap = CorrelationPairsFixture.load(loaded, file, true);
        assertEquals((long) RESIDUES * RESIDUES, loadedHeatMap.size());

        List<Float> loadedPositive = positiveListOfChainA(loadedResult);
        List<Float> loadedNegative = negativeListOfChainA(loadedResult);
        assertEquals(1, CorrelationPairsFixture.chartResults(loaded).size());
        assertEquals(byValue(positive), byValue(loadedPositive));
        assertEquals(byValue(negative), byValue(loadedNegative));
        assertEquals(controller.getCorrelationThresholdPos(structure),
                percentile(loadedPositive, controller.getCorrelationThresholdPosSetVariable()), 0f);
        assertEquals(controller.getCorrelationThresholdNeg(structure),
                percentile(loadedNegative, controller.getCorrelationThresholdNegSetVariable()), 0f);
    }
}
