/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

/**
 *
 * @author Pierre
 */
public interface NMATrajectoryListener<IDType> {
    
    /**
     * Reaction to finish of NMATrajectory. 
     * 
     * @param event Event that contains generated surface mesh, pointer to
     * structure on which the surface was calculated and info required for coloring
     */
    void trajectoryFinished(NMATrajectoryEvent<IDType> event);
    
}