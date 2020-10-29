package cz.caver.workspace.migration;

/**
 *
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class MigrationException extends Exception {

    /**
     * Creates a new instance of
     * <code>MigrationException</code> without detail message.
     */
    public MigrationException() {
    }

    public MigrationException(Throwable cause) {
        super(cause);
    }
    
    /**
     * Constructs an instance of
     * <code>MigrationException</code> with the specified detail message.
     *
     * @param message the detail message.
     */
    public MigrationException(String message) {
        super(message);
    }
    
}
