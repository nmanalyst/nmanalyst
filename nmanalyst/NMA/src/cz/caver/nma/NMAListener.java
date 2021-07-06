package cz.caver.nma;

import cz.caver.visualization.controllers.VisualizationEventListener;
import java.awt.Color;

/**
 * An example event listener interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface NMAListener extends VisualizationEventListener {

    /**
     * An example event.
     *
     * @param color the new color
     */
    public void onExampleColorChangedEvent(Color color);

    public void nmaResultAdded(NMAEvent e);

    /**
     * When invoked the GUI will be refreshed.
     */
    public void nmaResultRemoved(NMAEvent e);

    /**
     * When invoked the GUI will be refreshed.
     */
    public void nmaRemoved(NMAEvent e);

    /**
     *
     * @param e
     */
    public void activeNMAsChanged(NMAEvent e);

    public void activeNMASetsChanged();

    public void refreshNMAResultEvent(NMAEvent e);

   
}
