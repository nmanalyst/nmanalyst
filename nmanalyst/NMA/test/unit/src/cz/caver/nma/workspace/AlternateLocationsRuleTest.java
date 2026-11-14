package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.computation.KabschAlignment;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Alternate locations in every side-chain path (the trajectory's rebuildSCKabsch, the SNMV's and CNMV's
 * localCompSnapshotRebuildSC, Suggest's second tier computeKabschSCRebuild), on raw 4TPO's residues with alternate
 * locations: every atom a residue's fit places, of whichever alternate, is moved by that one fit from its own place
 * (the fit read back from the residue's preferred atoms other than its C-alpha, within 1e-3 A); two atoms apart in the
 * input are not put on one place; a non-preferred C-alpha is moved with its residue; the three paths agree. At the
 * paper's working amplitude (2.0412) and at 12.5. Lines start with "ALTLOC|".
 */
public class AlternateLocationsRuleTest {

    private static Structure raw;
    private static NMAResult rawModes;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        raw = NetworkFixture.open(NetworkFixture.raw4tpo(), "4tpo_altloc");
        rawModes = NetworkFixture.modes(raw);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.close(raw);
        NetworkFixture.uninstall();
    }

    /** The residues of the chosen chains whose atoms have more than one location. */
    static List<Residue> withAlternates(Structure s) {
        List<Residue> out = new ArrayList<>();
        for (Chain c : SideChainWindowRuleTest.chains(s)) {
            for (Residue r : c.getResidues()) {
                if (r.getAllAtoms().size() != r.getAtoms().size()) {
                    out.add(r);
                }
            }
        }
        return out;
    }

    static String name(Residue r) {
        return r.getChain().getIdentifier() + ":" + r.getIdentifier() + r.getSequenceNumber();
    }

    static String key(Atom a) {
        return name(a.getResidue()) + ":" + a.getName() + (a.getAlternateLocation() != 0 ? "/" + a.getAlternateLocation() : "");
    }

    static float distance(Vector3f p, Vector3f q) {
        Vector3f d = new Vector3f(p);
        d.sub(q);
        return d.length();
    }

    /** The faults of one path's frame for the residues with alternates. */
    static void check(String tag, Map<Atom, Vector3f> frame, List<Residue> residues, List<String> faults) {
        double worst = 0;
        int alternates = 0;
        for (Residue r : residues) {
            List<Atom> preferred = new ArrayList<>();
            for (Atom a : r.getAtoms()) {
                if (!a.isAlphaCarbon() && frame.get(a) != null) {
                    preferred.add(a);
                }
            }
            if (preferred.size() < 3) {
                faults.add(tag + " " + name(r) + ": fewer than three preferred atoms placed (" + preferred.size() + ")");
                continue;
            }
            Vector3f[] in = new Vector3f[preferred.size()];
            Vector3f[] out = new Vector3f[preferred.size()];
            for (int i = 0; i < in.length; i++) {
                in[i] = new Vector3f(preferred.get(i).getPosition(0));
                out[i] = new Vector3f(frame.get(preferred.get(i)));
            }
            KabschAlignment fit = KabschAlignment.align(in, out);
            for (Atom a : r.getAllAtoms()) {
                if (r.getAtoms().contains(a)) {
                    continue;
                }
                alternates++;
                Vector3f placed = frame.get(a);
                if (placed == null) {
                    faults.add(tag + " " + key(a) + ": left out");
                    continue;
                }
                Vector3f own = a.getPosition(0);
                float off = distance(placed, fit.transform(new Vector3f(own)));
                worst = Math.max(worst, off);
                if (off > 1e-3f) {
                    faults.add(String.format(Locale.ROOT, "%s %s: %.4f A from where the fit puts its own place", tag, key(a), off));
                }
                for (Atom twin : r.getAtoms()) {
                    if (twin.getName().equals(a.getName()) && frame.get(twin) != null && distance(own, twin.getPosition(0)) > 1e-3f
                            && distance(placed, frame.get(twin)) < 1e-3f) {
                        faults.add(tag + " " + key(a) + ": put on " + key(twin) + "'s place");
                    }
                }
                if (a.isAlphaCarbon() && distance(placed, own) < 1e-6f) {
                    faults.add(tag + " " + key(a) + ": a non-preferred C-alpha not moved");
                }
            }
        }
        System.out.println(String.format(Locale.ROOT, "ALTLOC|%s|%d alternate atoms; largest distance from the fit's place %.3e A",
                tag, alternates, worst));
    }

    /** The frame's atoms of the residues named, every alternate location's. */
    static Map<Atom, Vector3f> only(Map<Atom, Vector3f> frame, List<Residue> residues) {
        Map<Atom, Vector3f> out = new java.util.HashMap<>();
        for (Map.Entry<Atom, Vector3f> e : frame.entrySet()) {
            if (residues.contains(e.getKey().getResidue())) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    void run(float amplitude) throws Exception {
        List<String> faults = new ArrayList<>();
        List<Residue> residues = withAlternates(raw);
        List<String> names = new ArrayList<>();
        for (Residue r : residues) {
            names.add(name(r));
        }
        System.out.println("ALTLOC|raw 4TPO residues with alternate locations: " + residues.size() + " " + names);
        String at = String.format(Locale.ROOT, "%.4f", amplitude);
        List<NMA> seven = SideChainWindowRuleTest.modes(rawModes, 7);
        Map<Atom, Vector3f> a1 = SideChainWindowRuleTest.r1(raw, seven, Arrays.asList(amplitude));
        Map<Atom, Vector3f> a2 = SideChainWindowRuleTest.r2(raw, seven, Arrays.asList(amplitude));
        Map<Atom, Vector3f> a3 = SideChainWindowRuleTest.r3(raw, seven.get(0), Arrays.asList(amplitude), faults);
        List<NMA> six = SideChainWindowRuleTest.modes(rawModes, 7, 8, 9, 10, 11, 12);
        Map<Atom, Vector3f> b1 = SideChainWindowRuleTest.r1(raw, six, SideChainWindowRuleTest.coefficients(6, amplitude));
        Map<Atom, Vector3f> b2 = SideChainWindowRuleTest.r2(raw, six, SideChainWindowRuleTest.coefficients(6, amplitude));
        check("trajectory, mode 7 at " + at, a1, residues, faults);
        check("SNMV/CNMV, mode 7 at " + at, a2, residues, faults);
        check("Suggest tier 2, mode 7 at " + at, a3, residues, faults);
        check("trajectory, modes 7 to 12 at " + at, b1, residues, faults);
        check("SNMV/CNMV, modes 7 to 12 at " + at, b2, residues, faults);
        // the paths compared on the residues with alternate locations (raw 4TPO's LEU405 and ARG406 differ for another
        // cause: the free tryptophan HETATM TRP505 of chain A has a CA in the structure's C-alpha list, which the
        // SNMV/CNMV path and Suggest's second tier take and the trajectory's node list does not)
        Map<String, Double> d12 = SideChainWindowRuleTest.differ(only(a1, residues), only(a2, residues));
        Map<String, Double> d32 = SideChainWindowRuleTest.differ(only(a3, residues), only(a2, residues));
        Map<String, Double> e12 = SideChainWindowRuleTest.differ(only(b1, residues), only(b2, residues));
        Map<String, Double> rest = SideChainWindowRuleTest.differ(a1, a2);
        System.out.println("ALTLOC|at " + at + ": mode 7, trajectory against SNMV/CNMV over every residue (recorded) "
                + SideChainWindowRuleTest.show(rest));
        System.out.println("ALTLOC|at " + at + ": mode 7, trajectory against SNMV/CNMV " + SideChainWindowRuleTest.show(d12)
                + ", Suggest tier 2 against SNMV/CNMV " + SideChainWindowRuleTest.show(d32) + "; modes 7 to 12, trajectory "
                + "against SNMV/CNMV " + SideChainWindowRuleTest.show(e12) + "; atoms placed " + a1.size() + ", " + a2.size()
                + ", " + a3.size());
        if (!d12.isEmpty() || !d32.isEmpty() || !e12.isEmpty()) {
            faults.add("at " + at + " the paths differ: " + SideChainWindowRuleTest.show(d12) + " "
                    + SideChainWindowRuleTest.show(d32) + " " + SideChainWindowRuleTest.show(e12));
        }
        for (String f : faults) {
            System.out.println("ALTLOC|fault|" + f);
        }
        assertEquals(new ArrayList<String>(), faults);
    }

    @Test
    public void atTheWorkingAmplitude() throws Exception {
        run((float) (5 / Math.sqrt(6)));
    }

    @Test
    public void atTwelveAndAHalf() throws Exception {
        run(12.5f);
    }
}
