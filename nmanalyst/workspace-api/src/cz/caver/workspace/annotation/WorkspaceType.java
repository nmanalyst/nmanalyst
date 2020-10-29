package cz.caver.workspace.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Registration of a type for workspace. Every user type (a class, an interface
 * or an enum) which will be stored in workspace must be marked by this
 * annotation to provide its unique identifier.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface WorkspaceType {
    
    String uuid();
    
    String[] fieldOrder() default {};
    
}
