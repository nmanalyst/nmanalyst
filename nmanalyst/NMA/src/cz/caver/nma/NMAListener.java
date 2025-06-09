package cz.caver.nma;

import cz.caver.visualization.controllers.VisualizationEventListener;

/**
 * An example event listener interface.
 *
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public interface NMAListener extends VisualizationEventListener {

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

    public void nmaBatchProcessingComplete();
}
