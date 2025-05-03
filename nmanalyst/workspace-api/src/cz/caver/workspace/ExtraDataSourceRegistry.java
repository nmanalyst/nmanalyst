/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.workspace;

/**
 *
 * @author Pierre
 */
import java.io.File;
import java.util.Map;
import java.util.Optional;

/**
 * Service interface for registering the definitive source file paths (e.g.,
 * PDB, topology) found within the workspace 'extra' data section. This allows
 * LoaderController to prioritize using these extracted files.
 */
public interface ExtraDataSourceRegistry {

    /**
     * Registers the definitive source files found during extra data processing.
     *
     * @param sourceMap A map where the key is the structure name (derived from
     * the filename within the extra archive) and the value is the File object
     * representing the final path of that source file (likely after being moved
     * to an import directory).
     */
    void registerExtraSources(Map<String, File> sourceMap);

    /**
     * Retrieves the registered source file for a given structure name.
     *
     * @param structureName The name of the structure.
     * @return An Optional containing the File if registered, empty otherwise.
     */
    Optional<File> getRegisteredExtraSource(String structureName);

    /**
     * Clears the registry, typically called at the start of a new load process.
     */
    void clearRegistry();
}
