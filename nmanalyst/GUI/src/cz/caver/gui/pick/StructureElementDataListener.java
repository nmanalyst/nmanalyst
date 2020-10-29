package cz.caver.gui.pick;

import java.util.EventListener;
import java.util.EventObject;

/**
 * TODO comment
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public interface StructureElementDataListener extends EventListener {
    
    /**
     * Called when structure element was set. The event contains structure
     * element or {@code null} if no element was set.
     * 
     * @param e event
     */
    void structureElementChanged(EventObject e);
    
}
