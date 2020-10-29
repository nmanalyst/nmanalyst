package cz.caver.core.controller;

import java.util.List;

/**
 *
 * @author Adam
 */
@FunctionalInterface
public interface ChunkListener<T> {
    
    void chunksAvailable(List<T> chunks);
    
}
