package com.caversoft.structure;

import cz.visitlab.data.removable.RemovableData;

/**
 * Abstract element of a molecular structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @date $Id$
 */
public abstract class AbstractStructureElement extends RemovableData implements StructureElement {

    /**
     * Internal structure element ID, unique within one structure.
     */
    protected int id;

    public AbstractStructureElement() {
        id = 0;
    }

    @Override
    public int getId() {
        return id;
    }

    @Override
    public void setId(int id) {
        this.id = id;
    }
}
