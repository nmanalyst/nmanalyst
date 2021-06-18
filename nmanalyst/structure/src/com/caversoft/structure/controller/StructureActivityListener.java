package com.caversoft.structure.controller;

import com.caversoft.structure.Structure;
import java.util.List;

/**
 * Interface representing a component which is able to listen and react to
 * structure(s) activity events. <<interface>>
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface StructureActivityListener {

    /**
     * Represents a reaction on an active structure(s) addition.
     *
     * @param structures added active structure(s)
     */
    void activeStructuresAdded(List<Structure> structures);

    /**
     * Represents a reaction on an active structure(s) removal.
     *
     * @param structures removed active structure(s)
     */
    void activeStructuresRemoved(List<Structure> structures);
}
