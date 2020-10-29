package cz.caver.workspace.impl;

import com.caversoft.configuration.Configuration;
import com.caversoft.console.Console;
import cz.caver.workspace.WorkspaceController;
import cz.caver.workspace.impl.command.ExitCommand;
import cz.caver.workspace.impl.command.WorkspaceCommand;
import java.io.File;
import javax.swing.JOptionPane;
import org.openide.modules.ModuleInstall;
import org.openide.util.Lookup;
import org.openide.windows.WindowManager;

/**
 * TODO comment
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class Installer extends ModuleInstall {

    /**
     * Workspace directory name.
     */
    private static final String WORKSPACE_DIR = "workspace";
    /**
     * Workspace controller.
     */
    private WorkspaceControllerImpl workspaceController = Lookup.getDefault().lookup(WorkspaceControllerImpl.class);

    @Override
    public void restored() {
        super.restored();
        
        // default workspaces directory is set
        Configuration c = Lookup.getDefault().lookup(Configuration.class);
        
        String caverHome = (String )c.getParameter(Configuration.PARAM_CAVER_HOME_DIR);
        c.introduceParameter(WorkspaceController.PARAM_WORKSPACE_DIR, new File(caverHome, WORKSPACE_DIR).getPath());
        
        // checks, whether workspace folder exists and creates it if necessary
        File dir = new File((String) c.getParameter(WorkspaceController.PARAM_WORKSPACE_DIR));
        if (!dir.exists()) {
            dir.mkdir();
        }
        
        // register console commands
        Console console = Lookup.getDefault().lookup(Console.class);
        console.addCommand(new WorkspaceCommand());  
        console.addCommand(new ExitCommand());
        
        // init workspace
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            // run the initialization on worker thread to make the GUI start faster
            Thread t = new Thread(workspaceController::initWorkspace);
            t.start();
        });
    }

    @Override
    public boolean closing() {
        if (workspaceController.isSaveInProgress()) {
            JOptionPane.showMessageDialog(null, "Saving is still in progress. Please wait for operation to complete.", "Warning", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        return true;
    }
    
}
