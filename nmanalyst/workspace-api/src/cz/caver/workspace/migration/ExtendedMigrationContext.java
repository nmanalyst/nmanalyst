package cz.caver.workspace.migration;

import java.util.List;
import java.util.UUID;

/**
 * TODO JavaDoc
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface ExtendedMigrationContext extends MigrationContext {
    
    /**
     * TODO JavaDoc
     * 
     * @param uuid
     * 
     * @return 
     */
    List<NodeInfo> getNodes(UUID uuid);
    
    /**
     * TODO JavaDoc
     * 
     * @param node
     * 
     * @return 
     */
    NodeReader getNodeAsReader(NodeInfo node);
    
}
