package cz.caver.workspace.migration;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface Referable {
    
    Object getReference();
    
    void setReference(Object reference);
    
}
