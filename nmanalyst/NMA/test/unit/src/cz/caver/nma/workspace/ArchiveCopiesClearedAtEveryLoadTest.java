package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A workspace opened second in a session does not get the structure of the workspace opened first (item B1): the
 * loader's list of archive copies, the folder of the last extra data and the path engine's cache are cleared at the
 * start of every load.
 *
 * <p>Check 42's W5 in small. Workspace one holds its structure "outp" (a file whose x coordinates are moved). Workspace
 * two names a structure "outp" too, saved without input files by an earlier build (no loader folder in its extra data)
 * and its file is gone. Opened one after the other by the real workspace controller and loader, on real files in a
 * home of the test's own; the second load must ask for its file, and Cancel leaves it without the structure.</p>
 */
public class ArchiveCopiesClearedAtEveryLoadTest {

    @BeforeClass
    public static void installTheControllers() throws Exception {
        RoundTrip.install();
    }

    @AfterClass
    public static void putTheTempFolderBack() {
        RoundTrip.uninstall();
    }

    @After
    public void closeAndEmpty() throws Exception {
        ModalDriver.closeAll();
        RoundTrip.clearSession();
    }

    @Test
    public void theSecondWorkspaceOfASessionDoesNotGetTheFirstOnesStructure() throws Exception {
        String stored = "output(1)_4tpo-2-2.pdb";
        File shifted = RoundTrip.writePdb(new File(RoundTrip.folder("colleague/structures"), stored), false, 0.5);
        RoundTrip.open(shifted, "outp");
        File first = new File(RoundTrip.folder("Downloads/first"), "first.cws");
        assertTrue("workspace one was not saved", RoundTrip.save(first, true));
        RoundTrip.clearSession();

        File right = RoundTrip.writePdb(new File(RoundTrip.folder("author/import/20260815222630"), stored), false, 0);
        RoundTrip.open(right, "outp");
        File savedByAuthor = new File(RoundTrip.folder("author/workspace"), "second-as-saved.cws");
        assertTrue("workspace two was not saved", RoundTrip.save(savedByAuthor, false));
        RoundTrip.clearSession();
        File second = RoundTrip.withoutLoaderFolder(savedByAuthor, new File(RoundTrip.folder("Downloads/second"), "second.cws"));
        Files.delete(right.toPath());

        RoundTrip.Load one = new RoundTrip.Load(first);
        assertNull("opening workspace one asked something", one.nextDialog());
        assertTrue("workspace one did not open", one.finished());
        Structure fromFirst = RoundTrip.structure("outp");
        assertNotNull("workspace one opened without its structure", fromFirst);

        RoundTrip.Load two = new RoundTrip.Load(second);
        Dialog dialog = two.nextDialog();
        Structure taken = RoundTrip.structure("outp");

        assertNull("workspace two got a structure without asking: " + (taken == null ? "" : taken.getSources()), taken);
        assertNotNull("workspace two ended without asking for its structure's file", dialog);
        ModalDriver.press(dialog, "Cancel");
        assertTrue("workspace two did not open", two.finished());
        assertNull("a structure was loaded after Cancel", RoundTrip.structure("outp"));
    }
}
