package com.caversoft.loader;

import com.caversoft.structure.Structure;

/**
 * This class contains loaded dynamics and additional info from loading such as
 * original number of atoms in topology.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class DynamicsResult {
    
    private Structure structure;
    private int topologyAtoms;
    private int trajectoryAtoms;

    public DynamicsResult(Structure structure) {
        this(structure, structure.getAtomCount(), structure.getAtomCount());
    }
    
    public DynamicsResult(Structure structure, int topologyAtoms, int trajectoryAtoms) {
        this.structure = structure;
        this.topologyAtoms = topologyAtoms;
        this.trajectoryAtoms = trajectoryAtoms;
    }

    public Structure getStructure() {
        return structure;
    }

    public int getTopologyAtoms() {
        return topologyAtoms;
    }

    public int getTrajectoryAtoms() {
        return trajectoryAtoms;
    }
    
}
