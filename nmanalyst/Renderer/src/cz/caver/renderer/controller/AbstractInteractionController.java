package cz.caver.renderer.controller;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

/**
 * Common implementation of keyboard and mouse {@link InteractionController}-s.
 *
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public abstract class AbstractInteractionController implements KeyboardInteractionController,
        MouseInteractionController {
    
    /**
     * Whether the controller is active or not.
     */
    private boolean active = false;
    
    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isActive() {
        return active;
    }
    
    /**
     * Marks the interaction as active and indicates that the display should be
     * refreshed. When an interaction is active and installed within the
     * {@link InteractionManager}, it will not be uninstalled until the
     * interaction finishes.
     * 
     * @return always {@code true} as the interaction is in progress
     */
    protected boolean doContinue() {
        active = true;
        return true;
    }
    
    /**
     * Ends processing of the input without modifying the activity state of the
     * interaction. This method is useful when the controller is not interested
     * in the event.
     * 
     * @return always {@code false} as the controller is not interested in the
     * event
     */
    protected boolean noop() {
        return false;
    }
    
    /**
     * Marks the interaction as inactive and indicates that the interaction has
     * finished.
     * 
     * @return always {@code false} as the interaction already finished
     */
    protected boolean finish() {
        active = false;
        return true;
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void installed() {
        // empty implementation
    }
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void unistalled() {
        // empty implementation
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean keyPressed(KeyEvent e) {
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean keyReleased(KeyEvent e) {
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean mouseClicked(MouseEvent e) {
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean mousePressed(MouseEvent e) {        
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean mouseReleased(MouseEvent e) {
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean mouseDragged(MouseEvent e) {
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean mouseMoved(MouseEvent e) {
        return noop();
    }
    
    /**
     * {@inheritDoc}
     * <p>
     * This default implementation does nothing.
     */
    @Override
    public boolean mouseWheelMoved(MouseWheelEvent e) {
        return noop();
    }
    
}
