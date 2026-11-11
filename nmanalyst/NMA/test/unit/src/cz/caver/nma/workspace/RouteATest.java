package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.model.NMAResult;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Route A: mode arithmetic the same on every platform. The force constants' r^-6 by StrictMath.pow (Pierre's T49), whose
 * result Java defines bit for bit; Math.pow may differ from it in the last bit on x86_64 once compiled (check 96). One
 * hash per item, on both JDKs: the values arm64 gave before the change, which StrictMath.pow keeps (check 120; round BZ
 * apply 97 B2-1). Stage A wrote this class for plain multiplication; its pins and its form check follow StrictMath.pow.
 */
public class RouteATest {

    private static final Properties DATA = new Properties();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
        try (FileInputStream in = new FileInputStream(ReferenceNetData.dataFile())) {
            DATA.load(in);
        }
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static void assertForceConstants(java.io.File pdb, String name) throws Exception {
        Structure s = NetworkFixture.open(pdb, name);
        try {
            List<Atom> nodes = NetworkFixture.nodes(s);
            List<Vector3f> vec = ReferenceNetData.nanometres(s, nodes);
            double[][] diss = NetworkFixture.nma.cdist(vec);
            double[][] ks = NetworkFixture.nma.konradForceCons(diss);
            assertEquals(name + " force constants", DATA.getProperty("routeA." + name + ".force_constants"), ReferenceNetData.sha(ks));
            assertEquals(name + " Hessian", DATA.getProperty("routeA." + name + ".hessian"), ReferenceNetData.sha(NetworkFixture.nma.buildH(s, nodes, vec, ks, diss).getData()));
        } finally {
            NetworkFixture.close(s);
        }
    }

    private static void assertModes(java.io.File pdb, String name) throws Exception {
        Structure s = NetworkFixture.open(pdb, name);
        try {
            NMAResult result = NetworkFixture.modes(s);
            assertEquals(name + " modes, signs included", DATA.getProperty("routeA." + name + ".modes"), ReferenceNetData.sha(ReferenceNetData.modesOf(result)));
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void outpForceConstantsHaveOneHash() throws Exception {
        assertForceConstants(NetworkFixture.outp(), "outp");
    }

    @Test
    public void t3rForceConstantsHaveOneHash() throws Exception {
        assertForceConstants(NetworkFixture.t3r(), "1t3r");
    }

    @Test
    public void outpModesHaveOneHash() throws Exception {
        assertModes(NetworkFixture.outp(), "outp");
    }

    @Test
    public void t3rModesHaveOneHash() throws Exception {
        assertModes(NetworkFixture.t3r(), "1t3r");
    }

    /**
     * The arithmetic itself: every long-range constant is (1.28 * 100) * StrictMath.pow(r, -6), bit for bit, in both of
     * the method's branches (under 100 nodes, and the parallel one). Large and repeated calls, so that the method is
     * compiled as in a real network: interpreted, Java 8's Math.pow runs StrictMath's code and could not show the fault.
     */
    @Test
    public void theLongRangeConstantIsStrictMathPow() {
        int differ = 0;
        int total = 0;
        for (int size : new int[]{99, 600}) {
            double[][] diss = new double[size][size];
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < i; j++) {
                    double r = 0.4 + 9.6 * (((i * 7919L + j * 104729L) % 100003) / 100003.0);
                    diss[i][j] = r;
                    diss[j][i] = r;
                }
            }
            for (int call = 0; call < (size < 100 ? 300 : 3); call++) {
                double[][] ks = NetworkFixture.nma.konradForceCons(diss);
                if (call > 0 && call < (size < 100 ? 299 : 2)) {
                    continue;
                }
                for (int i = 0; i < size; i++) {
                    for (int j = 0; j < i; j++) {
                        total++;
                        if (Double.doubleToLongBits(ks[i][j]) != Double.doubleToLongBits((1.28 * 100) * StrictMath.pow(diss[i][j], -6))) {
                            differ++;
                        }
                    }
                }
            }
        }
        assertEquals("constants not from (1.28 * 100) * StrictMath.pow(r, -6), of " + total, 0, differ);
    }

    /** The short-range branch keeps its formula, and the squares give today's distances. */
    @Test
    public void theShortRangeConstantAndTheDistancesStayAsTheyAre() {
        double[][] diss = {{0, 0.385}, {0.385, 0}};
        assertEquals((8.6 * 100000) * 0.385 - (2.39 * 100000), NetworkFixture.nma.konradForceCons(diss)[1][0], 0.0);
        List<Vector3f> vec = Arrays.asList(new Vector3f(1.25f, -3.5f, 7.125f), new Vector3f(0.5f, 2.75f, -1.0625f));
        double dx = vec.get(1).x - vec.get(0).x;
        double dy = vec.get(1).y - vec.get(0).y;
        double dz = vec.get(1).z - vec.get(0).z;
        assertEquals((float) Math.sqrt(dx * dx + dy * dy + dz * dz), NetworkFixture.nma.cdist(vec)[1][0], 0.0);
    }
}
