package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NetworkNodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.vecmath.Vector3f;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The side-chain windows take network nodes only: on outp with MET 88 written as HETATM MSE (no node), the three
 * side-chain routines (the trajectory's, the SNMV's and CNMV's, Suggest's second tier) place every atom of the residues
 * around MSE88 alike, bit for bit, at the working amplitude and at 12.5, for mode 7 (all three) and modes 7 to 12 (the
 * first two); an atom one routine places and the other does not is a fault; and the line of HETATM residues with a
 * C-alpha still names MSE88. Lines start with "MSEWIN|".
 */
public class ModifiedResidueWindowsTest {

    private static Structure s;
    private static NMAResult modes;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        s = NetworkFixture.open(NetworkFixture.outpWithMse(), "outp_mse_windows");
        modes = NetworkFixture.modes(s);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.close(s);
        NetworkFixture.uninstall();
    }

    static Residue byNumber(int number) {
        for (Residue r : s.getResidues()) {
            if (r.getChain() != null && "A".equals(r.getChain().getIdentifier()) && r.getSequenceNumber() == number) {
                return r;
            }
        }
        return null;
    }

    @Test
    public void theRoutinesAgreeAroundTheModifiedResidue() throws Exception {
        List<String> faults = new ArrayList<>();
        for (float amplitude : new float[]{(float) (5 / Math.sqrt(6)), 12.5f}) {
            List<Map<Atom, Vector3f>> f = FreeResidueWindowTest.frames(s, modes, amplitude, faults);
            // pairs of paths that place the same atoms: mode 7 (trajectory, SNMV/CNMV, Suggest), modes 7 to 12 (the first two)
            int[][] pairs = {{0, 1}, {0, 2}, {3, 4}};
            for (int[] pair : pairs) {
                for (int n = 84; n <= 92; n++) {
                    if (n == 88) {
                        continue;
                    }
                    Residue r = byNumber(n);
                    double worst = 0;
                    int compared = 0;
                    int missing = 0;
                    int oneSided = 0;
                    for (Atom a : r.getAllAtoms()) {
                        Vector3f x = f.get(pair[0]).get(a);
                        Vector3f y = f.get(pair[1]).get(a);
                        if (x == null || y == null) {
                            missing++;
                            if (x != y) {
                                oneSided++;
                            }
                            continue;
                        }
                        compared++;
                        if (!SideChainWindowRuleTest.same(x, y)) {
                            worst = Math.max(worst, AlternateLocationsRuleTest.distance(x, y));
                        }
                    }
                    String line = String.format(Locale.ROOT, "at %.4f, %s against %s, %s: %d atoms compared, %d not placed by both, %d placed by one only, largest difference %.4f A",
                            amplitude, FreeResidueWindowTest.PATHS[pair[0]], FreeResidueWindowTest.PATHS[pair[1]],
                            AlternateLocationsRuleTest.name(r), compared, missing, oneSided, worst);
                    if (worst > 0 || compared == 0 || oneSided > 0) {
                        System.out.println("MSEWIN|" + line);
                        faults.add(line);
                    } else if (missing > 0) {
                        System.out.println("MSEWIN|record|" + line);
                    }
                }
            }
        }
        String line = NetworkNodes.hetatmCaResiduesLine(s, NetworkFixture.chosenChains(s));
        System.out.println("MSEWIN|the HETATM line: " + line);
        assertTrue("the HETATM line names MSE88: " + line, line != null && line.contains("A:MSE88"));
        System.out.println("MSEWIN|faults " + faults.size());
        assertEquals(new ArrayList<String>(), faults);
    }
}
