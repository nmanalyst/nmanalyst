package com.caversoft.loader;

import java.io.IOException;

/**
 * Format exception can be thrown by a loader when the format of the data is
 * wrong or corrupted.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class FormatException extends IOException {

    public FormatException() {
    }

    public FormatException(String message) {
        super(message);
    }

    public FormatException(String message, Throwable cause) {
        super(message, cause);
    }

    public FormatException(Throwable cause) {
        super(cause);
    }
    
}
