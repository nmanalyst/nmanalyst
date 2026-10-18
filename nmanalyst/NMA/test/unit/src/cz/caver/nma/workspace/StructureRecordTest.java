package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Residue;
import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The record of each structure's file (item B3): every save records the file's atom count, a hash of its residue
 * names and a hash of its coordinates, with or without the input files; at load, a file found anywhere but in the
 * workspace's own copy, or picked by the user, is compared with it, and on a mismatch it is not loaded and the
 * missing-file dialog says that the file differs and how. A workspace saved before records still loads as before.
 *
 * <p>The real workspace controller and loader on real files in a home of the test's own. The decoy is check 42's in
 * small: the same file name, the same atom count, a glutamate where the saved file has a glutamine.</p>
 */
public class StructureRecordTest {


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
    public void everySaveRecordsTheStructuresFileWithOrWithoutTheInputFiles() throws Exception {
        // names of this test's own, so that no earlier test's registration answers for them
        String stored = "output(1)_rec1.pdb";
        String name = "outprec1";
        File right = RoundTrip.writePdb(new File(RoundTrip.folder("author1/structures"), stored), false, 0);
        RoundTrip.open(right, name);
        File without = new File(RoundTrip.folder("author1/workspace"), "without-input.cws");
        File with = new File(RoundTrip.folder("author1/workspace"), "with-input.cws");

        assertTrue(RoundTrip.save(without, false));
        assertTrue(RoundTrip.save(with, true));

        for (File saved : new File[]{without, with}) {
            String manifest = RoundTrip.manifestOf(saved);
            assertNotNull(saved.getName() + " holds no manifest of the structures' files", manifest);
            assertTrue(saved.getName() + "'s manifest names no stored file: " + manifest, manifest.contains(stored));
            assertTrue(saved.getName() + "'s manifest records no atom count: " + manifest, manifest.contains("\"atomCount\" : 17"));
            assertTrue(saved.getName() + "'s manifest records no residue names: " + manifest, manifest.matches("(?s).*\"residueNamesSha256\" : \"[0-9a-f]{64}\".*"));
            assertTrue(saved.getName() + "'s manifest records no coordinates: " + manifest, manifest.matches("(?s).*\"coordinatesSha256\" : \"[0-9a-f]{64}\".*"));
        }
    }

    /**
     * Check 42's W6: the right file name with other content where the lookup looks (the recorded path). A workspace
     * saved before records takes it as before; one saved with its record refuses it and the dialog says how it differs.
     */
    @Test
    public void aFileOfTheStoredNameWithOtherContentIsRefusedAndTheDialogSaysHow() throws Exception {
        // names of this test's own, so that no earlier test's registration answers for them
        String stored = "output(1)_rec2.pdb";
        String name = "outprec2";
        File right = RoundTrip.writePdb(new File(RoundTrip.folder("author2/structures"), stored), false, 0);
        RoundTrip.open(right, name);
        File saved = new File(RoundTrip.folder("author2/workspace"), "shared.cws");
        assertTrue(RoundTrip.save(saved, false));
        RoundTrip.clearSession();
        File savedBefore = RoundTrip.withoutRecords(saved, new File(RoundTrip.folder("Downloads/before"), "shared-before-records.cws"));
        // another file of the same name where the structure's file was
        RoundTrip.writePdb(right, true, 0);

        RoundTrip.Load before = new RoundTrip.Load(savedBefore);
        assertNull("a workspace saved before records asked for its file", before.nextDialog());
        assertTrue("the workspace saved before records did not open:\n" + RoundTrip.linesWith("ERROR|"), before.finished());
        assertEquals("a workspace saved before records did not take the file at its recorded path as before",
                "GLU", residue2(name));
        RoundTrip.clearSession();

        RoundTrip.Load load = new RoundTrip.Load(saved);
        Dialog dialog = load.nextDialog();
        Structure taken = RoundTrip.structure(name);
        assertNull("the file of other content was loaded", taken);
        assertNotNull("no dialog: the load ended without saying the file differs", dialog);
        String text = String.join("\n", ModalDriver.texts(dialog));
        assertTrue("the dialog does not say the file found differs: " + text, text.contains("differs"));
        assertTrue("the dialog does not say how: " + text, text.contains("other residue names"));
        ModalDriver.press(dialog, "Cancel");
        assertTrue(load.finished());
        assertNull(RoundTrip.structure(name));
    }

    /** A file the user picks is checked too: a decoy is refused with the reason, and the right file then loads. */
    @Test
    public void aPickedFileWithOtherContentIsRefusedAndTheRightOneThenLoads() throws Exception {
        // names of this test's own, so that no earlier test's registration answers for them
        String stored = "output(1)_rec3.pdb";
        String name = "outprec3";
        File right = RoundTrip.writePdb(new File(RoundTrip.folder("author3/structures"), stored), false, 0);
        RoundTrip.open(right, name);
        File saved = new File(RoundTrip.folder("author3/workspace"), "shared.cws");
        assertTrue(RoundTrip.save(saved, false));
        RoundTrip.clearSession();
        // the reviewer's machine: the file is elsewhere, and a decoy of the same name is at hand
        File moved = new File(RoundTrip.folder("Documents/review/2026/structures"), stored);
        Files.move(right.toPath(), moved.toPath(), StandardCopyOption.REPLACE_EXISTING);
        File decoy = RoundTrip.writePdb(new File(RoundTrip.folder("Downloads/attachments"), stored), true, 0);

        RoundTrip.Load load = new RoundTrip.Load(saved);
        Dialog dialog = load.nextDialog();
        assertNotNull("no dialog for the missing file", dialog);
        pick(dialog, decoy);

        Dialog again = load.nextDialog();
        assertNotNull("the picked decoy was taken without a word", again);
        String text = String.join("\n", ModalDriver.texts(again));
        assertTrue("the dialog does not say the file picked differs: " + text,
                text.contains("The file picked") && text.contains("differs"));
        pick(again, moved);

        assertNull("the load asked again after the right file", load.nextDialog());
        assertTrue(load.finished());
        assertEquals("the right file was not loaded", "GLN", residue2(name));
    }

    /** As a user: Choose file(s)..., then the file selected in the picker and opened. */
    private static void pick(Dialog dialog, File file) throws Exception {
        ModalDriver.press(dialog, "Choose file(s)...");
        Dialog picker = ModalDriver.waitForTitle("Open Structure File(s)");
        JFileChooser chooser = ModalDriver.chooser(picker);
        SwingUtilities.invokeAndWait(() -> {
            chooser.setCurrentDirectory(file.getParentFile());
            // the picker allows several files: the dialog reads the selected files
            chooser.setSelectedFiles(new File[]{file});
            chooser.approveSelection();
        });
        ModalDriver.waitUntil(() -> !picker.isShowing() && !dialog.isShowing());
    }

    /** The name of the middle residue of the session's structure, or null when there is no such structure. */
    private static String residue2(String structure) {
        Structure s = RoundTrip.structure(structure);
        if (s == null) {
            return null;
        }
        for (Residue r : s.getResidues()) {
            if (r.getSequenceNumber() == 181) {
                return r.getIdentifier();
            }
        }
        return "absent";
    }
}
