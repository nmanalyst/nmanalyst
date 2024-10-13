/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import cz.visitlab.core.events.IGenericEventListener;

/**
 *
 * @author Guest
 */
public interface NMAActiveChainListener extends IGenericEventListener {

    /**
     * Invoked when correlation threshold is changed via controller.
     */
    public void onNMAActiveChainChanged();
    
    public void onNMAActiveFluctuationsChainChanged();
}
