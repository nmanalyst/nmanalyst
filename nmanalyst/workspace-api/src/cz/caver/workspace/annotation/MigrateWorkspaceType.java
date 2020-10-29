package cz.caver.workspace.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.METHOD)
public @interface MigrateWorkspaceType {
    
    enum Kind {
        ADD, UPDATE /*, REMOVE*/
    }
    
    Kind kind();
    
    String typeUUID();
    
    Class<?> migrated();
    
}
