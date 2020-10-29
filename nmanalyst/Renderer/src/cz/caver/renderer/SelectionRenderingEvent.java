package cz.caver.renderer;

import cz.caver.controller.selection.GlobalSelection;
import java.util.EventObject;

/**
 * Event related to selection rendering types change.
 */
public class SelectionRenderingEvent extends EventObject {

    /**
     * Rendering type, to which the occured event relates.
     */
    private SelectionRenderingType renderingType;
    /**
     * Related selection, to which the occured event relates.
     */
    private GlobalSelection selection;

    public SelectionRenderingEvent(Object source, GlobalSelection selection, SelectionRenderingType renderingType) {
        super(source);
        this.selection = selection;
        this.renderingType = renderingType;
    }

    /**
     * @return null if all active selections are involved, selection otherwise
     */
    public GlobalSelection getSelection() {
        return selection;
    }
    
    public SelectionRenderingType getRenderingType() {
        return renderingType;
    }
}
