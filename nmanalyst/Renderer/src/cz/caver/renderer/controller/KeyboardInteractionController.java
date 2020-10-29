package cz.caver.renderer.controller;

import java.awt.event.KeyEvent;

/**
 * This component enables interaction with 3D objects. When installed by
 * {@link InteractionManager}, the controller will listen to key events of the
 * 3D display component.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface KeyboardInteractionController extends InteractionController {
    
    /**
     * Invoked when a key has been pressed. See the class description for
     * {@link KeyEvent} for a definition of a key pressed event.
     * 
     * @param e key event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean keyPressed(KeyEvent e);
    
    /**
     * Invoked when a key has been released. See the class description for
     * {@link KeyEvent} for a definition of a key pressed event.
     * 
     * @param e key event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean keyReleased(KeyEvent e);
    
}
