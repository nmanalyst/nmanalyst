package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import cz.caver.nma.NMAController;
import cz.caver.nma.NoRenderManager;
import cz.caver.nma.StorableCorrelations;
import cz.caver.nma.util.CorrelationPathCache;
import cz.caver.nma.util.CrossPlatformWorkspaceManager;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import net.tascalate.concurrent.Promise;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The heat map a workspace being loaded shows comes from that workspace's own correlation file (round BZ apply 40c):
 * the file it brought, in the folder the load moved its data to, comes before the correlation cache, and a file found
 * only by name outside the workspace's own folders (another workspace's, side by side in the caver3 folder) is not
 * taken.
 *
 * <p>Real files: two of the 300 models of the 4TPO loop ensemble (4tpo.BL00010001.pdb and 4tpo.BL00020001.pdb, under
 * user.home; skipped, saying so, when absent) as the structures' files; correlation files in the caver3 folder of the
 * test's CAVER home, laid out as two loads leave them. The structures are opened from their files by the loader; the
 * application's controller and path resolver, the cache with its file; the controller only records which correlation
 * file the load reads instead of parsing it.</p>
 */
public class WorkspaceLoadCorrelationFileTest {

    private static final String ENSEMBLE = "nma-txte-validation/loop/models/ensemble_300";
    private static final List<String> CHAINS = Collections.singletonList("A");

    /** The application's controller, recording the correlation files a load reads. */
    public static final class RecordingController extends NMAController {

        final List<File> read = new CopyOnWriteArrayList<>();

        @Override
        public void loadCorrelationFileFromWs(File file, Structure structure) {
            read.add(file);
        }
    }

    private static RecordingController nma;

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install();
        nma = new RecordingController();
        NoRenderManager.installOn(nma);
    }

    @AfterClass
    public static void putBack() {
        RoundTrip.uninstall();
    }

    @Before
    public void theModels() {
        Assume.assumeTrue("the loop models are not on this machine: the load was not checked on them",
                model("4tpo.BL00010001.pdb").isFile() && model("4tpo.BL00020001.pdb").isFile());
        nma.read.clear();
        nma.setGlobalLoadingFromWorkspace(true);
    }

    @After
    public void noLoadAnyMore() throws Exception {
        RoundTrip.clearSession();
        nma.setGlobalLoadingFromWorkspace(false);
        CrossPlatformWorkspaceManager.getInstance().registerStructureDirectories(Collections.<String, File>emptyMap(), null);
    }

    /** W9b: workspace A, then a copy of it, B, with its own correlation file; the cache holds A's. */
    @Test
    public void aWorkspaceBeingLoadedReadsItsOwnCorrelationFileBeforeTheCache() throws Exception {
        String name = "outpown";
        File asFile = file("caver3/" + name + "_20261017193923/" + name + "_corr.dat", "correlations of A\n");
        File bsFile = file("caver3/" + name + "_20261017194017/" + name + "_corr.dat", "correlations of B\n");
        Structure a = RoundTrip.open(copy(model("4tpo.BL00010001.pdb"), "import/a/output(1)_4tpo-2-2.pdb"), name);
        CorrelationPathCache.cachePath(a, asFile.getAbsolutePath(), CHAINS);
        // loading B closes A
        RoundTrip.clearSession();
        Structure b = RoundTrip.open(copy(model("4tpo.BL00010001.pdb"), "import/b/output(1)_4tpo-2-2.pdb"), name);

        load(b, name, "20261017194017");

        assertEquals("the load did not read the workspace's own correlation file", Arrays.asList(bsFile), nma.read);
    }

    /** A workspace that brought no correlation file of its own, after another workspace of the same structure name. */
    @Test
    public void aWorkspaceBeingLoadedTakesNoCorrelationFileFoundByNameInAnotherLoadsFolder() throws Exception {
        String name = "outpbyname";
        file("caver3/" + name + "_20261017195717/" + name + "_corr.dat", "correlations of A\n");
        Structure b = RoundTrip.open(copy(model("4tpo.BL00020001.pdb"), "import/c/output(1)_4tpo-2-2.pdb"), name);
        assertTrue(new File(RoundTrip.home, "caver3/" + name + "_20261017195754").mkdirs());

        load(b, name, "20261017195754");

        assertEquals("the load read a correlation file found by name in another load's folder", Collections.emptyList(), nma.read);
    }

    /** What a workspace load does for the structure's heat map: its data registered, then the correlation step. */
    private static void load(Structure structure, String name, String time) throws Exception {
        CrossPlatformWorkspaceManager.getInstance().registerStructureDirectories(
                Collections.singletonMap(name, new File(RoundTrip.home, "caver3/" + name + "_" + time)), time);
        nma.setTempComputedForChainListByStruct(structure, CHAINS);
        StorableCorrelations recorded = new StorableCorrelations();
        recorded.computationDirectory = new File("/Users/apply40c-author/nmanalyst/caver3/" + name + "_20261016223315");
        recorded.relativeComputationPath = "caver3/" + name + "_20261016223315";
        Method step = NMAController.class.getDeclaredMethod("processCorrelations", Structure.class, StorableCorrelations.class);
        step.setAccessible(true);
        ((Promise<?>) step.invoke(nma, structure, recorded)).get(ModalDriver.WAIT_MS, TimeUnit.MILLISECONDS);
    }

    private static File model(String fileName) {
        return new File(new File(System.getProperty("user.home"), ENSEMBLE), fileName);
    }

    private static File copy(File model, String relative) throws Exception {
        File f = new File(RoundTrip.home, relative);
        assertTrue(f.getParentFile().isDirectory() || f.getParentFile().mkdirs());
        Files.copy(model.toPath(), f.toPath());
        return f;
    }

    private static File file(String relative, String text) throws Exception {
        File f = new File(RoundTrip.home, relative);
        assertTrue(f.getParentFile().isDirectory() || f.getParentFile().mkdirs());
        Files.write(f.toPath(), text.getBytes(StandardCharsets.US_ASCII));
        return f;
    }
}
