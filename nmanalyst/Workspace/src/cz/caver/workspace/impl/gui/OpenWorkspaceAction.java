package cz.caver.workspace.impl.gui;

import com.caversoft.configuration.Configuration;
import com.caversoft.core.utilities.file.FileUtilities;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import javax.swing.JFileChooser;
import org.openide.awt.*;
import org.openide.util.*;

/**
 * Open workspace action.
 */
@ActionID(category = "File", id = "cz.caver.workspace.gui.OpenWorkspaceAction")
@ActionRegistration(iconBase = "cz/caver/workspace/impl/gui/workspace_load.png", displayName = "Load Workspace...")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 50),
    @ActionReference(path = "Toolbars/Workspace", position = 10)
})
public final class OpenWorkspaceAction implements ActionListener {

    private Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
    private WorkspaceControllerImpl workspaceController = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);
    private String pathToLoadWorkspace = null;

    @Override
    public void actionPerformed(ActionEvent e) {
        JFileChooser fc = new JFileChooser(
                (String) (pathToLoadWorkspace == null ? configuration.getParameter(WorkspaceController.PARAM_WORKSPACE_DIR) : pathToLoadWorkspace));
        fc.setDialogTitle("Open Workspace File");
        fc.setFileFilter(FileUtilities.CWSFileNameExtensionFilter);
        fc.setMultiSelectionEnabled(false);

        int result = fc.showOpenDialog(null);
        if (result != JFileChooser.APPROVE_OPTION) {
            return;
        }

        pathToLoadWorkspace = fc.getCurrentDirectory().getAbsolutePath();
        File workspaceFile = fc.getSelectedFile();
        workspaceController.loadAsync(workspaceFile);
    }
    
}
