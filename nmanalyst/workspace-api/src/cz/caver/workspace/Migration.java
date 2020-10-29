package cz.caver.workspace;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import cz.caver.workspace.migration.MigrationContext;
import cz.caver.workspace.migration.MigrationException;

/**
 * This interface defines the signature of a migration method.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
@FunctionalInterface
public interface Migration {

    /**
     * Performs a migration on {@code source}. The migrated data will be written
     * to {@code destination}.
     * 
     * @param source source
     * @param destination destination
     * @param mc migration context which provides basic migration functionality
     * 
     * @throws MigrationException when a migration fails
     */
    void migrate(
            HierarchicalStreamReader source,
            HierarchicalStreamWriter destination,
            MigrationContext mc) throws MigrationException;
    
}
