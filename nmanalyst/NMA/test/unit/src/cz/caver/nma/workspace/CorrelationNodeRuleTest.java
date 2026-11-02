package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.gui.correlation.CorrelationDataItem;
import cz.caver.nma.gui.correlation.CorrelationDataset;
import cz.caver.nma.gui.correlation.CorrelationDatasetValidator;
import cz.caver.nma.model.NMAResult;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Correlations follow the nodes: every value on its own residue pair. Raw 4TPO and 4TPO without HIS A 0 have the same CA
 * atoms and so the same modes: their correlations must agree on every pair, by residue. The validator still does the job
 * it was built for on 20 November 2025, on 1T3R: a dataset of other chains than asked for fails.
 */
public class CorrelationNodeRuleTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static Map<String, Float> byPair(CorrelationDataset d) {
        Map<String, Float> m = new HashMap<>();
        for (CorrelationDataItem item : d.getDataItems()) {
            m.put(NetworkFixture.id(item.getRowResidue().getResidue()) + "|" + NetworkFixture.id(item.getColumnResidue().getResidue()), item.getCorrelation());
        }
        return m;
    }

    private static Map<String, Float> computedWithoutHis0() throws Exception {
        Structure control = NetworkFixture.open(NetworkFixture.raw4tpoWithoutHis0(), "4tpo_nohis", "A");
        try {
            NMAResult result = NetworkFixture.modes(control);
            return byPair(NetworkFixture.correlations(result, NetworkFixture.chosenChains(control)));
        } finally {
            NetworkFixture.close(control);
        }
    }

    /** Every value of the dataset on its own residue pair, by residue, against the same CA atoms without HIS A 0. */
    @Test
    public void raw4tpoEachValueIsOnItsOwnResiduePair() throws Exception {
        Map<String, Float> control = computedWithoutHis0();
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "4tpo_raw", "A");
        try {
            NMAResult result = NetworkFixture.modes(s);
            Map<String, Float> values = byPair(NetworkFixture.correlations(result, NetworkFixture.chosenChains(s)));
            int differ = 0;
            String first = null;
            for (Map.Entry<String, Float> e : control.entrySet()) {
                Float v = values.get(e.getKey());
                if (v == null || Float.compare(v, e.getValue()) != 0) {
                    differ++;
                    first = first == null ? e.getKey() + " " + v + " against " + e.getValue() : first;
                }
            }
            assertEquals("pairs not on their own residues, first " + first, 0, differ);
            assertEquals("pairs of residues that are not nodes", control.size(), values.size());
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The same CA atoms, the same matrix: the validator lets raw 4TPO's correlations through, and they are published and read back. */
    @Test
    public void raw4tpoIsPublishedAndItsSticksReadEachPair() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "4tpo_raw2", "A");
        try {
            NMAResult result = NetworkFixture.modes(s);
            List<String> chains = NetworkFixture.chosenChains(s);
            CorrelationDataset dataset = NetworkFixture.correlations(result, chains);
            try {
                NetworkFixture.nma.processComputationResult(dataset, s, chains);
            } catch (IllegalStateException refused) {
                fail("the validator refused raw 4TPO's correlations: " + counts(refused));
            }
            assertNotNull("the validator threw the computation away", NetworkFixture.nma.getActiveCorrelationChartResult(s));
            List<Residue> nodes = NetworkFixture.nodeResidues(s);
            Map<Residue, Map<Residue, Double>> sticks = NetworkFixture.nma.getCorrMapByStruct(s);
            assertEquals("the sticks' map holds the nodes", new HashSet<>(nodes), sticks.keySet());
            Map<String, Float> values = byPair(dataset);
            Residue a = s.getChain("A").getResidue("10");
            Residue b = s.getChain("A").getResidue("200");
            assertEquals(values.get(NetworkFixture.id(a) + "|" + NetworkFixture.id(b)), NetworkFixture.nma.getCorrelation(s, a, b), 1e-6);
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The validator's counts, from its message, whose first line is empty. */
    private static String counts(IllegalStateException refused) {
        return Arrays.stream(String.valueOf(refused.getMessage()).split("\n"))
                .map(String::trim).filter(l -> l.startsWith("Residues:") || l.startsWith("Chains:"))
                .collect(Collectors.joining("; "));
    }

    private static CorrelationDataset of(Structure s, String... chains) throws Exception {
        return NetworkFixture.correlations(NetworkFixture.modes(s), Arrays.asList(chains));
    }

    /** The case of 20 November 2025: A asked for, a dataset of A and B handed over. */
    @Test
    public void theValidatorStillFailsADatasetOfOtherChains() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "1t3r_val");
        try {
            CorrelationDataset both = of(s, "A", "B");
            assertEquals(198, both.getRowKeys().size());
            try {
                CorrelationDatasetValidator.validateDatasetMatchesChains(both, Collections.singletonList("A"), s);
                fail("198 residues passed for chain A's 99");
            } catch (IllegalStateException expected) {
                assertTrue(expected.getMessage(), expected.getMessage().contains("Chain Mismatch"));
            }
            CorrelationDatasetValidator.validateDatasetMatchesChains(both, Arrays.asList("A", "B"), s);
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** Too few residues for what was asked, unfiltered, still fails. */
    @Test
    public void theValidatorStillFailsTooFewResidues() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "1t3r_val2", "A");
        try {
            CorrelationDataset one = of(s, "A");
            assertEquals(99, one.getRowKeys().size());
            try {
                CorrelationDatasetValidator.validateDatasetMatchesChains(one, Arrays.asList("A", "B"), s);
                fail("99 residues passed for chains A and B");
            } catch (IllegalStateException expected) {
                assertTrue(expected.getMessage(), expected.getMessage().contains("Chain Mismatch"));
            }
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A filtered dataset shows fewer keys than its items: 25 and 26 November 2025's false alarm stays gone. */
    @Test
    public void theValidatorStillSkipsAFilteredDataset() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "1t3r_val3", "A");
        try {
            CorrelationDataset one = of(s, "A");
            CorrelationDataset filtered = new CorrelationDataset(new java.util.ArrayList<>(one.getDataItems()).subList(0, 100));
            assertTrue("the filter hid residues", filtered.getRowKeys().size() < 99);
            CorrelationDatasetValidator.validateDatasetMatchesChains(filtered, Collections.singletonList("A"), s, true);
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The validator's count is the nodes: HIS A 0 and TRP A 505 are not expected. */
    @Test
    public void theValidatorCountsNodesOnRaw4tpo() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "4tpo_val", "A");
        try {
            CorrelationDatasetValidator.validateDatasetMatchesChains(of(s, "A"), Collections.singletonList("A"), s);
        } catch (IllegalStateException refused) {
            fail("the validator expects other residues than the nodes: " + counts(refused));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** All four chains: 388 distinct keys, from the third chain on too (shared structure module: Residue). */
    @Test
    public void bl8AllChainsHas388DistinctKeys() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.bl8(), "1BL8_keys");
        try {
            Set<Integer> keys = NetworkFixture.nodeResidues(s).stream().map(Residue::resolveResidueSequenceChainNumber).collect(Collectors.toSet());
            assertEquals("distinct keys of the 388 nodes", 388, keys.size());
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The keys of chain A and of a two-chain structure stay as they are: what workspaces already hold. */
    @Test
    public void theKeysOfTwoChainsDoNotChange() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "1t3r_keys");
        try {
            List<Residue> nodes = NetworkFixture.nodeResidues(s);
            String keys = nodes.stream().map(r -> r.getChain().getIdentifier() + r.getSequenceNumber() + "=" + r.resolveResidueSequenceChainNumber()).collect(Collectors.joining(","));
            assertEquals("24e0e17caf096edabb9910a46d70741ce001ba50c941174e698246f8203a83f8", NetworkFixture.sha256(keys));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The matrix's rows and columns hold 388 keys, and no cell overwrites another. */
    @Test
    public void bl8AllChainsMatrixOverwritesNothing() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.bl8(), "1BL8_matrix");
        try {
            CorrelationDataset all = of(s, "A", "B", "C", "D");
            assertEquals(388, all.getRowKeys().size());
            assertEquals(388, all.getColumnKeys().size());
            assertEquals(388 * 388, byPair(all).size());
            CorrelationDatasetValidator.validateDatasetMatchesChains(all, Arrays.asList("A", "B", "C", "D"), s);
        } finally {
            NetworkFixture.close(s);
        }
    }
}
