package cz.caver.renderer.controller;

import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

/**
 * This component enables interaction with 3D objects. When installed by
 * {@link InteractionManager}, the controller will listen to mouse events of the
 * 3D display component.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface MouseInteractionController extends InteractionController {
    
    /**
     * Invoked when the mouse button has been clicked (pressed and released).
     * 
     * @param e mouse event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean mouseClicked(MouseEvent e);
    
    /**
     * Invoked when a mouse button has been pressed. 
     * 
     * @param e mouse event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean mousePressed(MouseEvent e);
    
    /**
     * Invoked when a mouse button has been released.
     * 
     * @param e mouse event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean mouseReleased(MouseEvent e);
    
    /**
     * Invoked when a mouse button is pressed and then dragged.
     * 
     * @param e mouse event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean mouseDragged(MouseEvent e);
    
    /**
     * Invoked when the mouse cursor has been moved but no buttons have been
     * pushed.
     * 
     * @param e mouse event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean mouseMoved(MouseEvent e);
    
    /**
     * Invoked when the mouse wheel is rotated.
     * 
     * @param e mouse wheel event
     * 
     * @return {@code true} if the display should be refreshed, {@code false}
     * otherwise
     */
    boolean mouseWheelMoved(MouseWheelEvent e);
    
}
