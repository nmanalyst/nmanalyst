package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.NMAController;
import cz.caver.nma.model.ModeTrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * One rule for the side chains of a deformed frame in every path: each residue's atoms are placed by a fit over five
 * C-alpha atoms of its own chain, centred on it and shifted inward at the chain's two ends, never holding an atom of
 * another chain. The paths: the trajectory's and the export's (ModeTrajectory.rebuildSCKabsch), the SNMV's and the
 * CNMV's (localCompSnapshotRebuildSC) and Suggest's second tier (NMAController.computeKabschSCRebuild). On outp (one
 * chain) and 1BL8 (four chains): equal positions of every atom in the three paths, at 12.5, at 6.25, at the paper's
 * working amplitude and at coefficient zero; no window of another chain; at coefficient zero every atom within 1e-4 A of
 * its place. Lines start with "SCRULE|".
 */
public class SideChainWindowRuleTest {

    private static Structure outp;
    private static Structure bl8;
    private static NMAResult outpModes;
    private static NMAResult bl8Modes;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        outp = NetworkFixture.open(NetworkFixture.outp(), "outp_scrule");
        outpModes = NetworkFixture.modes(outp);
        bl8 = NetworkFixture.open(NetworkFixture.bl8(), "1bl8_scrule");
        bl8Modes = NetworkFixture.modes(bl8);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.close(outp);
        NetworkFixture.close(bl8);
        NetworkFixture.uninstall();
    }

    static List<Chain> chains(Structure s) {
        List<String> names = NetworkFixture.chosenChains(s);
        return s.getChains().stream().filter(c -> names.contains(c.getIdentifier())).collect(Collectors.toList());
    }

    static ModeTrajectory trajectory(Structure s) {
        s.getCAlphaAtoms();
        NetworkFixture.nma.getInitialPositionMapByStruct(s, 0);
        return new ModeTrajectory.Builder(s, null).chains(chains(s)).amplitude(5f).build();
    }

    static List<Atom> ca(Structure s) {
        return NetworkFixture.nma.getStructureCAlphaAtomsByChain(s, chains(s), NetworkFixture.nma.getStructureAllAtoms(s));
    }

    static List<NMA> modes(NMAResult r, int... numbers) {
        List<NMA> out = new ArrayList<>();
        for (int n : numbers) {
            out.add(NetworkFixture.mode(r, n));
        }
        out.sort(Comparator.comparingInt(NMA::getNumber));
        return out;
    }

    static List<Float> coefficients(int n, float c) {
        List<Float> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(i % 2 == 0 ? c : -c);
        }
        return out;
    }

    /** The trajectory's path. */
    static Map<Atom, Vector3f> r1(Structure s, List<NMA> m, List<Float> c) throws Exception {
        ModeTrajectory t = trajectory(s);
        List<Atom> ca = ca(s);
        return t.rebuildSCKabsch(t.computeSnapshot(ca, m, c), ca, ModeTrajectory.getTrajectoryNeighborSpan());
    }

    /** The SNMV's and CNMV's path. */
    static Map<Atom, Vector3f> r2(Structure s, List<NMA> m, List<Float> c) throws Exception {
        return trajectory(s).localCompSnapshotRebuildSC(ca(s), m, c);
    }

    /** Suggest's second tier, one mode; what it threw goes to the faults, and an empty map comes back. */
    static Map<Atom, Vector3f> r3(Structure s, NMA mode, List<Float> c, List<String> faults) throws Exception {
        try {
            return r3(s, mode, c);
        } catch (Exception e) {
            faults.add(s.getName() + ": Suggest tier 2 threw " + e);
            System.out.println("SCRULE|" + s.getName() + "|Suggest tier 2 threw " + e);
            return new HashMap<>();
        }
    }

    /** Suggest's second tier, one mode. */
    @SuppressWarnings("unchecked")
    static Map<Atom, Vector3f> r3(Structure s, NMA mode, List<Float> c) throws Exception {
        List<Atom> ca = ca(s);
        List<Atom> all = s.getCAlphaAtoms();
        Map<Atom, Integer> index = new HashMap<>();
        for (int i = 0; i < all.size(); i++) {
            index.put(all.get(i), i);
        }
        Method m = NMAController.class.getDeclaredMethod("computeKabschSCRebuild", NMA.class, List.class, List.class, Map.class,
                ModeTrajectory.class, int.class, List.class);
        m.setAccessible(true);
        try {
            return (Map<Atom, Vector3f>) m.invoke(NetworkFixture.nma, mode, ca, all, index, trajectory(s), 0, c);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }

    static String key(Atom a) {
        Residue r = a.getResidue();
        return r.getChain().getIdentifier() + ":" + r.getIdentifier() + r.getSequenceNumber() + ":" + a.getName()
                + (a.getAlternateLocation() != 0 ? "/" + a.getAlternateLocation() : "");
    }

    static boolean same(Vector3f p, Vector3f q) {
        return Float.floatToIntBits(p.x) == Float.floatToIntBits(q.x) && Float.floatToIntBits(p.y) == Float.floatToIntBits(q.y)
                && Float.floatToIntBits(p.z) == Float.floatToIntBits(q.z);
    }

    /** The residues where the two maps place a common atom differently, with the largest distance. */
    static Map<String, Double> differ(Map<Atom, Vector3f> a, Map<Atom, Vector3f> b) {
        Map<String, Double> out = new TreeMap<>();
        for (Map.Entry<Atom, Vector3f> e : a.entrySet()) {
            Vector3f q = b.get(e.getKey());
            if (q == null || same(e.getValue(), q)) {
                continue;
            }
            Vector3f d = new Vector3f(e.getValue());
            d.sub(q);
            Residue r = e.getKey().getResidue();
            out.merge(r.getChain().getIdentifier() + ":" + r.getIdentifier() + r.getSequenceNumber(), (double) d.length(), Math::max);
        }
        return out;
    }

    static String show(Map<String, Double> d) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Double> e : d.entrySet()) {
            out.add(String.format(Locale.ROOT, "%s=%.4f", e.getKey(), e.getValue()));
        }
        return out.size() + " " + (out.size() > 24 ? out.subList(0, 24) + "..." : out);
    }

    /** The trajectory's frame, digested (every atom, in the structure's order): unchanged for one chain. */
    static String digest(Structure s, Map<Atom, Vector3f> frame) {
        StringBuilder sb = new StringBuilder();
        for (Atom a : NetworkFixture.nma.getStructureAllAtoms(s)) {
            Vector3f p = frame.get(a);
            sb.append(p == null ? "-" : Integer.toHexString(Float.floatToIntBits(p.x)) + "," + Integer.toHexString(Float.floatToIntBits(p.y))
                    + "," + Integer.toHexString(Float.floatToIntBits(p.z))).append(';');
        }
        return TunnelSetsSharingCaverIdTest.sha(sb.toString());
    }

    @Test
    public void onOutpThePathsPlaceEveryAtomAlike() throws Exception {
        List<NMA> seven = modes(outpModes, 7);
        List<NMA> six = modes(outpModes, 7, 8, 9, 10, 11, 12);
        List<String> faults = new ArrayList<>();
        Map<Atom, Vector3f> a1 = r1(outp, seven, Arrays.asList(12.5f));
        Map<Atom, Vector3f> a2 = r2(outp, seven, Arrays.asList(12.5f));
        Map<Atom, Vector3f> a3 = r3(outp, seven.get(0), Arrays.asList(12.5f), faults);
        Map<Atom, Vector3f> b1 = r1(outp, six, coefficients(6, 6.25f));
        Map<Atom, Vector3f> b2 = r2(outp, six, coefficients(6, 6.25f));
        System.out.println("SCRULE|outp|mode 7 at 12.5: trajectory against SNMV/CNMV " + show(differ(a1, a2)) + "; Suggest tier 2 against "
                + "SNMV/CNMV " + show(differ(a3, a2)) + "; trajectory frame " + digest(outp, a1));
        System.out.println("SCRULE|outp|modes 7 to 12 at 6.25: trajectory against SNMV/CNMV " + show(differ(b1, b2)) + "; trajectory frame "
                + digest(outp, b1));
        for (String[] k : new String[][]{{"mode 7", "1"}, {"modes 7 to 12", "2"}}) {
            Map<String, Double> d = "1".equals(k[1]) ? differ(a1, a2) : differ(b1, b2);
            if (!d.isEmpty()) {
                faults.add(k[0] + ": trajectory and SNMV/CNMV differ at " + show(d));
            }
        }
        if (!differ(a3, a2).isEmpty()) {
            faults.add("mode 7: Suggest tier 2 and SNMV/CNMV differ at " + show(differ(a3, a2)));
        }
        // one chain: the trajectory's frames as they were before the one rule (its window there is unchanged)
        if (!OUTP_MODE7_FRAME.equals(digest(outp, a1))) {
            faults.add("the trajectory's outp frame for mode 7 moved: " + digest(outp, a1));
        }
        if (!OUTP_SIX_FRAME.equals(digest(outp, b1))) {
            faults.add("the trajectory's outp frame for modes 7 to 12 moved: " + digest(outp, b1));
        }
        assertEquals(new ArrayList<String>(), faults);
    }

    /** The trajectory's outp frames before the one rule (release3 2f897576a), at the coefficients above. */
    static final String OUTP_MODE7_FRAME = "6da5218e4dbd";
    static final String OUTP_SIX_FRAME = "4c4b622f1f50";

    @Test
    public void on1bl8ThePathsPlaceEveryAtomAlikeAndNoWindowCrossesAChain() throws Exception {
        List<String> faults = new ArrayList<>();
        for (int mode : new int[]{7, 11}) {
            List<NMA> one = modes(bl8Modes, mode);
            Map<Atom, Vector3f> a1 = r1(bl8, one, Arrays.asList(12.5f));
            Map<Atom, Vector3f> a2 = r2(bl8, one, Arrays.asList(12.5f));
            Map<Atom, Vector3f> a3 = r3(bl8, one.get(0), Arrays.asList(12.5f), faults);
            System.out.println("SCRULE|1bl8|mode " + mode + " at 12.5: trajectory against SNMV/CNMV " + show(differ(a1, a2))
                    + "; Suggest tier 2 against SNMV/CNMV " + show(differ(a3, a2)));
            if (!differ(a1, a2).isEmpty()) {
                faults.add("mode " + mode + ": trajectory and SNMV/CNMV differ at " + show(differ(a1, a2)));
            }
            if (!differ(a3, a2).isEmpty()) {
                faults.add("mode " + mode + ": Suggest tier 2 and SNMV/CNMV differ at " + show(differ(a3, a2)));
            }
        }
        // the trajectory's window of every C-alpha atom: its own chain only
        List<Atom> ca = ca(bl8);
        List<String> crossing = new ArrayList<>();
        for (int i = 0; i < ca.size(); i++) {
            for (int j : trajectoryWindow(ca, i)) {
                if (!ca.get(j).getResidue().getChain().getIdentifier().equals(ca.get(i).getResidue().getChain().getIdentifier())) {
                    crossing.add(ca.get(i).getResidue().getChain().getIdentifier() + ":" + ca.get(i).getResidue().getSequenceNumber());
                    break;
                }
            }
        }
        System.out.println("SCRULE|1bl8|trajectory windows holding an atom of another chain: " + crossing.size() + " " + crossing);
        if (!crossing.isEmpty()) {
            faults.add("trajectory windows holding another chain's atom: " + crossing);
        }
        assertEquals(new ArrayList<String>(), faults);
    }

    /** The trajectory's window of a C-alpha atom: the one rule's helper when it exists, else its own routine as it was. */
    static int[] trajectoryWindow(List<Atom> ca, int i) throws Exception {
        int span = ModeTrajectory.getTrajectoryNeighborSpan();
        try {
            Method rule = ModeTrajectory.class.getDeclaredMethod("windowInChain", List.class, int.class, int.class);
            rule.setAccessible(true);
            return (int[]) rule.invoke(null, ca, i, span);
        } catch (NoSuchMethodException none) {
            Method old = ModeTrajectory.class.getDeclaredMethod("getNeighborIndices", int.class, int.class, int.class);
            old.setAccessible(true);
            return (int[]) old.invoke(trajectory(bl8), i, ca.size(), span);
        }
    }

    /**
     * The paper's working amplitude: the CNMV's common amplitude 5 / sqrt(6) = 2.0412 per mode. On outp, Figure 2's
     * combination (modes 11, 33, 61, 63, 69 and 130, signs + - - + + -) for the trajectory's and the SNMV/CNMV's paths,
     * and mode 11 at +2.0412 for Suggest's second tier (one mode); on 1BL8, modes 7 to 12 at alternating signs and mode 7
     * for Suggest's second tier. The three paths place every atom alike (exactly, as at 12.5 and 6.25).
     */
    @Test
    public void atTheWorkingAmplitudeThePathsPlaceEveryAtomAlike() throws Exception {
        float a = (float) (5 / Math.sqrt(6));
        List<String> faults = new ArrayList<>();
        List<NMA> figure2 = modes(outpModes, 11, 33, 61, 63, 69, 130);
        List<Float> signs = Arrays.asList(a, -a, -a, a, a, -a);
        Map<Atom, Vector3f> c1 = r1(outp, figure2, signs);
        Map<Atom, Vector3f> c2 = r2(outp, figure2, signs);
        List<NMA> eleven = modes(outpModes, 11);
        Map<Atom, Vector3f> e2 = r2(outp, eleven, Arrays.asList(a));
        Map<Atom, Vector3f> e3 = r3(outp, eleven.get(0), Arrays.asList(a), faults);
        Map<Atom, Vector3f> e1 = r1(outp, eleven, Arrays.asList(a));
        System.out.println(String.format(Locale.ROOT, "SCRULE|outp|working amplitude %.4f: Figure 2's combination, trajectory "
                + "against SNMV/CNMV %s; mode 11, trajectory against SNMV/CNMV %s, Suggest tier 2 against SNMV/CNMV %s", a,
                show(differ(c1, c2)), show(differ(e1, e2)), show(differ(e3, e2))));
        List<NMA> six = modes(bl8Modes, 7, 8, 9, 10, 11, 12);
        Map<Atom, Vector3f> d1 = r1(bl8, six, coefficients(6, a));
        Map<Atom, Vector3f> d2 = r2(bl8, six, coefficients(6, a));
        List<NMA> seven = modes(bl8Modes, 7);
        Map<Atom, Vector3f> f1 = r1(bl8, seven, Arrays.asList(a));
        Map<Atom, Vector3f> f2 = r2(bl8, seven, Arrays.asList(a));
        Map<Atom, Vector3f> f3 = r3(bl8, seven.get(0), Arrays.asList(a), faults);
        System.out.println(String.format(Locale.ROOT, "SCRULE|1bl8|working amplitude %.4f: modes 7 to 12, trajectory against "
                + "SNMV/CNMV %s; mode 7, trajectory against SNMV/CNMV %s, Suggest tier 2 against SNMV/CNMV %s", a,
                show(differ(d1, d2)), show(differ(f1, f2)), show(differ(f3, f2))));
        String[] what = {"outp Figure 2's combination: trajectory", "outp mode 11: trajectory", "outp mode 11: Suggest tier 2",
            "1bl8 modes 7 to 12: trajectory", "1bl8 mode 7: trajectory", "1bl8 mode 7: Suggest tier 2"};
        List<Map<String, Double>> diffs = Arrays.asList(differ(c1, c2), differ(e1, e2), differ(e3, e2), differ(d1, d2),
                differ(f1, f2), differ(f3, f2));
        for (int k = 0; k < what.length; k++) {
            if (!diffs.get(k).isEmpty()) {
                faults.add(what[k] + " and SNMV/CNMV differ at " + show(diffs.get(k)));
            }
        }
        assertEquals(new ArrayList<String>(), faults);
    }

    /**
     * Coefficient zero. Coordinates pass through float nanometres (the C-alpha's place is (A * 0.1f + displacement) /
     * 0.1f): one float step at these coordinates is about 1e-5 A, so at coefficient zero an atom may move by a few such
     * steps; a PDB file holds 1e-3 A. So every atom stays within 1e-4 A of its place, in each path, on outp and on 1BL8;
     * and the three paths place every atom alike, exactly, at zero as at any coefficient.
     */
    @Test
    public void atCoefficientZeroEveryAtomStaysWithinATenThousandthOfAnAngstrom() throws Exception {
        final double tolerance = 1e-4;
        List<String> faults = new ArrayList<>();
        for (Structure s : new Structure[]{outp, bl8}) {
            NMAResult r = s == outp ? outpModes : bl8Modes;
            List<NMA> seven = modes(r, 7);
            Map<String, Map<Atom, Vector3f>> paths = new java.util.LinkedHashMap<>();
            paths.put("trajectory", r1(s, seven, Arrays.asList(0f)));
            paths.put("SNMV/CNMV", r2(s, seven, Arrays.asList(0f)));
            paths.put("Suggest tier 2", r3(s, seven.get(0), Arrays.asList(0f), faults));
            for (Map.Entry<String, Map<Atom, Vector3f>> p : paths.entrySet()) {
                Map<String, Double> moved = new TreeMap<>();
                for (Map.Entry<Atom, Vector3f> e : p.getValue().entrySet()) {
                    Vector3f input = e.getKey().getPosition(0);
                    if (!same(e.getValue(), input)) {
                        Vector3f d = new Vector3f(e.getValue());
                        d.sub(input);
                        moved.merge(key(e.getKey()), (double) d.length(), Math::max);
                    }
                }
                double largest = moved.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
                System.out.println(String.format(Locale.ROOT, "SCRULE|%s|%s at coefficient 0|%d atoms placed, %d not at their input "
                        + "position, largest %.3e A", s.getName(), p.getKey(), p.getValue().size(), moved.size(), largest));
                if (largest > tolerance) {
                    faults.add(s.getName() + " " + p.getKey() + ": an atom " + String.format(Locale.ROOT, "%.3e", largest)
                            + " A from its place at coefficient 0");
                }
            }
            Map<String, Double> d12 = differ(paths.get("trajectory"), paths.get("SNMV/CNMV"));
            Map<String, Double> d32 = differ(paths.get("Suggest tier 2"), paths.get("SNMV/CNMV"));
            System.out.println("SCRULE|" + s.getName() + "|coefficient 0: trajectory against SNMV/CNMV " + show(d12)
                    + "; Suggest tier 2 against SNMV/CNMV " + show(d32));
            if (!d12.isEmpty()) {
                faults.add(s.getName() + " at coefficient 0: trajectory and SNMV/CNMV differ at " + show(d12));
            }
            if (!d32.isEmpty()) {
                faults.add(s.getName() + " at coefficient 0: Suggest tier 2 and SNMV/CNMV differ at " + show(d32));
            }
        }
        assertEquals(new ArrayList<String>(), faults);
    }
}
