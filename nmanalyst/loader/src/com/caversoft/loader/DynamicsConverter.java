package com.caversoft.loader;

import java.io.File;

/**
 * The interface is implemented by loaders that can load molecular dynamics
 * and support its conversion to a sequence of PDB files.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface DynamicsConverter {
    
    /**
     * Converts molecular dynamics to a series of PDB's. The conversion should be
     * done asynchronously and the implementation should handle possible errors
     * itself.
     *
     * @param topology
     * @param trajectoryFiles
     * @param dir
     */
    void convertDynamicsToPDBSequence(File topology, File[] trajectoryFiles, File dir);
    
}
