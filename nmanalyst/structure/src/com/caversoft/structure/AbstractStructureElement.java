package com.caversoft.structure;

/**
 * Abstract element of a molecular structure.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 * @date $Id$
 */
public abstract class AbstractStructureElement implements StructureElement {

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
