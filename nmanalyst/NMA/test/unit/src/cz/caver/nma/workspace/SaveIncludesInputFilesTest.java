package cz.caver.nma.workspace;

import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.caver.workspace.impl.command.WorkspaceCommand;
import cz.caver.workspace.impl.gui.SaveWorkspaceDialog;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JCheckBox;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A workspace holds its structures' files unless the user says otherwise: the Save Workspace dialog offers "Include
 * input files" ticked, whatever was modified, and the user can still untick it when no structure was modified; the
 * script command's save includes them too. The quit question's save goes through the same dialog.
 *
 * <p>The real dialog and the real workspace controller; the script command writes a real workspace file in a folder
 * of the test's own home.</p>
 */
public class SaveIncludesInputFilesTest {

    private static WorkspaceControllerImpl workspace;
    private static File home;

    @BeforeClass
    public static void installTheWorkspaceController() throws Exception {
        home = TestWorkspace.install();
        workspace = TestWorkspace.controller();
    }

    @After
    public void noStructureModified() throws Exception {
        workspace.setStructuresModified(false);
        ModalDriver.closeAll();
    }

    @Test
    public void theSaveDialogOffersInputFilesTickedWhateverWasModifiedAndTheUserCanUntickThemWhenNothingWas() throws Exception {
        workspace.setStructuresModified(false);
        JCheckBox box = includeInputFilesBoxOfANewSaveDialog();
        assertTrue("Include input files is not ticked by default", box.isSelected());
        assertTrue("the user cannot untick Include input files", box.isEnabled());

        // a modified structure keeps the box ticked and greyed, since only the included files keep its changes
        workspace.setStructuresModified(true);
        box = includeInputFilesBoxOfANewSaveDialog();
        assertTrue("Include input files is not ticked with a modified structure", box.isSelected());
        assertFalse("the box can be unticked with a modified structure", box.isEnabled());
    }

    @Test
    public void theScriptCommandSavesTheInputFiles() throws Exception {
        File folder = new File(home, "Documents/saved-by-script");
        assertTrue(folder.mkdirs());
        File target = new File(folder, "scripted.cws");
        WorkspaceCommand command = new WorkspaceCommand();
        command.setParameters("save " + target.getAbsolutePath());

        command.execute();

        assertTrue("the script command wrote no workspace: " + command.getError(), target.isFile());
        assertTrue("the script command's save did not include the input files", workspace.getIncludeInput());
    }

    /** A Save Workspace dialog as the Save Workspace action makes it, on the event thread; its box read, then closed. */
    private static JCheckBox includeInputFilesBoxOfANewSaveDialog() throws Exception {
        AtomicReference<JCheckBox> box = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            SaveWorkspaceDialog dialog = new SaveWorkspaceDialog(home.getAbsolutePath());
            List<JCheckBox> boxes = new ArrayList<>();
            ModalDriver.find(dialog.getContentPane(), JCheckBox.class, boxes);
            for (JCheckBox b : boxes) {
                if ("Include input files".equals(b.getText())) {
                    box.set(b);
                }
            }
            assertTrue("the dialog's includeFiles() disagrees with its box",
                    box.get() == null || box.get().isSelected() == dialog.includeFiles());
            dialog.dispose();
        });
        assertNotNull("the dialog has no Include input files box", box.get());
        return box.get();
    }
}
