package cz.caver.workspace.migration;

/**
 * TODO comment
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface SystemType extends Type {
    
    Class<?> getType();
    
    boolean isColor();
    
}
