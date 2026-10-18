package cz.caver.nma.util;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.Structure;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The correlation cache's key is built from the file the structure was loaded from (item C1); no folder is searched
 * for an "original PDB" named after the structure. Two structures of the same name loaded from two different files get
 * two different keys, so the correlation file cached for one is never shown for the other: the after-submission
 * defect of a heat map shown for another structure of the same name.
 *
 * <p>Real files in a home of the test's own: the two structures' files, and a third file named after the structure in
 * the application's folder (the place the replaced search looked first). The real cache, its persistent file in the
 * home's .nmanalyst folder.</p>
 */
public class CorrelationKeyFromLoadedFileTest {

    /** A name of this test's own: the cache and the replaced search keep state by structure name for the JVM's life. */
    private static final String NAME = "outpkeytest";
    private static final List<String> CHAINS = Collections.singletonList("A");

    private static File home;

    @BeforeClass
    public static void installTheWorkspaceController() throws Exception {
        MockServices.setServices(Configuration.class, WorkspaceControllerImpl.class);
        home = Files.createTempDirectory(new File(System.getProperty("user.home")).toPath(), "correlation-key").toFile();
        Lookup.getDefault().lookup(Configuration.class).setParameter(Configuration.PARAM_CAVER_HOME_DIR, home.toString());
    }

    @Test
    public void twoStructuresOfOneNameFromTwoFilesNeverShareACorrelationFile() throws Exception {
        Structure first = structureFrom(file("colleague/structures/output(1)_4tpo-2-2.pdb", "11.104   6.134  -6.504"));
        Structure second = structureFrom(file("reviewer/structures/output(1)_4tpo-2-2.pdb", "11.604   6.134  -6.504"));
        // a third file named after the structure where the replaced search looked first
        file("nmanalyst/" + NAME + ".pdb", "99.999  99.999  99.999");
        File firstsCorrelations = file("nmanalyst/caver3/" + NAME + "_1/" + NAME + "_corr.dat", "correlations of the first");

        CorrelationPathCache.cachePath(first, firstsCorrelations.getAbsolutePath(), CHAINS);

        assertEquals("the first structure does not find its own correlation file",
                firstsCorrelations.getAbsolutePath(), CorrelationPathCache.getCachedPath(first, CHAINS));
        assertNull("the second structure, of the same name but another file, was given the first one's correlation file",
                CorrelationPathCache.getCachedPath(second, CHAINS));
        assertEquals("the key is not built from the file the structure was loaded from",
                CorrelationPathCache.generateCacheKey(first.getSources().get(0), NAME, CHAINS),
                keyOf(first));
    }

    /** The key the cache uses for a structure: the one it stored the first structure's file under. */
    private static String keyOf(Structure structure) throws Exception {
        File cacheFile = new File(new File(System.getProperty("user.home"), ".nmanalyst"), "correlation_path_cache.properties");
        CorrelationPathCache.saveCache();
        String text = new String(Files.readAllBytes(cacheFile.toPath()), StandardCharsets.UTF_8);
        for (String line : text.split("\n")) {
            if (line.startsWith(NAME + "_")) {
                return line.substring(0, line.indexOf('='));
            }
        }
        return null;
    }

    private static Structure structureFrom(File file) {
        Structure s = new Structure();
        s.setName(NAME);
        s.setSources(Arrays.asList(file));
        return s;
    }

    /** A file of the home with one atom line holding the given coordinates (or the given text). */
    private static File file(String relative, String coordinates) throws Exception {
        File f = new File(home, relative);
        assertTrue(f.getParentFile().isDirectory() || f.getParentFile().mkdirs());
        String text = "HEADER    TEST\nATOM      1  N   GLN A 182    " + coordinates + "  1.00 20.00           N\nEND\n";
        Files.write(f.toPath(), text.getBytes(StandardCharsets.US_ASCII));
        return f;
    }
}
