/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.renderer;

import cz.caver.core.events.IGenericEventListener;

/**
 *
 * @author pierreb
 */
public interface NMAVoronoiListener extends IGenericEventListener{
    
    public void onVoronoiDiagramComputed();
}
