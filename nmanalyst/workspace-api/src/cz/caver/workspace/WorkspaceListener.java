package cz.caver.workspace;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 *
 * Each Controller which intents to save/load its data should implement this
 * interface to be able to save/restore it after current session is closed.
 *
 * @date $Id: WorkspaceListener.java 1468 2014-04-15 14:08:01Z xjurc $
 */
public interface WorkspaceListener {

    public Object save(SaveContext context) throws Exception;

    public void load(Object data, LoadContext context) throws Exception;
    
}
