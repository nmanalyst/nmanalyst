package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The node rule: a residue is a node of the network when it is in the chosen chains, its name is an amino acid in the
 * residue table, it has a carbon named exactly CA in its preferred alternate location, and it belongs to the polymer (an
 * atom from an ATOM record, or a peptide bond, C to N under 1.8 A, to the residue before or after it). The order is the
 * atoms' order. Every list here was read from today's code (round BZ apply 97, stage 0) unless its test says it changes.
 */
public class NodeRuleListsTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    /** chain:number name, in the list's order. */
    private static String listOf(Structure s) {
        return NetworkFixture.nodes(s).stream().map(a -> a.getChain().getIdentifier() + ":" + a.getResidue().getSequenceNumber()
                + a.getResidue().getIdentifier() + "/" + a.getId()).collect(Collectors.joining("\n"));
    }

    private static void assertList(File pdb, String name, int count, String sha256, String... chains) throws Exception {
        Structure s = NetworkFixture.open(pdb, name, chains);
        try {
            assertEquals(name + " nodes", count, NetworkFixture.nodes(s).size());
            assertEquals(name + " list, in the atoms' order", sha256, NetworkFixture.sha256(listOf(s)));
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void outpKeepsItsList() throws Exception {
        assertList(NetworkFixture.outp(), "outp", 407, "0fa6abcb80a199c85ce1bc0d4456ab03844995e96d764604be852779ece98dc1");
    }

    @Test
    public void z8oKeepsItsList() throws Exception {
        assertList(NetworkFixture.z8o(), "1Z8O", 402, "dd9dffc53f9e3f26309c4bf844fda871b8dbaeb2be5949f15ca3d7f416dad0bd");
    }

    @Test
    public void cqwKeepsItsList() throws Exception {
        assertList(NetworkFixture.cqw(), "1cqw", 295, "00b9e8b9c58c04d03075d9cdc3fddc05795bb104392183026ec103ed98806be2");
    }

    @Test
    public void t3rKeepsItsListInBothChainsAndItsAlternateLocations() throws Exception {
        assertList(NetworkFixture.t3r(), "1t3r", 198, "6faa02bfa28763b8b74033306677d45b09a6ef418e83065a7d52a2f8e59399c9");
    }

    @Test
    public void bl8KeepsItsListInAllFourChains() throws Exception {
        assertList(NetworkFixture.bl8(), "1BL8", 388, "40022dc67d27dcb2005607d0d8052e1e816f73377d7b8a41fb8ac7aaa4920938");
    }

    @Test
    public void cqzKeepsItsListAcrossItsChainBreaks() throws Exception {
        assertList(NetworkFixture.cqz(), "1cqz", 1028, "84541c68f2be35c050ae619af7c6c098a268a8b9839e6186a1f3e215ce3d0dde");
    }

    /** N and C are not asked for: a CA-only model keeps its network, and each conformer here has no other atom. */
    @Test
    public void caOnlyConformersKeepTheirNodes() throws Exception {
        for (String name : Arrays.asList("recomputed_headline_step08_ca", "recomputed_headline_step09_ca",
                "recomputed_m33_step09_ca", "recomputed_m33_step10_ca")) {
            Structure s = NetworkFixture.open(NetworkFixture.conformer(name), name);
            try {
                assertEquals(name, 407, NetworkFixture.nodes(s).size());
                assertEquals(name, 407, NetworkFixture.nodeResidues(s).size());
            } finally {
                NetworkFixture.close(s);
            }
        }
    }

    @Test
    public void fullConformerKeepsItsNodes() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.conformer("conformer_headline_duse"), "conformer");
        try {
            assertEquals(407, NetworkFixture.nodes(s).size());
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** HIS A 0 has no CA; TRP A 505 is a free amino acid, HETATM records, bonded to nothing. Neither is a node. */
    @Test
    public void raw4tpoHas398NodesWithoutHis0OrTrp505() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "4tpo_raw", "A");
        try {
            List<Residue> residues = NetworkFixture.nodeResidues(s);
            List<String> ids = NetworkFixture.ids(residues);
            assertFalse("HIS A 0 has no CA", ids.contains("A:HIS0"));
            assertFalse("TRP A 505 is free: HETATM and no peptide bond", ids.contains("A:TRP505"));
            assertEquals(398, residues.size());
            assertEquals(398, NetworkFixture.nodes(s).size());
            assertEquals("A:" + residues.get(0).getIdentifier() + "1", ids.get(0));
            assertEquals("A:" + residues.get(397).getIdentifier() + "406", ids.get(397));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A modified residue is out, as CAVER Analyst treats it, and its neighbours stay. */
    @Test
    public void theMseCopyHas406NodesWithoutTheMse() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outpWithMse(), "outp_mse");
        try {
            List<String> ids = NetworkFixture.ids(NetworkFixture.nodeResidues(s));
            assertEquals(406, NetworkFixture.nodes(s).size());
            assertFalse(ids.contains("A:MSE88"));
            assertTrue(ids.stream().anyMatch(i -> i.endsWith("87")));
            assertTrue(ids.stream().anyMatch(i -> i.endsWith("89")));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The reader merges 99A into 99: one Residue, two CA atoms, and one node on the CA getAlphaCarbon answers. */
    @Test
    public void theInsertionCopyHas406NodesOnThePreferredFirstCa() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outpWithInsertionCode(), "outp_ins");
        try {
            List<Atom> nodes = NetworkFixture.nodes(s);
            assertEquals("the merged residue is one node", 406, nodes.size());
            Residue merged = s.getChain("A").getResidue("99");
            long cas = merged.getAtoms().stream().filter(a -> a.getName().equals("CA")).count();
            assertEquals("the reader keeps both CA atoms on one residue", 2, cas);
            assertEquals(1, nodes.stream().filter(a -> a.getResidue() == merged).count());
            assertTrue("the node is the CA getAlphaCarbon answers", nodes.contains(merged.getAlphaCarbon()));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** The name test: HEM's CAA and CAB are named with a CA and are carbons, and no such atom is a node. */
    @Test
    public void aHemeIsNotANodeThoughItsCarbonsHoldCaInTheirNames() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.z8o(), "1Z8O");
        try {
            assertFalse(NetworkFixture.nodes(s).stream().anyMatch(a -> !a.getName().equals("CA")));
            assertFalse(NetworkFixture.ids(NetworkFixture.nodeResidues(s)).stream().anyMatch(i -> i.contains("HEM")));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A chain not chosen holds no node. */
    @Test
    public void onlyTheChosenChainsHoldNodes() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.bl8(), "1BL8_c", "C");
        try {
            List<Atom> nodes = NetworkFixture.nodes(s);
            assertEquals(97, nodes.size());
            assertTrue(new ArrayList<>(nodes).stream().allMatch(a -> a.getChain().getIdentifier().equals("C")));
        } finally {
            NetworkFixture.close(s);
        }
    }
}
