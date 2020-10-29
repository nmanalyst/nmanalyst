package cz.caver.workspace.annotation;

import cz.caver.workspace.Priority;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Registration of a component to workspace. When a component implements 
 * {@link cz.caver.workspace.WorkspaceListener} its data can be saved to and
 * loaded from workspace.
 * <p>
 * TODO change dependencies to depends and provides on specific classes
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface WorkspaceMember {
    
    String uuid();
    
    String[] dependecies() default {};
    
    Priority priority() default Priority.NORMAL;
    
}
