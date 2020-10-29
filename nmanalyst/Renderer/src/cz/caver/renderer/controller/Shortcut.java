package cz.caver.renderer.controller;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 *
 * @author Adam
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
public @interface Shortcut {
    
    /**
     * Shortcut key codes.
     * 
     * @return key codes.
     */
    int[] value() default {};
    
}
