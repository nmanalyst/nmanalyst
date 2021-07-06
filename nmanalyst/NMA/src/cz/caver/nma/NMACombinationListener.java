/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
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
