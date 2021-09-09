package cz.caver.nma;

import cz.caver.visualization.controllers.VisualizationEventListener;

/**
 *
 * @author pierreb
 */
public interface NMACombinationListener extends VisualizationEventListener {

    /**
     *
     * @param e
     */
    public void activeNMACombinationsChanged(NMACombinationEvent e);

    public void activeNMACombinationSetsChanged();

}
