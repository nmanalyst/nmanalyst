package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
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

/**
 * Suggest's second tier (computeKabschSCRebuild) as Suggest calls it: with the C-alpha atoms of the tunnel's lining
 * residues only. Every window C-alpha is moved by the mode, lining or not, so the lining residues are placed as the
 * SNMV/CNMV path (localCompSnapshotRebuildSC) places them; and a residue the reader merged from two insertion codes has
 * its second CA placed, as the other paths place it. At the paper's working amplitude (2.0412) and at 12.5. Lines start
 * with "SUGGESTWIN|".
 */
public class SuggestWindowPlacesTest {

    private static Structure outp;
    private static NMAResult outpModes;
    private static Structure ins;
    private static NMAResult insModes;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        outp = NetworkFixture.open(NetworkFixture.outp(), "outp_suggest");
        outpModes = NetworkFixture.modes(outp);
        ins = NetworkFixture.open(NetworkFixture.outpWithInsertionCode(), "outp_ins_suggest");
        insModes = NetworkFixture.modes(ins);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.close(outp);
        NetworkFixture.close(ins);
        NetworkFixture.uninstall();
    }

    /** Suggest's second tier with the lining C-alpha atoms given, as Suggest gives them. */
    @SuppressWarnings("unchecked")
    static Map<Atom, Vector3f> r3(Structure s, NMA mode, List<Float> c, List<Atom> lining) throws Exception {
        List<Atom> all = s.getCAlphaAtoms();
        Map<Atom, Integer> index = new HashMap<>();
        for (int i = 0; i < all.size(); i++) {
            index.put(all.get(i), i);
        }
        Method m = NMAController.class.getDeclaredMethod("computeKabschSCRebuild", NMA.class, List.class, List.class, Map.class,
                ModeTrajectory.class, int.class, List.class);
        m.setAccessible(true);
        try {
            return (Map<Atom, Vector3f>) m.invoke(NetworkFixture.nma, mode, lining, all, index, SideChainWindowRuleTest.trajectory(s), 0, c);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }

    /** The lining: every third node C-alpha, so most lining residues have neighbours that do not line. */
    static List<Atom> lining(Structure s) {
        List<Atom> nodes = SideChainWindowRuleTest.ca(s);
        List<Atom> out = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i += 3) {
            out.add(nodes.get(i));
        }
        return out;
    }

    /** The atoms of the given residues that the second map places differently from the first, or leaves out. */
    static List<String> faults(String tag, Map<Atom, Vector3f> snmv, Map<Atom, Vector3f> suggest, List<Residue> residues) {
        List<String> out = new ArrayList<>();
        double worst = 0;
        int missing = 0;
        for (Map.Entry<Atom, Vector3f> e : snmv.entrySet()) {
            if (!residues.contains(e.getKey().getResidue())) {
                continue;
            }
            Vector3f q = suggest.get(e.getKey());
            if (q == null) {
                missing++;
                out.add(tag + " " + SideChainWindowRuleTest.key(e.getKey()) + ": left out");
                continue;
            }
            if (!SideChainWindowRuleTest.same(e.getValue(), q)) {
                worst = Math.max(worst, AlternateLocationsRuleTest.distance(e.getValue(), q));
            }
        }
        System.out.println(String.format(Locale.ROOT, "SUGGESTWIN|%s: largest difference from the SNMV/CNMV path %.4f A, left out %d",
                tag, worst, missing));
        if (worst > 0) {
            out.add(String.format(Locale.ROOT, "%s: placed up to %.4f A from the SNMV/CNMV path", tag, worst));
        }
        return out.size() > 12 ? new ArrayList<>(out.subList(0, 12)) : out;
    }

    void liningOnly(float amplitude) throws Exception {
        List<Atom> lining = lining(outp);
        List<Residue> residues = new ArrayList<>();
        for (Atom a : lining) {
            residues.add(a.getResidue());
        }
        NMA mode = NetworkFixture.mode(outpModes, 11);
        List<NMA> one = Arrays.asList(mode);
        Map<Atom, Vector3f> snmv = SideChainWindowRuleTest.trajectory(outp).localCompSnapshotRebuildSC(lining, one, Arrays.asList(amplitude));
        Map<Atom, Vector3f> suggest = r3(outp, mode, Arrays.asList(amplitude), lining);
        List<String> f = faults(String.format(Locale.ROOT, "outp, mode 11 at %.4f, %d lining residues", amplitude, lining.size()),
                snmv, suggest, residues);
        assertEquals(new ArrayList<String>(), f);
    }

    @Test
    public void theLiningIsPlacedAsTheSnmvPathPlacesItAtTheWorkingAmplitude() throws Exception {
        liningOnly((float) (5 / Math.sqrt(6)));
    }

    @Test
    public void theLiningIsPlacedAsTheSnmvPathPlacesItAtTwelveAndAHalf() throws Exception {
        liningOnly(12.5f);
    }

    /**
     * Around a residue merged from two insertion codes, the three paths take the same window: the merged residue's second
     * CA is no node and enters no window (the trajectory's node list never held it); every atom of every residue alike.
     */
    @Test
    public void thePathsAgreeAroundAMergedResidue() throws Exception {
        List<Atom> nodes = SideChainWindowRuleTest.ca(ins);
        List<String> f = new ArrayList<>();
        for (float amplitude : new float[]{(float) (5 / Math.sqrt(6)), 12.5f}) {
            List<NMA> seven = SideChainWindowRuleTest.modes(insModes, 7);
            Map<Atom, Vector3f> a1 = SideChainWindowRuleTest.r1(ins, seven, Arrays.asList(amplitude));
            Map<Atom, Vector3f> a2 = SideChainWindowRuleTest.trajectory(ins).localCompSnapshotRebuildSC(nodes, seven, Arrays.asList(amplitude));
            Map<Atom, Vector3f> a3 = r3(ins, seven.get(0), Arrays.asList(amplitude), nodes);
            Map<String, Double> d12 = SideChainWindowRuleTest.differ(a1, a2);
            Map<String, Double> d32 = SideChainWindowRuleTest.differ(a3, a2);
            String line = String.format(Locale.ROOT, "outp with 99A merged into ARG 99, mode 7 at %.4f: trajectory against SNMV/CNMV %s;"
                    + " Suggest tier 2 against SNMV/CNMV %s", amplitude, SideChainWindowRuleTest.show(d12), SideChainWindowRuleTest.show(d32));
            System.out.println("SUGGESTWIN|" + line);
            if (!d12.isEmpty() || !d32.isEmpty()) {
                f.add(line);
            }
        }
        assertEquals(new ArrayList<String>(), f);
    }

    @Test
    public void aMergedResiduesSecondCaIsPlaced() throws Exception {
        List<Atom> nodes = SideChainWindowRuleTest.ca(ins);
        Residue merged = null;
        for (Atom a : nodes) {
            if (a.getResidue().getAllAtoms().stream().filter(x -> "CA".equals(x.getName())).count() > 1) {
                merged = a.getResidue();
            }
        }
        System.out.println("SUGGESTWIN|merged residue " + (merged == null ? "none" : AlternateLocationsRuleTest.name(merged)));
        List<String> f = new ArrayList<>();
        for (float amplitude : new float[]{(float) (5 / Math.sqrt(6)), 12.5f}) {
            NMA mode = NetworkFixture.mode(insModes, 7);
            Map<Atom, Vector3f> snmv = SideChainWindowRuleTest.trajectory(ins).localCompSnapshotRebuildSC(nodes, Arrays.asList(mode),
                    Arrays.asList(amplitude));
            Map<Atom, Vector3f> suggest = r3(ins, mode, Arrays.asList(amplitude), nodes);
            f.addAll(faults(String.format(Locale.ROOT, "outp with 99A merged into ARG 99, mode 7 at %.4f", amplitude), snmv, suggest,
                    Arrays.asList(merged)));
        }
        assertEquals(new ArrayList<String>(), f);
    }
}
