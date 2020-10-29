package cz.caver.renderer.renderable;

import java.util.EventListener;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface RenderableChannelStateListener extends EventListener {

    /**
     * Event that is fired when renderable is shown or hidden.
     * @param visible 
     */
    void visibleChanged(boolean visible);
    
}
