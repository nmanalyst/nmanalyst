package cz.caver.workspace.migration;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class MigrationNotFoundException extends MigrationException {

    /**
     * Constructs an instance of
     * <code>MigrationNotFoundException</code> with the specified detail
     * message.
     *
     * @param typeName type name of migrated type.
     * @param from version.
     */
    public MigrationNotFoundException(String typeName, int from) {
        super(typeName + " (from: " + from + ")");
    }
    
}
