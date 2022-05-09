/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.model;

import com.caversoft.structure.Structure;

/**
 *
 * @author Pierre
 */
public class NMATrajectoryEvent<IDType> {

    private NMATrajectoryGenerator<IDType> parent;
    //private Mesh surfaceMesh;
    private Structure structure;
    private IDType identifier;
    private boolean canceled;

    public NMATrajectoryEvent(NMATrajectoryGenerator<IDType> parent, Structure structure,/*Mesh surfaceMesh,*/ IDType identifier, boolean canceled) {
        this.parent = parent;
        //this.surfaceMesh = surfaceMesh;
        this.structure = structure;
        this.canceled = canceled;
    }

    public Structure getStructure() {
        return structure;
    }
    
    public NMATrajectoryGenerator<IDType> getParent() {
        return parent;
    }

    public IDType getIdentifier() {
        return identifier;
    }

    public boolean isCanceled() {
        return canceled;
    }
}
