package cz.caver.renderer.batch;

/**
 * Batch overflow exception.
 */
public class BatchOverflowException extends RuntimeException {
    
    private String message;

    public BatchOverflowException() {
        message = "batch overflow";
    }

    public BatchOverflowException(String message) {
        this.message = message;
    }
    
}
