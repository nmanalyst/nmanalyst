package cz.caver.renderer.controller;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import net.java.sezpoz.Indexable;

/**
 * Registers the annotated class as a keyboard interaction controller within the
 * {@link InteractionManager}.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.TYPE)
@Indexable(type = KeyboardInteractionController.class)
public @interface KeyboardController {
    
    /**
     * Shortcuts.
     * 
     * @return shortcuts.
     */
    Shortcut[] value();
    
}
