package cz.caver.workspace;

import java.io.File;
import java.io.IOException;

/**
 * This interface enables to hide implementation details of workspace controller
 * from other modules than the {@code Workspace} module.
 * <p>
 * TODO comment methods
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface WorkspaceController {

    static final String PARAM_WORKSPACE_DIR = "WORKSPACE_DIR";
    
    void addWorkspaceListener(WorkspaceListener listener);
    
    void addWorkspaceDataListener(WorkspaceDataListener listener);

    void addWorkspaceStateListener(WorkspaceStateListener listener);

    void removeWorkspaceListener(WorkspaceListener listener);
    
    void removeWorkspaceStateListener(WorkspaceStateListener listener);

    void removeWorkspaceDataListener(WorkspaceDataListener listener);
    
    File getCaverHomeFolder();

    boolean getIncludeInput();

    File createTempDirectory(String prefix) throws IOException;
    
    File getTempFolder();

    File getTempDataFolder();
    
    boolean isSaveInProgress();

    void setStructuresModified(boolean structuresModified);

    boolean structuresModified();

    boolean checkWorkspaceSave();

    boolean isSaved();
    
    void setSaved(boolean saved);
    
}
