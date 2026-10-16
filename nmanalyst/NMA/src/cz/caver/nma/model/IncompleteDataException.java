package cz.caver.nma.model;

/**
 * Thrown when a normal-mode input, a mode file, an eigenvalue list or a saved NMA result, lacks data the
 * computation or the reader needs; the message says what is missing.
 *
 * <p>NMA's own checked exception. NMA used the tunnel module's class of the same name until NMA stopped
 * depending on CAVER's code; callers and messages are unchanged.</p>
 */
public class IncompleteDataException extends Exception {

    public IncompleteDataException() {
    }

    public IncompleteDataException(String message) {
        super(message);
    }
}
