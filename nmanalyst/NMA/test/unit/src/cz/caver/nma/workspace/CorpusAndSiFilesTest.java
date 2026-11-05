package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import cz.caver.nma.batch.AllAtomGateEstimator;
import cz.caver.nma.batch.AllAtomGateEstimatorOracleTest;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * What lives outside the repository, checked where it is present and skipped where it is not, as the oracle's tests do:
 * the three Supplementary workspaces as stored, member by member and through the reader; and the corpus's gate-scan rows,
 * the 32 stored frame sets through the estimator. Neither depends on the arithmetic of modes: they must stay bit for bit
 * through every stage. Only the setting {@code NMA_SI_WORKSPACES} names the workspaces' folder (build-nma.sh hands it
 * on as {@code nma.si.workspaces}); unset, the workspace tests skip. Under {@code -Dnma.batch.required=true}
 * (build-nma.sh's NMA_CORPUS_REQUIRED) an unset folder, an absent workspace or an absent corpus fails instead.
 */
public class CorpusAndSiFilesTest {

    private static final Properties DATA = new Properties();

    @BeforeClass
    public static void install() throws Exception {
        try (FileInputStream in = new FileInputStream(new File(NetworkFixtureSuite.folder(), "NMA/test/unit/data/reference_net.properties"))) {
            DATA.load(in);
        }
    }

    @AfterClass
    public static void uninstall() throws Exception {
        if (RoundTrip.log != null) {
            RoundTrip.uninstall();
        }
    }

    /** The folder lookup alone: the corpus's test must not install what the oracle's fixture installs. */
    private static final class NetworkFixtureSuite {

        static File folder() {
            return NetworkFixture.suite();
        }
    }

    /** The folder the setting NMA_SI_WORKSPACES names, as build-nma.sh hands it on or from the environment; null if unset. */
    private static File siFolder() {
        String named = System.getProperty("nma.si.workspaces", System.getenv("NMA_SI_WORKSPACES"));
        return named == null || named.isEmpty() ? null : new File(named);
    }

    private static File siFile(String tag) {
        File folder = siFolder();
        File[] files = folder == null ? null : folder.listFiles((d, n) -> n.startsWith("NMAnalyst_" + tag) && n.endsWith(".cws"));
        boolean present = files != null && files.length == 1;
        String absent = folder == null ? "NMA_SI_WORKSPACES is not set" : "no " + tag + " workspace in " + folder;
        if (Boolean.getBoolean("nma.batch.required")) {
            assertTrue(absent, present);
        }
        assumeTrue(absent, present);
        return files[0];
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[65536];
        for (int n; (n = in.read(buffer)) > 0;) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private static byte[] member(byte[] zip, String name) throws Exception {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = in.getNextEntry()) != null;) {
                if (e.getName().equals(name) || e.getName().endsWith("/" + name)) {
                    return readAll(in);
                }
            }
        }
        return null;
    }

    private static String sha(byte[] bytes) throws Exception {
        return ReferenceNetData.sha(out -> out.write(bytes));
    }

    /** The members' bytes, then the reader's placement of the modes: bit-identical on both JDKs, as stage 0 measured. */
    private static void assertSiFile(String tag, String key, String structureName, File pdb) throws Exception {
        File cws = siFile(tag);
        byte[] data = member(Files.readAllBytes(cws.toPath()), "data");
        assertNotNull(data);
        byte[] modes = member(data, structureName + "_nma.dat");
        assertNotNull(modes);
        assertEquals(tag + " modes file", DATA.getProperty("si." + key + ".nma"), sha(modes));
        byte[] correlations = member(data, structureName + "_corr.dat");
        if (DATA.getProperty("si." + key + ".corr") != null) {
            assertEquals(tag + " correlations file", DATA.getProperty("si." + key + ".corr"), sha(correlations));
        }
        NetworkFixture.install();
        Structure s = NetworkFixture.open(pdb != null ? pdb : NetworkFixture.z8o(), structureName);
        try {
            File file = new File(RoundTrip.folder("si/" + key), structureName + "_nma.dat");
            Files.write(file.toPath(), modes);
            final NMAResult[] loaded = new NMAResult[1];
            CountDownLatch done = new CountDownLatch(1);
            NetworkFixture.nma.loadNormalModesAsync(s, file, r -> {
                loaded[0] = r;
                done.countDown();
            });
            assertTrue(done.await(600, TimeUnit.SECONDS));
            assertNotNull(loaded[0]);
            List<Atom> nodes = NetworkFixture.nodes(s);
            List<NMA> list = loaded[0].getNMAs().getNMAList();
            float[][] placed = new float[list.size()][nodes.size() * 3];
            for (int m = 0; m < list.size(); m++) {
                Map<Atom, Vector3f> map = list.get(m).getModeAtomMap();
                for (int a = 0; a < nodes.size(); a++) {
                    Vector3f v = map.get(nodes.get(a));
                    placed[m][a * 3] = v == null ? Float.NaN : v.x;
                    placed[m][a * 3 + 1] = v == null ? Float.NaN : v.y;
                    placed[m][a * 3 + 2] = v == null ? Float.NaN : v.z;
                }
            }
            assertEquals(tag + " modes through the reader", DATA.getProperty("si." + key + ".placed"), ReferenceNetData.sha(placed));
        } finally {
            NetworkFixture.uninstall();
        }
    }

    @Test
    public void figure1WorkspaceAsStored() throws Exception {
        assertSiFile("Figure-1", "fig1", "outp", NetworkFixture.outp());
    }

    @Test
    public void figure2WorkspaceAsStored() throws Exception {
        assertSiFile("Figure-2", "fig2", "outp", NetworkFixture.outp());
    }

    @Test
    public void figureS12WorkspaceAsStored() throws Exception {
        assertSiFile("Figure-S1-2", "figS12", "1Z8O", null);
    }

    /** The 32 stored frame sets of the corpus, through the estimator: the corpus's table, bit for bit. */
    @Test
    @SuppressWarnings("unchecked")
    public void corpusGateScanRowsUnchanged() throws Exception {
        AllAtomGateEstimatorOracleTest.buildFixture();
        Field oracle = AllAtomGateEstimatorOracleTest.class.getDeclaredField("oracle");
        oracle.setAccessible(true);
        Field batch = AllAtomGateEstimatorOracleTest.class.getDeclaredField("BATCH_ROOT");
        batch.setAccessible(true);
        File root = (File) batch.get(null);
        Method estimate = AllAtomGateEstimatorOracleTest.class.getDeclaredMethod("estimateFromPdbs", File.class, List.class);
        estimate.setAccessible(true);
        StringBuilder rows = new StringBuilder();
        for (String key : new TreeSet<>(((Map<String, ?>) oracle.get(null)).keySet())) {
            AllAtomGateEstimator.Result r = (AllAtomGateEstimator.Result) estimate.invoke(null, new File(root, key), null);
            rows.append(key).append(' ').append(r.peakCoeff).append(' ').append(r.gateRadius == null ? "null" : Long.toHexString(Double.doubleToLongBits(r.gateRadius))).append(' ').append(r.constraintAtom).append('\n');
        }
        assertEquals(DATA.getProperty("corpus.rows_sha256"), NetworkFixture.sha256(rows.toString()));
    }
}
