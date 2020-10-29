package com.caversoft.structure.controller;

import com.caversoft.structure.Structure;

/**
 * Interface for listening components to be able to listen and react to
 * structure lock changes.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public interface StructureLockListener {

    void structureLocked(Structure structure);

    void structureUnlocked(Structure structure);
}
