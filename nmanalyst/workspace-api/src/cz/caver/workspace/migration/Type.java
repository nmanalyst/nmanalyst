package cz.caver.workspace.migration;

/**
 * TODO comment
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface Type {

    boolean isSystem();
    
    boolean isWorkspace();
    
    boolean isArray();
    
    boolean isEnum();
    
    boolean isInterface();
    
    boolean isClass();
    
    String getName();
    
}
