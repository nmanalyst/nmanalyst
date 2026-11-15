package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NetworkNodes;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

/**
 * The loaders flag every carbon whose name holds "CA" as a C-alpha: a heme's CAA to CAD stand beside the chain's real
 * C-alphas in Structure.getCAlphaAtoms(). A calcium ion (HETATM, atom CA, residue CA, element Ca) is no carbon and is not
 * flagged. Three structures: 1z8o_A (HEM410), raw 4TPO (HEM501 and the free TRP505) and 1T3R with a calcium ion written
 * between its two chains' records and another after the last. The network and its modes are those of the same file
 * without these residues, and the gate estimator's displacement RMSD counts the node C-alphas only. Lines start with
 * "CAFLAG|".
 */
public class CAlphaFlagCallersTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    static String calcium(int serial, char chain, int number, Vector3f p) {
        return "HETATM" + String.format(Locale.ROOT, "%5d", serial) + " CA   " + " CA " + chain + String.format(Locale.ROOT, "%4d", number)
                + "    " + String.format(Locale.ROOT, "%8.3f%8.3f%8.3f", p.x, p.y, p.z) + "  1.00 20.00          CA";
    }

    static Vector3f xyz(String line) {
        return new Vector3f(Float.parseFloat(line.substring(30, 38).trim()), Float.parseFloat(line.substring(38, 46).trim()),
                Float.parseFloat(line.substring(46, 54).trim()));
    }

    /** 1T3R with a calcium ion (A 601) after chain A's TER and another (B 702) after the last record, 5 A from a chain end. */
    static File t3rWithCalcium() throws IOException {
        return NetworkFixture.edited(NetworkFixture.t3r(), "1t3r_calcium", lines -> {
            String lastA = null;
            String lastB = null;
            for (String l : lines) {
                if (l.startsWith("ATOM") && l.substring(12, 16).equals(" CA ")) {
                    if (l.charAt(21) == 'A') {
                        lastA = l;
                    } else {
                        lastB = l;
                    }
                }
            }
            Vector3f a = xyz(lastA);
            a.x += 5f;
            Vector3f b = xyz(lastB);
            b.x += 5f;
            List<String> out = new ArrayList<>();
            int lastRecord = 0;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith("ATOM") || lines.get(i).startsWith("HETATM")) {
                    lastRecord = i;
                }
            }
            for (int i = 0; i < lines.size(); i++) {
                String l = lines.get(i);
                out.add(l);
                if (l.startsWith("TER") && l.length() > 21 && l.charAt(21) == 'A') {
                    out.add(calcium(9001, 'A', 601, a));
                }
                if (i == lastRecord) {
                    out.add(calcium(9002, 'B', 702, b));
                }
            }
            return out;
        });
    }

    /** A copy without the records of the named residues (chain, number). */
    static File without(File from, String name, char chain, int... numbers) throws IOException {
        List<Integer> drop = Arrays.stream(numbers).boxed().collect(Collectors.toList());
        return NetworkFixture.edited(from, name, lines -> lines.stream().filter(l -> !((l.startsWith("ATOM") || l.startsWith("HETATM"))
                && l.charAt(21) == chain && drop.contains(NetworkFixture.sequenceNumber(l)))).collect(Collectors.toList()));
    }

    static String describe(Structure s) {
        List<String> chains = NetworkFixture.chosenChains(s);
        List<Atom> flagged = s.getCAlphaAtoms();
        List<String> extra = flagged.stream().filter(a -> !NetworkNodes.isNodeCa(a, chains))
                .map(a -> a.getResidue().getChain().getIdentifier() + ":" + a.getResidue().getIdentifier() + a.getResidue().getSequenceNumber() + "." + a.getName())
                .collect(Collectors.toList());
        List<String> ions = new ArrayList<>();
        for (Residue r : s.getResidues()) {
            if ("CA".equals(r.getIdentifier())) {
                for (Atom a : r.getAtoms()) {
                    ions.add(r.getChain().getIdentifier() + ":CA" + r.getSequenceNumber() + "." + a.getName() + " carbon " + a.isCarbon()
                            + " flagged " + a.isAlphaCarbon());
                }
            }
        }
        return s.getName() + ": flagged " + flagged.size() + ", nodes " + NetworkFixture.nodes(s).size() + ", flagged and no node " + extra
                + ", calcium " + ions;
    }

    /** The network of the file and of its copy without the extra residues: the same nodes, eigenvalues and mode 7. */
    static void sameNetwork(File with, String a, File plain, String b, int ions) throws Exception {
        Structure s = NetworkFixture.open(with, a);
        Structure t = NetworkFixture.open(plain, b);
        try {
            NMAResult rs = NetworkFixture.modes(s);
            NMAResult rt = NetworkFixture.modes(t);
            System.out.println("CAFLAG|" + describe(s));
            System.out.println("CAFLAG|" + describe(t));
            long calcium = s.getResidues().stream().filter(r -> "CA".equals(r.getIdentifier())).count();
            assertEquals(a + ": calcium residues", ions, calcium);
            for (Residue r : s.getResidues()) {
                if ("CA".equals(r.getIdentifier())) {
                    for (Atom x : r.getAtoms()) {
                        assertFalse(a + ": a calcium is no carbon", x.isCarbon());
                        assertFalse(a + ": a calcium is not flagged", x.isAlphaCarbon());
                    }
                }
            }
            assertEquals(a + ": the same nodes", NetworkFixture.ids(NetworkFixture.nodeResidues(t)), NetworkFixture.ids(NetworkFixture.nodeResidues(s)));
            List<Double> es = rs.getNMAs().getEigenvalues().subList(0, 20);
            List<Double> et = rt.getNMAs().getEigenvalues().subList(0, 20);
            System.out.println("CAFLAG|" + a + ": eigenvalues 7 to 9 " + es.subList(6, 9) + "; " + b + ": " + et.subList(6, 9));
            assertEquals(a + ": the same eigenvalues", et, es);
            List<Vector3f> ms = NetworkFixture.mode(rs, 7).getModeArrayList();
            List<Vector3f> mt = NetworkFixture.mode(rt, 7).getModeArrayList();
            assertEquals(a + ": the same mode 7", mt, ms);
        } finally {
            NetworkFixture.close(s);
            NetworkFixture.close(t);
        }
    }

    @Test
    public void z8oHasTheNetworkOfItsCopyWithoutTheHeme() throws Exception {
        sameNetwork(NetworkFixture.z8o(), "caflag_1z8o", without(NetworkFixture.z8o(), "1z8o_noheme", 'A', 410), "caflag_1z8o_plain", 0);
    }

    @Test
    public void raw4tpoHasTheNetworkOfItsCopyWithoutTheHemeAndTheTryptophan() throws Exception {
        sameNetwork(NetworkFixture.raw4tpo(), "caflag_4tpo", without(NetworkFixture.raw4tpo(), "4tpo_noflag", 'A', 501, 505),
                "caflag_4tpo_plain", 0);
    }

    @Test
    public void t3rHasTheNetworkOfItsCopyWithoutTheCalcium() throws Exception {
        sameNetwork(t3rWithCalcium(), "caflag_1t3r_ca", NetworkFixture.t3r(), "caflag_1t3r_plain", 2);
    }

    static double rmsdCA(Map<Atom, Vector3f> mid, Map<Atom, Vector3f> frame) throws Exception {
        Method m = cz.caver.nma.batch.AllAtomGateEstimator.class.getDeclaredMethod("rmsdCA", Map.class, Map.class);
        m.setAccessible(true);
        return (Double) m.invoke(null, mid, frame);
    }

    /** The gate estimator's displacement RMSD between two trajectory frames, against the RMSD over the node C-alphas. */
    static List<String> gateRmsd(File pdb, String name) throws Exception {
        Structure s = NetworkFixture.open(pdb, name);
        List<String> faults = new ArrayList<>();
        try {
            NMAResult r = NetworkFixture.modes(s);
            List<String> chains = NetworkFixture.chosenChains(s);
            List<NMA> seven = SideChainWindowRuleTest.modes(r, 7);
            Map<Atom, Vector3f> mid = SideChainWindowRuleTest.r1(s, seven, Arrays.asList(0f));
            for (float amplitude : new float[]{(float) (5 / Math.sqrt(6)), 12.5f}) {
                Map<Atom, Vector3f> frame = SideChainWindowRuleTest.r1(s, seven, Arrays.asList(amplitude));
                double sum = 0;
                int n = 0;
                int flagged = 0;
                for (Map.Entry<Atom, Vector3f> e : frame.entrySet()) {
                    Vector3f there = mid.get(e.getKey());
                    if (there == null) {
                        continue;
                    }
                    if (e.getKey().isAlphaCarbon()) {
                        flagged++;
                    }
                    if (NetworkNodes.isNodeCa(e.getKey(), chains)) {
                        // the estimator's own arithmetic: float differences, summed in double
                        double dx = e.getValue().x - there.x;
                        double dy = e.getValue().y - there.y;
                        double dz = e.getValue().z - there.z;
                        sum += dx * dx + dy * dy + dz * dz;
                        n++;
                    }
                }
                double nodes = Math.sqrt(sum / n);
                double app = rmsdCA(mid, frame);
                String line = String.format(Locale.ROOT, "%s at %.4f: the estimator's RMSD %.6f A over the frame's %d flagged atoms; over its %d node"
                        + " C-alphas %.6f A", name, amplitude, app, flagged, n, nodes);
                System.out.println("CAFLAG|" + line);
                if (app != nodes) {
                    faults.add(line);
                }
            }
        } finally {
            NetworkFixture.close(s);
        }
        return faults;
    }

    /**
     * Modes computed for one chain of two (1T3R, chain A): the gate estimator's RMSD (through estimate, as the batch
     * calls it) counts the computed chain's node C-alphas, not chain B's, which a frame holds where they are.
     */
    @Test
    public void theGateRmsdCountsTheComputedChainsOnly() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "caflag_1t3r_a", "A");
        try {
            NMAResult r = NetworkFixture.modes(s);
            List<String> chains = NetworkFixture.chosenChains(s);
            List<NMA> seven = SideChainWindowRuleTest.modes(r, 7);
            Map<Atom, Vector3f> mid = SideChainWindowRuleTest.r1(s, seven, Arrays.asList(0f));
            Map<Atom, Vector3f> frame = SideChainWindowRuleTest.r1(s, seven, Arrays.asList(12.5f));
            List<javax.vecmath.Vector4f> spheres = new ArrayList<>();
            for (Atom a : s.getCAlphaAtoms().subList(0, 5)) {
                Vector3f p = a.getPosition(0);
                spheres.add(new javax.vecmath.Vector4f(p.x + 4f, p.y, p.z, 1.5f));
            }
            com.caversoft.tunnel.model.Tunnel tunnel = NetworkFixture.tunnel(s, "caflag_t", spheres);
            Map<Integer, Map<Atom, Vector3f>> frames = new java.util.LinkedHashMap<>();
            frames.put(1, mid);
            frames.put(2, frame);
            Map<Integer, Double> coeffs = new java.util.LinkedHashMap<>();
            coeffs.put(1, 0.0);
            coeffs.put(2, 12.5);
            List<cz.caver.nma.batch.AllAtomGateEstimator.FrameValue> values = new ArrayList<>();
            cz.caver.nma.batch.AllAtomGateEstimator.estimate(NetworkFixture.nma, tunnel,
                    cz.caver.nma.batch.AllAtomGateEstimator.buildAllAtomReference(s, 0, NetworkFixture.nma), frames, coeffs, 0, 1.0,
                    new java.util.HashSet<Residue>(), values);
            double sum = 0;
            int n = 0;
            int inB = 0;
            for (Map.Entry<Atom, Vector3f> e : frame.entrySet()) {
                Vector3f there = mid.get(e.getKey());
                if (there == null) {
                    continue;
                }
                if (NetworkNodes.isPolymerCa(e.getKey()) && !chains.contains(e.getKey().getResidue().getChain().getIdentifier())) {
                    inB++;
                }
                if (NetworkNodes.isNodeCa(e.getKey(), chains)) {
                    double dx = e.getValue().x - there.x;
                    double dy = e.getValue().y - there.y;
                    double dz = e.getValue().z - there.z;
                    sum += dx * dx + dy * dy + dz * dz;
                    n++;
                }
            }
            double nodes = Math.sqrt(sum / n);
            Double app = null;
            for (cz.caver.nma.batch.AllAtomGateEstimator.FrameValue v : values) {
                if (v.frameIndex == 2) {
                    app = v.rmsdCA;
                }
            }
            System.out.println(String.format(Locale.ROOT, "CAFLAG|1T3R, modes of chain %s: the estimator's RMSD at 12.5 %s A; over the"
                    + " computed chain's %d node C-alphas %.6f A; the frame's C-alphas of the other chain %d", chains, app, n, nodes, inB));
            assertNotNull("the estimator measured the frame", app);
            assertEquals("the estimator's RMSD counts the computed chain's node C-alphas", nodes, app, 0.0);
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void theGateRmsdCountsTheNodeCalphasOnly() throws Exception {
        List<String> faults = new ArrayList<>();
        faults.addAll(gateRmsd(NetworkFixture.z8o(), "caflag_rmsd_1z8o"));
        faults.addAll(gateRmsd(NetworkFixture.raw4tpo(), "caflag_rmsd_4tpo"));
        File t3r = t3rWithCalcium();
        assertNotNull(t3r);
        faults.addAll(gateRmsd(t3r, "caflag_rmsd_1t3r_ca"));
        assertEquals(new ArrayList<String>(), faults);
    }
}
