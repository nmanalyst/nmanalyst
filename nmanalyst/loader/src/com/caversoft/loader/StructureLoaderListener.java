package com.caversoft.loader;

import java.util.EventListener;

/**
 * Enables decoupling structure loading and GUI updating code.
 * 
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public interface StructureLoaderListener extends EventListener {
    
    void structureLoaded(StructureLoaderEvent e);
    
    void structureLoadingFailed(StructureLoaderEvent e);
    
}
