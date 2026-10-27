package cz.caver.workspace.impl.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.file.FileUtilities;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JOptionPane;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.progress.ProgressHandleFactory;
import org.openide.LifecycleManager;
import org.openide.awt.*;
import org.openide.util.*;

/**
 * Workspace save action.
 */
@ActionID(category = "File", id = "cz.caver.workspace.gui.SaveWorkspaceAction")
@ActionRegistration(iconBase = "cz/caver/workspace/impl/gui/workspace_save.png", displayName = "Save Workspace...")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 60, separatorAfter = 70),
    @ActionReference(path = "Toolbars/Workspace", position = 20)
})
public final class SaveWorkspaceAction implements ActionListener {

    private WorkspaceControllerImpl workspaceController = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    
    private File workspaceFile = null;
    private String pathToSaveWorkspace = null;
    
    private static final RequestProcessor rp = new RequestProcessor("CA-Workspace-Save", 1, true);
    private RequestProcessor.Task task = null;

    @Override
    public void actionPerformed(ActionEvent e) {
        String command = e == null ? "" : e.getActionCommand();
        SaveWorkspaceDialog dlg = new SaveWorkspaceDialog(
                (String) (pathToSaveWorkspace == null ? configuration.getParameter(WorkspaceController.PARAM_WORKSPACE_DIR) : pathToSaveWorkspace));

        boolean chosen = false;
        while (!chosen) {
            dlg.setVisible(true);

            int result = dlg.getReturnStatus();
            if (result != SaveWorkspaceDialog.RET_OK) {
                return;
            }

            pathToSaveWorkspace = dlg.getCurrentDirectory().getAbsolutePath();
            workspaceFile = dlg.getSelectedFile();

            // check if the file already exists
            chosen = true;
            if (!FileUtilities.rewriteFileConfirm(workspaceFile)) {
                chosen = false;
            }
        }

        // progress handle for the workspace saving thread is created
        ProgressHandle ph = ProgressHandleFactory.createHandle(
                "Saving workspace to file " + workspaceFile.getPath() + "...", this::cancelTask);

        // create workspace saving work unit; whether the save succeeded is read by the listener below
        AtomicBoolean succeeded = new AtomicBoolean(false);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        Runnable r = () -> {
            ph.start();
            if (workspaceController.save(workspaceFile, dlg.includeFiles(), true)) {
                succeeded.set(true);
            } else if (workspaceController.isLastSaveCancelled()) {
                // the user cancelled it in the save's own question: no second message
                cancelled.set(true);
            } else {
                JOptionPane.showMessageDialog(dlg, "Saving of workspace to file " + workspaceFile.getPath() + " failed."
                        + (command.equals("terminate") ? " The application stays open." : ""));
            }
        };

        task = rp.create(r);
        task.addTaskListener(t -> {
            if (succeeded.get()) {
                StatusDisplayer.getDefault().setStatusText("Workspace saved to file " + workspaceFile.getPath() + ".");
                workspaceController.setSaved(true);
                if (command.equals("terminate")) {
                    LifecycleManager.getDefault().exit();
                }
            } else if (cancelled.get()) {
                // a cancelled save leaves the workspace unsaved, and the application open
                StatusDisplayer.getDefault().setStatusText("Saving of workspace to file " + workspaceFile.getPath() + " was cancelled.");
            } else {
                // a failed save leaves the workspace unsaved, and the application open
                StatusDisplayer.getDefault().setStatusText("Saving of workspace to file " + workspaceFile.getPath() + " failed.");
            }
            ph.finish();
        });

        // start the task
        task.schedule(0);
    }

    private boolean cancelTask() {
        if (task == null) {
            return false;
        }
        return task.cancel();
    }
    
}
