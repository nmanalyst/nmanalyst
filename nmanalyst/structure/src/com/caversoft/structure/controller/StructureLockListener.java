package com.caversoft.structure.controller;

import com.caversoft.structure.Structure;

/**
 * Interface for listening components to be able to listen and react to
 * structure lock changes.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public interface StructureLockListener {

    void structureLocked(Structure structure);

    void structureUnlocked(Structure structure);
}
