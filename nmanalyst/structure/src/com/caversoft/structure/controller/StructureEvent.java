package com.caversoft.structure.controller;

import com.caversoft.structure.Structure;
import java.util.EventObject;

/**
 * Representation of an event related to controllable structure.
 */
public class StructureEvent extends EventObject {

    /**
     * Structure, to which the occurred event relates.
     */
    private final Structure structure;
    /**
     * Indicates whether the event represents a secondary structure change.
     */
    private final boolean secondaryStructure;
    
    public StructureEvent(Object source, Structure structure) {
        this(source, structure, false);
    }
    
    public StructureEvent(Object source, Structure structure, boolean secondaryStructure) {
        super(source);
        this.structure = structure;
        this.secondaryStructure = secondaryStructure;
    }

    public Structure getStructure() {
        return structure;
    }

    public boolean isSecondaryStructure() {
        return secondaryStructure;
    }
    
}
