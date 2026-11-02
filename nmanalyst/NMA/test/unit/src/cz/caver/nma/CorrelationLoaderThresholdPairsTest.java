package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.model.NMAResult;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector3f;
import static cz.caver.nma.CorrelationPairsFixture.byValue;
import static cz.caver.nma.CorrelationPairsFixture.controller;
import static cz.caver.nma.CorrelationPairsFixture.corrMapValue;
import static cz.caver.nma.CorrelationPairsFixture.heatMapValue;
import static cz.caver.nma.CorrelationPairsFixture.negativeList;
import static cz.caver.nma.CorrelationPairsFixture.positiveList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A workspace load takes the correlation sticks' thresholds over the pairs a computation takes them over: two residues
 * whose C-alpha atoms are more than 8 A apart at the structure's reference snapshot. Every pair of the file still
 * reaches the heat map and the correlation map; the file's within8Angstroms flag marks every pair, so it cannot tell
 * the loader which pairs count. The loader keys its lists by the chart result the load then processes the dataset
 * under, so the structure has one chart result, as after a computation, and the sticks read the loaded lists.
 * <p>
 * Files written as the writer lays them out, loaded by the real loader, on a structure of five residues: C-alpha
 * atoms at 0, 5 and 12 A along x, a residue without a C-alpha, and a C-alpha 20 A along y. Then the real computation,
 * the real writer and the real loader on a helix of 24 residues.
 */
public class CorrelationLoaderThresholdPairsTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final List<Structure> made = new ArrayList<>();
    private Structure structure;
    private NMAResult result;
    private Structure loaded;
    private NMAResult loadedResult;

    @BeforeClass
    public static void installServices() throws Exception {
        CorrelationPairsFixture.install();
    }

    @AfterClass
    public static void removeTheHome() {
        CorrelationPairsFixture.uninstall();
    }

    @After
    public void forgetTheStructures() {
        for (Structure each : made) {
            CorrelationPairsFixture.forget(each);
        }
    }

    /**
     * The five-residue structure's nodes (residues 0, 1, 2 and 4; residue 3 has no C-alpha), loaded from a file of the
     * given lines, each also the other way round, and every other pair of the nodes at 0.0.
     */
    private CorrelationDataset loadFiveResidues(String... lines) throws Exception {
        structure = CorrelationPairsFixture.structure(new Vector3f[]{
            new Vector3f(0f, 0f, 0f), new Vector3f(5f, 0f, 0f), new Vector3f(12f, 0f, 0f),
            new Vector3f(30f, 0f, 0f), new Vector3f(0f, 20f, 0f)}, Collections.singleton(3));
        made.add(structure);
        result = CorrelationPairsFixture.modes(structure);
        List<String> text = new ArrayList<>();
        Set<String> given = new HashSet<>();
        for (String line : lines) {
            String[] tokens = line.split(" ");
            text.add(line);
            given.add(tokens[0] + " " + tokens[1]);
        }
        for (String line : lines) {
            String[] tokens = line.split(" ");
            if (given.add(tokens[1] + " " + tokens[0])) {
                text.add(tokens[1] + " " + tokens[0] + " " + tokens[2] + " " + tokens[3]);
            }
        }
        int[] nodes = {0, 1, 2, 4};
        for (int i : nodes) {
            for (int j : nodes) {
                if (given.add(i + " " + j)) {
                    text.add(i + " " + j + " 0.0 true");
                }
            }
        }
        File file = CorrelationPairsFixture.rawFile(folder.getRoot(), "five_corr.dat", nodes.length, text);
        return CorrelationPairsFixture.load(structure, file, true);
    }

    private Residue residue(int i) {
        return structure.getResidues().get(i);
    }

    @Test
    public void aNearPairReachesTheHeatMapButNotTheThresholdLists() throws Exception {
        CorrelationDataset heatMap = loadFiveResidues(
                "0 1 0.9 true",
                "1 2 -0.6 true",
                "0 2 0.4 true",
                "0 4 -0.3 true");

        assertEquals(0.9f, heatMapValue(heatMap, residue(0), residue(1)), 0f);
        assertEquals(0.9, corrMapValue(result, residue(0), residue(1)), 0.0);
        assertEquals(-0.6f, heatMapValue(heatMap, residue(1), residue(2)), 0f);
        assertEquals(-0.6, corrMapValue(result, residue(1), residue(2)), 0.0);
        assertFalse("a pair 5 A apart counts for the positive threshold", positiveList(result).contains(0.9f));
        assertFalse("a pair 7 A apart counts for the negative threshold", negativeList(result).contains(-0.6f));
    }

    @Test
    public void aFarPairReachesTheHeatMapAndTheThresholdLists() throws Exception {
        CorrelationDataset heatMap = loadFiveResidues(
                "0 2 0.4 true",
                "0 4 -0.3 true");

        assertEquals(0.4f, heatMapValue(heatMap, residue(0), residue(2)), 0f);
        assertEquals(0.4, corrMapValue(result, residue(0), residue(2)), 0.0);
        assertEquals(-0.3f, heatMapValue(heatMap, residue(0), residue(4)), 0f);
        assertEquals(Arrays.asList(0.4f, 0.4f), positiveList(result));
        assertEquals(Arrays.asList(-0.3f, -0.3f), negativeList(result));
    }

    @Test
    public void aSelfPairNeverReachesTheThresholdLists() throws Exception {
        CorrelationDataset heatMap = loadFiveResidues(
                "0 0 1.0 true",
                "2 2 1.0 true",
                "0 2 0.4 true");

        assertEquals(1.0f, heatMapValue(heatMap, residue(0), residue(0)), 0f);
        assertEquals(1.0, corrMapValue(result, residue(0), residue(0)), 0.0);
        assertEquals(Arrays.asList(0.4f, 0.4f), positiveList(result));
    }

    /**
     * A residue without a C-alpha is no node of the network: a file of the nodes holds none of its pairs, and neither
     * the heat map, the correlation map nor the lists hold it. Through the computation the same.
     */
    @Test
    public void aResidueWithoutAnAlphaCarbonIsKeptOutOfTheListsAsAComputationKeepsIt() throws Exception {
        CorrelationDataset heatMap = loadFiveResidues(
                "0 2 0.4 true");

        assertNull(heatMapValue(heatMap, residue(0), residue(3)));
        assertNull(corrMapValue(result, residue(0), residue(3)));
        assertNull(heatMapValue(heatMap, residue(3), residue(4)));
        assertEquals(Arrays.asList(0.4f, 0.4f), positiveList(result));
        assertTrue(negativeList(result).isEmpty());

        // Through the computation: such a residue's pairs are neither written nor loaded, and listed nowhere.
        CorrelationDataset computed = computeWriteAndLoad(Arrays.asList(7));
        Residue withoutAlphaCarbon = loaded.getResidues().get(7);
        for (Residue other : loaded.getResidues()) {
            assertNull(heatMapValue(computed, withoutAlphaCarbon, other));
        }
    }

    /**
     * The real computation, writer and loader: the loaded structure's lists and thresholds are the computed
     * structure's, and they are not those of every pair of the file.
     */
    @Test
    public void loadedThresholdsEqualComputedOnes() throws Exception {
        CorrelationDataset loadedHeatMap = computeWriteAndLoad(Arrays.asList(7));

        assertFalse(positiveList(result).isEmpty());
        assertFalse(negativeList(result).isEmpty());
        assertEquals(byValue(positiveList(result)), byValue(positiveList(loadedResult)));
        assertEquals(byValue(negativeList(result)), byValue(negativeList(loadedResult)));
        assertEquals(controller.getCorrelationThresholdPos(structure),
                controller.getCorrelationThresholdPos(loaded), 0f);
        assertEquals(controller.getCorrelationThresholdNeg(structure),
                controller.getCorrelationThresholdNeg(loaded), 0f);
        assertEquals(23 * 23, loadedHeatMap.getDataItems().size());   // the helix's 23 nodes
    }

    /**
     * A load leaves one chart result for the structure whatever the structures' ids, so the sticks' thresholds read
     * the loaded lists. The ids set the order in which the controller's cache holds chart results; when a load left
     * two for the structure, the thresholds read whichever came last.
     */
    @Test
    public void aLoadLeavesOneChartResultWhateverTheIds() throws Exception {
        StringBuilder wrong = new StringBuilder();
        for (int id = 19800; id < 19840; id += 5) {
            computeWriteAndLoad(Collections.<Integer>emptyList(), id);
            int chartResults = CorrelationPairsFixture.chartResults(loaded).size();
            float positive = controller.getCorrelationThresholdPos(loaded);
            float negative = controller.getCorrelationThresholdNeg(loaded);
            if (chartResults != 1 || positive != controller.getCorrelationThresholdPos(structure)
                    || negative != controller.getCorrelationThresholdNeg(structure)) {
                wrong.append(" [loaded id ").append(loaded.getId()).append(": ").append(chartResults)
                        .append(" chart results, thresholds ").append(positive).append(" / ").append(negative)
                        .append("]");
            }
        }
        assertEquals("", wrong.toString());
    }

    /** The helix of 24 residues computed and written, then loaded into a structure built the same way. */
    private CorrelationDataset computeWriteAndLoad(List<Integer> withoutAlphaCarbon) throws Exception {
        return computeWriteAndLoad(withoutAlphaCarbon, -1);
    }

    /** The same, the computed structure of the given id and the loaded one of the next (-1: the fixture's ids). */
    private CorrelationDataset computeWriteAndLoad(List<Integer> withoutAlphaCarbon, int id) throws Exception {
        structure = id < 0
                ? CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(24), withoutAlphaCarbon)
                : CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(24), withoutAlphaCarbon, id);
        made.add(structure);
        result = CorrelationPairsFixture.modes(structure);
        CorrelationDataset computed = CorrelationPairsFixture.compute(result);
        File file = new File(folder.getRoot(), "helix_corr.dat");
        CorrelationPairsFixture.write(structure, computed, file);

        loaded = id < 0
                ? CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(24), withoutAlphaCarbon)
                : CorrelationPairsFixture.structure(CorrelationPairsFixture.helix(24), withoutAlphaCarbon, id + 1);
        made.add(loaded);
        loadedResult = CorrelationPairsFixture.modes(loaded);
        return CorrelationPairsFixture.load(loaded, file, true);
    }
}
