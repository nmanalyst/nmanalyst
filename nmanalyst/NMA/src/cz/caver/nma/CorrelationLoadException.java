package cz.caver.nma;

/**
 * Why a correlation load ended without a heat map. Its message is for the user: it names the structure and the reason.
 */
public final class CorrelationLoadException extends Exception {

    /** How a load ended. */
    public enum Kind {
        /** The file could not be read, failed a check, or did not fit the memory: the user is told. */
        FAILED,
        /** The user cancelled it. */
        CANCELLED,
        /** A newer load or computation of the structure's correlations started, or the structure was removed. */
        STALE
    }

    private final Kind kind;

    public CorrelationLoadException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public CorrelationLoadException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }
}
