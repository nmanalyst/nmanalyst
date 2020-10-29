package com.caversoft.structure.controller;

import com.caversoft.structure.Structure;
import java.util.EventObject;
import java.util.List;

/**
 * Representation of an event related to controllable structure.
 */
public class StructuresEvent extends EventObject {

    /**
     * Structure, to which the ocured event relates.
     */
    private List<Structure> structures;

    public StructuresEvent(Object source, List<Structure> structures) {
        super(source);
        this.structures = structures;
    }

    public List<Structure> getStructures() {
        return structures;
    }
}
