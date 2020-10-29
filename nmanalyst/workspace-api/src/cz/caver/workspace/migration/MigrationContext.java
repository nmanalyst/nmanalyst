package cz.caver.workspace.migration;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface MigrationContext {
    
    /**
     * Gets type of the node which is currently read by a migration. The method
     * can also be used to retrieve the type of a child node.
     * 
     * @return type
     */
    Type getSerializedType();
    
    /**
     * Gets type of the node which is required to be written by a migration. The
     * method can only be used to retrieve the type of the node that is beeing
     * migrated.
     * TODO: enable to retrieve types of children nodes
     * 
     * @return type
     * @throws MigrationException can occur when a migration adding a new type
     * was not annotated properly with TypeAdded annotation.
     */
    Type getRequiredType() throws MigrationException;
    
    /**
     * Deeply copies the source node as the destination node. The migration will
     * be propagated to children.
     * 
     * @param source
     * @param destination
     * @throws MigrationException 
     */
    void copyNode(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException;
    
    /**
     * Copies atributes of the source node to the destination node.
     * 
     * @param reader
     * @param destination
     * @throws MigrationException 
     */
    void copyAttributes(HierarchicalStreamReader reader, HierarchicalStreamWriter destination)
            throws MigrationException;
    
    /**
     * Copies a value of the source node to the destintation node. The migration
     * will be propagated to the value.
     * 
     * @param reader
     * @param destination
     * @throws MigrationException 
     */
    void copyValue(HierarchicalStreamReader reader, HierarchicalStreamWriter destination)
            throws MigrationException;
    
    /**
     * Deeply copies current child from the source node to the destination node.
     * The migration will be propagated to the child.
     * 
     * @param source
     * @param destination
     * @throws MigrationException 
     */
    void copyChild(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException;
    
    /**
     * Deeply copies children from the source node to the destination node. The
     * migration will be propagated to the children.
     * 
     * @param source
     * @param destination
     * @throws MigrationException 
     */
    void copyChildren(HierarchicalStreamReader source, HierarchicalStreamWriter destination)
            throws MigrationException;
    
}
