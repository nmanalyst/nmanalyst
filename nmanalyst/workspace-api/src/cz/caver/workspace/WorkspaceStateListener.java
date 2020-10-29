package cz.caver.workspace;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 *
 * Each Controller which intents to get state of loading/saving should implement this
 * interface.
 *
 * @date $Id$
 */
public interface WorkspaceStateListener {

    public void onWorkspaceSaveStarted();

    public void onWorkspaceSaveFinished();

    public void onWorkspaceLoadStarted();

    public void onWorkspaceLoadFinished();
}
