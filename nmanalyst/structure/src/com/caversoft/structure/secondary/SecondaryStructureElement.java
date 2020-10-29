package com.caversoft.structure.secondary;

/**
 * Representation of a single element of secondary structure.
 */
public class SecondaryStructureElement {

    /**
     * ID of the starting residue of the secondary structure element.
     */
    private int startIndex;
    /**
     * ID of the end residue of the secondary structure element.
     */
    private int endIndex;
    /**
     * Type of the element.
     */
    private SecondaryStructureElementType type;
    /**
     * Family of the element type.
     */
    private SecondaryStructureTypeFamily typeFamily;

    /**
     * Creates a new secondary structure.
     *
     * @param startIndex
     * @param endIndex
     */
    public SecondaryStructureElement(int startIndex, int endIndex) {
        this.startIndex = startIndex;
        this.endIndex = endIndex;
    }

    public int getStartIndex() {
        return this.startIndex;
    }

    /**
     * Sets the starting index of the secondary structure.
     *
     * @param startIndex starting residue ID
     */
    public void setStartIndex(int startIndex) {
        this.startIndex = startIndex;
    }

    public int getEndIndex() {
        return this.endIndex;
    }

    /**
     * Sets the end index of the secondary structure.
     *
     * @param endIndex end residue ID
     */
    public void setEndIndex(int endIndex) {
        this.endIndex = endIndex;
    }

    /**
     * Returns the exact type of secondary structure.
     *
     * @return secondary structure type
     */
    public SecondaryStructureElementType getType() {
        return type;
    }

    /**
     * Sets the exact type of the secondary structure element.
     *
     * @param type secondary structure type
     */
    public void setType(SecondaryStructureElementType type) {
        this.type = type;
    }

    /**
     * Returns the type family of the secondary structure element.
     *
     * @return type of secondary structure family
     */
    public SecondaryStructureTypeFamily getTypeFamily() {
        return typeFamily;
    }

    /**
     * Sets the type family of the secondary structure element.
     *
     * @param family type of secondary structure family
     */
    public void setTypeFamily(SecondaryStructureTypeFamily family) {
        this.typeFamily = family;
    }

    /**
     * Computes lenght of element in terms of residues on the chain from
     * {@code startIndex} to {@code endIndex}. As {@code endIndex - startIndex}.
     *
     * @return lenght of the secondary structure element
     */
    public int getLenght() {
        return (endIndex - startIndex);
    }

    @Override
    public String toString() {
        return "startResidueId=" + startIndex + ", endResidueId=" + endIndex + ", type=" + type + ", familyType=" + typeFamily;
    }
}
