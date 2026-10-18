package cz.caver.nma.workspace;

import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.awt.StatusDisplayer;

/**
 * What the user is told about a structure whose file is missing (item B4): the dialog names the stored file and the
 * folder it was saved from, its picker opens in the workspace file's folder, and after Cancel the status and the log
 * say that the workspace opened without that structure, and name it.
 *
 * <p>Check 42's W2 and W3 in small: a workspace saved without input files, opened from another folder of another
 * home where the file is gone. The real workspace controller (its asynchronous open, as File, Load Workspace runs it)
 * and loader, on real files in a home of the test's own.</p>
 */
public class MissingStructureDialogTest {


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
    public void theDialogNamesTheStoredFileAndItsFolderAndThePickerOpensInTheWorkspacesFolder() throws Exception {
        // names of this test's own, so that no earlier test's registration answers for them
        String stored = "output(1)_dlg1.pdb";
        String name = "outpdlg1";
        File authorsFolder = RoundTrip.folder("author4/import/20260815222630");
        File right = RoundTrip.writePdb(new File(authorsFolder, stored), false, 0);
        RoundTrip.open(right, name);
        File saved = new File(RoundTrip.folder("author4/workspace"), "shared.cws");
        assertTrue(RoundTrip.save(saved, false));
        RoundTrip.clearSession();
        File shared = RoundTrip.folder("Downloads/shared");
        File opened = new File(shared, "shared.cws");
        Files.copy(saved.toPath(), opened.toPath());
        Files.delete(right.toPath());

        RoundTrip.Load load = new RoundTrip.Load(opened);
        Dialog dialog = load.nextDialog();
        assertNotNull("no missing-file dialog", dialog);
        String text = String.join("\n", ModalDriver.texts(dialog));
        assertTrue("the dialog does not name the stored file: " + text, text.contains(stored));
        assertTrue("the dialog does not say where it was saved from: " + text, text.contains(authorsFolder.getAbsolutePath()));
        assertFalse("the dialog names a file the workspace never had: " + text, text.contains(name + ".pdb"));

        ModalDriver.press(dialog, "Choose file(s)...");
        Dialog picker = ModalDriver.waitForTitle("Open Structure File(s)");
        JFileChooser chooser = ModalDriver.chooser(picker);
        AtomicReference<File> where = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> where.set(chooser.getCurrentDirectory()));
        SwingUtilities.invokeAndWait(chooser::cancelSelection);

        assertEquals("the picker does not open in the workspace file's folder",
                shared.getCanonicalFile(), where.get().getCanonicalFile());
        assertTrue(load.finished());
    }

    @Test
    public void afterCancelTheStatusAndTheLogSayTheWorkspaceOpenedWithoutTheStructureAndNameIt() throws Exception {
        // names of this test's own, so that no earlier test's registration answers for them
        String stored = "output(1)_dlg2.pdb";
        String name = "outpdlg2";
        File right = RoundTrip.writePdb(new File(RoundTrip.folder("author5/import/20260815222630"), stored), false, 0);
        RoundTrip.open(right, name);
        File saved = new File(RoundTrip.folder("author5/workspace"), "shared.cws");
        assertTrue(RoundTrip.save(saved, false));
        RoundTrip.clearSession();
        Files.delete(right.toPath());
        StatusDisplayer.getDefault().setStatusText("");

        RoundTrip.isolate();
        RoundTrip.workspace.loadAsync(saved);
        Dialog dialog = ModalDriver.waitForTitle("Workspace");
        ModalDriver.press(dialog, "Cancel");

        assertTrue("the status never named the workspace file; status: " + StatusDisplayer.getDefault().getStatusText()
                + "\nlog:\n" + RoundTrip.linesWith("orkspace"), ModalDriver.waitUntil(
                () -> StatusDisplayer.getDefault().getStatusText().contains(saved.getPath())));
        String status = StatusDisplayer.getDefault().getStatusText();
        assertTrue("the status does not say the workspace opened without structure " + name + ": " + status,
                status.contains("without structure " + name));
        assertTrue("the log does not say the workspace opened without structure " + name + ":\n" + RoundTrip.linesWith("Workspace"),
                RoundTrip.logged("Workspace loaded from " + saved.getAbsolutePath() + " without structure " + name));
        assertNull(RoundTrip.structure(name));
    }
}
