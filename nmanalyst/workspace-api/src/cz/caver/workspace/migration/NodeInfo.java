package cz.caver.workspace.migration;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface NodeInfo {
    
    int getOffset();
    
    int getLength();
    
    long getId();
    
    long getReference();
    
    boolean isObject();
    
    boolean isReference();
    
    Type getType();
    
}
