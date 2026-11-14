package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NetworkNodes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Free residues in a chain's side-chain windows. A chain's window holds the C-alpha atoms of that chain's own polymer
 * residues only; a free residue (a ligand, every atom HETATM, no peptide bond) never enters it. The loaders flag every
 * atom whose name holds "CA" as a C-alpha, so a heme's CAA to CAD stand in the structure's C-alpha list beside the chain's
 * last residues: raw 4TPO's chain A holds HEM501 and the free tryptophan TRP505, 1z8o_A's chain A holds HEM410. In every
 * side-chain path (the trajectory's rebuildSCKabsch, the SNMV's and CNMV's localCompSnapshotRebuildSC, Suggest's second
 * tier computeKabschSCRebuild) the atoms of the chain's last two residues do not depend on where its free residues are.
 * At the paper's working amplitude (2.0412) and at 12.5. Lines start with "FREERES|".
 */
public class FreeResidueWindowTest {

    private static Structure raw;
    private static NMAResult rawModes;
    private static Structure z8o;
    private static NMAResult z8oModes;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        raw = NetworkFixture.open(NetworkFixture.raw4tpo(), "4tpo_free");
        rawModes = NetworkFixture.modes(raw);
        z8o = NetworkFixture.open(NetworkFixture.z8o(), "1z8o_free");
        z8oModes = NetworkFixture.modes(z8o);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.close(raw);
        NetworkFixture.close(z8o);
        NetworkFixture.uninstall();
    }

    static Residue residue(Structure s, String chain, String name, int number) {
        for (Chain c : s.getChains()) {
            if (!chain.equals(c.getIdentifier())) {
                continue;
            }
            for (Residue r : c.getResidues()) {
                if (name.equals(r.getIdentifier()) && r.getSequenceNumber() == number) {
                    return r;
                }
            }
        }
        return null;
    }

    static Atom ca(Residue r) {
        for (Atom a : r.getAtoms()) {
            if ("CA".equals(a.getName()) && a.isCarbon()) {
                return a;
            }
        }
        return null;
    }

    /** The chosen chains' free residues that hold an atom the loader flagged as a C-alpha. */
    static List<Residue> free(Structure s) {
        List<Residue> out = new ArrayList<>();
        for (Chain c : SideChainWindowRuleTest.chains(s)) {
            for (Residue r : c.getResidues()) {
                if (r.getAllAtoms().stream().allMatch(Atom::isHetero) && r.getAllAtoms().stream().anyMatch(Atom::isAlphaCarbon)
                        && !r.isSolvent()) {
                    out.add(r);
                }
            }
        }
        return out;
    }

    /** The residues of the chain's last two node C-alpha atoms. */
    static List<Residue> lastTwo(Structure s) {
        List<Atom> nodes = SideChainWindowRuleTest.ca(s);
        return Arrays.asList(nodes.get(nodes.size() - 2).getResidue(), nodes.get(nodes.size() - 1).getResidue());
    }

    static final String[] PATHS = {"trajectory, mode 7", "SNMV/CNMV, mode 7", "Suggest tier 2, mode 7",
        "trajectory, modes 7 to 12", "SNMV/CNMV, modes 7 to 12"};

    /** The three paths' frames: mode 7 (all three) and modes 7 to 12 (the trajectory's and the SNMV/CNMV's). */
    static List<Map<Atom, Vector3f>> frames(Structure s, NMAResult modes, float amplitude, List<String> faults) throws Exception {
        List<NMA> seven = SideChainWindowRuleTest.modes(modes, 7);
        List<NMA> six = SideChainWindowRuleTest.modes(modes, 7, 8, 9, 10, 11, 12);
        return Arrays.asList(
                SideChainWindowRuleTest.r1(s, seven, Arrays.asList(amplitude)),
                SideChainWindowRuleTest.r2(s, seven, Arrays.asList(amplitude)),
                SideChainWindowRuleTest.r3(s, seven.get(0), Arrays.asList(amplitude), faults),
                SideChainWindowRuleTest.r1(s, six, SideChainWindowRuleTest.coefficients(6, amplitude)),
                SideChainWindowRuleTest.r2(s, six, SideChainWindowRuleTest.coefficients(6, amplitude)));
    }

    /** raw 4TPO's TRP505: no node, and where each path puts its own atoms (recorded). */
    @Test
    public void theFreeTryptophanIsNoNodeAndItsAtomsStay() throws Exception {
        Residue trp = residue(raw, "A", "TRP", 505);
        assertNotNull("raw 4TPO's A:TRP505", trp);
        Atom trpCa = ca(trp);
        assertNotNull("TRP505's CA", trpCa);
        boolean node = NetworkNodes.isNodeCa(trpCa, NetworkFixture.chosenChains(raw));
        System.out.println("FREERES|raw 4TPO A:TRP505: " + trp.getAllAtoms().size() + " atoms, all HETATM "
                + trp.getAllAtoms().stream().allMatch(Atom::isHetero) + "; its CA a node " + node + "; in the structure's C-alpha list "
                + raw.getCAlphaAtoms().contains(trpCa) + "; in the trajectory's node list " + SideChainWindowRuleTest.ca(raw).contains(trpCa));
        List<String> faults = new ArrayList<>();
        for (float amplitude : new float[]{(float) (5 / Math.sqrt(6)), 12.5f}) {
            List<Map<Atom, Vector3f>> f = frames(raw, rawModes, amplitude, faults);
            for (int p = 0; p < f.size(); p++) {
                int placed = 0;
                double moved = 0;
                for (Atom a : trp.getAllAtoms()) {
                    Vector3f q = f.get(p).get(a);
                    if (q != null) {
                        placed++;
                        moved = Math.max(moved, AlternateLocationsRuleTest.distance(q, a.getPosition(0)));
                    }
                }
                System.out.println(String.format(Locale.ROOT, "FREERES|at %.4f, %s: TRP505 atoms placed %d of %d, largest move %.3e A",
                        amplitude, PATHS[p], placed, trp.getAllAtoms().size(), moved));
                if (moved > 0) {
                    faults.add(PATHS[p] + " moves TRP505's atoms");
                }
            }
        }
        assertFalse("TRP505's CA is no node: no mode moves it", node);
        assertEquals(new ArrayList<String>(), faults);
    }

    /** Where the chain's last two residues' atoms go, in each path, with its free residues where they are and moved. */
    void independent(Structure s, NMAResult modes, float amplitude) throws Exception {
        List<Residue> freeResidues = free(s);
        List<Residue> ends = lastTwo(s);
        List<String> freeNames = new ArrayList<>();
        for (Residue r : freeResidues) {
            freeNames.add(AlternateLocationsRuleTest.name(r));
        }
        assertTrue(s.getName() + " holds a free residue with a flagged C-alpha", !freeResidues.isEmpty());
        List<String> faults = new ArrayList<>();
        List<Map<Atom, Vector3f>> before = frames(s, modes, amplitude, faults);
        Map<Atom, Vector3f> kept = new HashMap<>();
        List<Map<Atom, Vector3f>> after;
        try {
            for (Residue r : freeResidues) {
                for (Atom a : r.getAllAtoms()) {
                    Vector3f p = a.getPosition(0);
                    kept.put(a, new Vector3f(p));
                    Vector3f moved = new Vector3f(p);
                    moved.add(new Vector3f(3f, 3f, 3f));
                    a.setPosition(0, moved);
                }
            }
            after = frames(s, modes, amplitude, faults);
        } finally {
            for (Map.Entry<Atom, Vector3f> e : kept.entrySet()) {
                e.getKey().setPosition(0, e.getValue());
            }
        }
        for (int p = 0; p < before.size(); p++) {
            double worst = 0;
            int compared = 0;
            for (Residue r : ends) {
                for (Atom a : r.getAllAtoms()) {
                    Vector3f x = before.get(p).get(a);
                    Vector3f y = after.get(p).get(a);
                    if (x == null || y == null) {
                        continue;
                    }
                    compared++;
                    if (!SideChainWindowRuleTest.same(x, y)) {
                        worst = Math.max(worst, AlternateLocationsRuleTest.distance(x, y));
                    }
                }
            }
            String line = String.format(Locale.ROOT, "%s at %.4f, %s: %d atoms of %s and %s, largest change when %s move %.4f A",
                    s.getName(), amplitude, PATHS[p], compared, AlternateLocationsRuleTest.name(ends.get(0)),
                    AlternateLocationsRuleTest.name(ends.get(1)), freeNames, worst);
            System.out.println("FREERES|" + line);
            if (compared == 0) {
                faults.add(line + " (none placed)");
            } else if (worst > 0) {
                faults.add(line);
            }
        }
        for (String f : faults) {
            System.out.println("FREERES|fault|" + f);
        }
        assertEquals(new ArrayList<String>(), faults);
    }

    @Test
    public void raw4tpoChainEndsDoNotFollowItsFreeResiduesAtTheWorkingAmplitude() throws Exception {
        independent(raw, rawModes, (float) (5 / Math.sqrt(6)));
    }

    @Test
    public void raw4tpoChainEndsDoNotFollowItsFreeResiduesAtTwelveAndAHalf() throws Exception {
        independent(raw, rawModes, 12.5f);
    }

    @Test
    public void z8oChainEndsDoNotFollowItsHemeAtTheWorkingAmplitude() throws Exception {
        independent(z8o, z8oModes, (float) (5 / Math.sqrt(6)));
    }

    @Test
    public void z8oChainEndsDoNotFollowItsHemeAtTwelveAndAHalf() throws Exception {
        independent(z8o, z8oModes, 12.5f);
    }
}
