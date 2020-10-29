package cz.caver.core.controller;

/**
 *
 * @author Adam
 */
@FunctionalInterface
public interface ProgressListener {
    
    void progressChanged(int progress);
    
}
