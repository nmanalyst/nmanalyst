package com.caversoft.structure.controller;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import java.util.List;

/**
 * Interface representing a component which is able to listen and react to
 * structure changes.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface StructureModificationListener {

    /**
     * Represents a reaction on structure element(s) addition.
     *
     * @param structure related structure
     * @param addedElements added elements
     */
    void structureElementsAdded(Structure structure, List<? extends StructureElement> addedElements);

    /**
     * Represents a reaction on structure element(s) removal.
     *
     * @param structure related structure
     * @param removedElements removed elements
     */
    void structureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements);
    
}
