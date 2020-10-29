package com.caversoft.structure.chemistry;

/**
 * Abstract type of chemistry data element.
 *
 * @author Vilém Šustr <author11@nmanalyst.invalid>
 */
public class ChemistryDataType {

    /**
     * Element unique number identifier.
     */
    protected int id;
    /**
     * Element identifier.
     */
    protected String identifier;

    public ChemistryDataType(int id, String identifier) {
        this.id = id;
        this.identifier = identifier;
    }

    public int getId() {
        return id;
    }

    public void setId(byte id) {
        this.id = id;
    }

    /**
     * Returns the identifier of the chemistry data element.
     *
     * @return identifier
     */
    public String getIdentifier() {
        return identifier;
    }

    /**
     * Sets the chemistry data element identifier.
     *
     * @param identifier
     */
    public void setIdentifier(String identifier) {
        this.identifier = identifier;
    }
}
