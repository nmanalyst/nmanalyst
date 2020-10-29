package cz.caver.workspace;

import java.io.File;
import java.util.List;

/**
 * @author Martin Bezděka <author15@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface WorkspaceDataListener {

    /**
     * Returns a list of files per structure that will be compressed and saved
     * to the workspace file. The returned files will be stored in a directory
     * dedicated to the implementing class.
     * <p>
     * TODO think about changing return type to something simillar to Set<FileTree>
     * 
     * @param saveInputData if {@code true} the input checkbox was selected in UI
     * 
     * @return
     * 
     * @throws Exception 
     */
    public List<List<File>> saveExtraData(boolean saveInputData) throws Exception;
    
    public void loadExtraData(File directory) throws Exception;
    
}
