package com.caversoft.loader;

import com.caversoft.loader.exception.StructureLoaderException;
import com.caversoft.structure.Structure;
import java.io.File;
import java.util.List;
import java.util.concurrent.Future;

/**
 * Represents a static structure loader for a single data file format.
 * <p>
 * TODO replace Future with Promise, remove add/remove*Listener methods
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface StructureLoader {

    /**
     * Loads given file and creates new structure(s).
     *
     * @param file
     * @return structure(s) that will be loaded
     */
    Future<List<Structure>> loadStructure(File file);
    
    // TODO comment
    List<Structure> loadStructureSync(File file) throws StructureLoaderException;
    
    boolean cancel();
    
    // TODO remove
    void addStructureLoaderListener(StructureLoaderListener l);
    
    // TODO remove
    void removeStructureLoaderListener(StructureLoaderListener l);
    
}
