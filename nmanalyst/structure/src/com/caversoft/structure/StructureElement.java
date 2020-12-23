package com.caversoft.structure;

/**
 * The basic interface that represents a general element of a molecular structure.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public interface StructureElement {

    /**
     * Gets element's internal ID.
     *
     * @return internal ID, unique within a single structure, contains no holes
     */
    int getId();

    /**
     * Sets element's internal ID.
     *
     * @param id internal ID
     */
    void setId(int id);

    /**
     * Gets element's related structure.
     *
     * @return structure to which the element belongs to.
     */
    Structure getStructure();
}
