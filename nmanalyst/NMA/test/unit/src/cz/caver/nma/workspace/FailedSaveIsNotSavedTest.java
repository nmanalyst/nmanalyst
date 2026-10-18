package cz.caver.nma.workspace;

import cz.caver.workspace.WorkspaceStateListener;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import cz.caver.workspace.impl.gui.SaveWorkspaceAction;
import java.awt.Dialog;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.LifecycleManager;
import org.openide.awt.StatusDisplayer;

/**
 * A save that fails is not reported as saved: no "Workspace saved" status, the workspace stays unsaved, and when the
 * quit question asked for the save the application does not quit.
 *
 * <p>The real Save Workspace action, its real dialog filled and confirmed as a user would, and the real workspace
 * controller writing into a folder of the test's own home. The save fails for real: the folder is made unwritable as
 * the save starts (after the dialog checked it), as when a removable or network folder goes away. The application's
 * exit is the one stand-in: a lifecycle manager that records the request instead of ending the test's JVM.</p>
 */
public class FailedSaveIsNotSavedTest {

    /** Records exit requests instead of ending the JVM. */
    public static final class RecordingLifecycleManager extends LifecycleManager {

        static final AtomicInteger EXITS = new AtomicInteger();

        @Override
        public void saveAll() {
        }

        @Override
        public void exit() {
            EXITS.incrementAndGet();
        }
    }

    private static WorkspaceControllerImpl workspace;
    private static File home;
    private File folder;
    private File target;
    private WorkspaceStateListener lockOnSave;
    private final AtomicBoolean madeUnwritable = new AtomicBoolean();

    @BeforeClass
    public static void installTheWorkspaceController() throws Exception {
        home = TestWorkspace.install(RecordingLifecycleManager.class);
        workspace = TestWorkspace.controller();
        assertTrue("the exit is not the recording one", LifecycleManager.getDefault() instanceof RecordingLifecycleManager);
    }

    @Before
    public void aFolderThatGoesAwayWhenTheSaveStarts() throws Exception {
        folder = Files.createTempDirectory(home.toPath(), "Documents-saved").toFile();
        target = new File(folder, "review.cws");
        AtomicBoolean once = new AtomicBoolean();
        lockOnSave = new WorkspaceStateListener() {
            @Override
            public void onWorkspaceSaveStarted() {
                // an assertion here would end the save's own thread; the result is checked by the test
                if (once.compareAndSet(false, true)) {
                    madeUnwritable.set(folder.setWritable(false, false));
                }
            }

            @Override
            public void onWorkspaceSaveFinished() {
            }

            @Override
            public void onWorkspaceLoadStarted() {
            }

            @Override
            public void onWorkspaceLoadFinished() {
            }
        };
        workspace.addWorkspaceStateListener(lockOnSave);
        workspace.setSaved(false);
        RecordingLifecycleManager.EXITS.set(0);
        StatusDisplayer.getDefault().setStatusText("");
    }

    @After
    public void putTheFolderBack() throws Exception {
        workspace.removeWorkspaceStateListener(lockOnSave);
        folder.setWritable(true, false);
        ModalDriver.closeAll();
    }

    @Test
    public void aSaveThatFailsLeavesTheWorkspaceUnsavedAndSaysSo() throws Exception {
        SaveWorkspaceAction action = new SaveWorkspaceAction();
        SwingUtilities.invokeLater(() -> action.actionPerformed(null));

        saveThroughTheDialogAndAcknowledgeTheFailure();

        assertTrue("the status never named the target", ModalDriver.waitUntil(
                () -> StatusDisplayer.getDefault().getStatusText().contains(target.getPath())));
        String status = StatusDisplayer.getDefault().getStatusText();
        assertFalse("the status reports the failed save as saved: " + status, status.startsWith("Workspace saved"));
        assertFalse("the failed save marked the workspace saved", workspace.isSaved());
        assertFalse("no workspace file should exist", target.exists());
    }

    @Test
    public void theQuitQuestionsSaveThatFailsLeavesTheApplicationOpen() throws Exception {
        boolean[] closing = {true};
        SwingUtilities.invokeLater(() -> closing[0] = workspace.checkWorkspaceSave());
        Dialog question = ModalDriver.waitForText("Do you want to save workspace before closing?");
        ModalDriver.press(question, "Yes");

        saveThroughTheDialogAndAcknowledgeTheFailure();

        assertTrue("the status never named the target", ModalDriver.waitUntil(
                () -> StatusDisplayer.getDefault().getStatusText().contains(target.getPath())));
        // the listener that would quit runs after the status; give it the time the status took
        Thread.sleep(500);
        assertEquals("the application was asked to quit after the failed save", 0, RecordingLifecycleManager.EXITS.get());
        assertFalse("the quit question let the application close", closing[0]);
        assertFalse("the failed save marked the workspace saved", workspace.isSaved());
    }

    /** As a user: the target typed, Save pressed, then the failure message acknowledged. */
    private void saveThroughTheDialogAndAcknowledgeTheFailure() throws Exception {
        Dialog save = ModalDriver.waitForTitle("Save Workspace File");
        ModalDriver.type(save, target.getAbsolutePath());
        ModalDriver.press(save, "Save");
        Dialog failure = ModalDriver.waitForText("failed");
        assertTrue("the folder could not be made unwritable as the save started", madeUnwritable.get());
        ModalDriver.press(failure, "OK");
    }
}
