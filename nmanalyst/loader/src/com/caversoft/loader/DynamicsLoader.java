package com.caversoft.loader;

import com.caversoft.loader.exception.StructureLoaderException;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.Future;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 * @author Jan Byška <author01@nmanalyst.invalid>
 */
public interface DynamicsLoader extends StructureLoader, AutoCloseable {

    /**
     * Loads a dynamic structure from a single file. <b>Currently supported only
     * for PDB files.</b>
     * 
     * @param file
     * @param snapshotLimit
     * @return 
     */
    Future<DynamicsResult> loadDynamics(File file, int snapshotLimit);
    
    DynamicsResult loadDynamicsSync(File file, int snapshotLimit)
            throws StructureLoaderException;
    
    /**
     * Loads a dynamic structure from a topology file and a set of trajectory files.
     *
     * @param topology              A file containing structure topology.
     * @param trajectoryFiles       One or more files containing trajectory data.
     * @param snapshotLimit         A maximum number of loaded snapshots; if -1, no limit is set.
     * @return                      A loaded structure.
     */
    Future<DynamicsResult> loadDynamics(File topology, File[] trajectoryFiles, int snapshotLimit);

    DynamicsResult loadDynamicsSync(File topology, File[] trajectoryFiles, int snapshotLimit)
            throws StructureLoaderException;

    /**
     * Prevents [try] auto-closeable warning in NetBeans.
     *
     * @throws IOException
     */
    @Override
    void close() throws IOException;

}
