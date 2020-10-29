package com.caversoft.core.utilities.switchmap;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation which generates a switch based {@link Map} implementation based on
 * the provided {@code resource}. Note, currently not used.
 * 
 * @author Adam Jurčík
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.FIELD)
public @interface SwitchMap {
    
    String resource();
    
}
