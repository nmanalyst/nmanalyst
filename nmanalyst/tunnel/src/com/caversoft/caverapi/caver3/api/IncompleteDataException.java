package com.caversoft.caverapi.caver3.api;

/**
 * Indicates that incomplete data were provided to a CAVER 3 calculation.
 * 
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class IncompleteDataException extends Exception {

    public IncompleteDataException() {
        // nothing
    }

    public IncompleteDataException(String message) {
        super(message);
    }
    
}
