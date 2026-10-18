package cz.caver.nma.workspace;

import com.caversoft.loader.util.PathResolutionEngine;
import com.caversoft.structure.Structure;
import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Where the loader looks for a structure the workspace does not hold, and what it takes there (item B2): never the
 * system temp folder, and in the places it keeps only a file of the stored file's own name.
 *
 * <p>Check 42's W4 in small: a workspace saved without its input files, opened in another home where the recorded
 * file is gone and a different file of the same name sits in the temp folder. The real loader and workspace
 * controller, real files in a home of the test's own; the missing-file dialog answered with Cancel.</p>
 */
public class StructureLookupTest {

    private String tmpdir;

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install();
    }

    @AfterClass
    public static void putTheJvmTempFolderBack() {
        RoundTrip.uninstall();
    }

    @Before
    public void keepTheTempFolder() {
        tmpdir = System.getProperty("java.io.tmpdir");
    }

    @After
    public void putTheTempFolderBack() throws Exception {
        System.setProperty("java.io.tmpdir", tmpdir);
        ModalDriver.closeAll();
        RoundTrip.clearSession();
    }

    @Test
    public void aFileOfTheStoredNameInTheSystemTempFolderIsNotTaken() throws Exception {
        // names of this test's own, so that no earlier test's registration answers for them
        String stored = "output(1)_tmpcase.pdb";
        File right = RoundTrip.writePdb(new File(RoundTrip.folder("author/import/20260815222630"), stored), false, 0);
        RoundTrip.open(right, "outptmp");
        File workspaceFile = new File(RoundTrip.folder("author/workspace"), "shared.cws");
        assertTrue("the workspace was not saved", RoundTrip.save(workspaceFile, false));
        RoundTrip.clearSession();
        // the reviewer's machine: the author's file is not there, another file of its name is in the temp folder
        Files.delete(right.toPath());
        File temp = RoundTrip.folder("reviewer/tmp");
        File decoy = RoundTrip.writePdb(new File(new File(temp, "attachments"), stored), true, 0);
        System.setProperty("java.io.tmpdir", temp.getAbsolutePath());
        RoundTrip.asAFreshStart();

        RoundTrip.Load load = new RoundTrip.Load(workspaceFile);
        Dialog dialog = load.nextDialog();

        Structure taken = RoundTrip.structure("outptmp");
        assertNull("the loader took the temp folder's file " + (taken == null ? "" : taken.getSources()), taken);
        assertNotNull("no missing-file dialog: the load ended without asking\n" + RoundTrip.linesWith("ERROR|"), dialog);
        ModalDriver.press(dialog, "Cancel");
        assertTrue("the load did not end", load.finished());
        assertNull("a structure was loaded after Cancel", RoundTrip.structure("outptmp"));
        assertTrue("the decoy is still where it was", decoy.isFile());
    }

    /**
     * The path engine itself, on real folders: in a folder it walks it takes the stored file's own name, never a file
     * whose name merely holds the structure's name.
     */
    @Test
    public void inAFolderItWalksTheEngineTakesOnlyTheStoredFilesName() throws Exception {
        File walked = RoundTrip.folder("reviewer/extra/LoaderController");
        File other = RoundTrip.writePdb(new File(new File(walked, "1"), "outp_open.pdb"), true, 0);
        String recorded = new File(RoundTrip.folder("author/import/20260815222630"), "output(1)_4tpo-2-2.pdb").getAbsolutePath();
        PathResolutionEngine engine = PathResolutionEngine.getInstance();
        engine.clearAllCaches();

        Path found = engine.resolveStructurePath("outp", recorded, walked.toPath());

        assertNull("the engine took " + found + ", a file whose name only holds the structure's name", found);

        File own = RoundTrip.writePdb(new File(new File(walked, "0"), "output(1)_4tpo-2-2.pdb"), false, 0);
        engine.clearAllCaches();
        assertEquals("the engine did not take the stored file's own name", own.toPath(),
                engine.resolveStructurePath("outp", recorded, walked.toPath()));
        assertTrue(other.isFile());
        engine.clearAllCaches();
    }
}
