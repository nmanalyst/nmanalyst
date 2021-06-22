package com.caversoft.structure.chemistry;

/**
 * Represents a signle element from periodic table of elements.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class AtomType extends ChemistryDataType implements Comparable<AtomType> {

    /**
     * Full element name.
     */
    private String name;
    /**
     * Element Van der Waals radius.
     */
    private float VDWRadius;
    /**
     * Element covalent radius.
     */
    private float covalentRadius;
    /**
     * Electronegativity.
     */
    private float electronegativity;
    /**
     * Number of valence electrons.
     */
    private byte valenceElectrons;

    /**
     * Creates an atom element type from given data.
     *
     * @param atomicNumber element atomic number
     * @param elementIdentifier element name 1-2 characters
     * @param elementName full element name
     * @param VDWRadius
     * @param covalentRadius
     * @param electronegativity
     * @param valenceElectrons
     */
    public AtomType(byte atomicNumber, String elementIdentifier, String elementName, float VDWRadius, float covalentRadius, float electronegativity, byte valenceElectrons) {
        super(atomicNumber, elementIdentifier);
        this.name = elementName;
        this.VDWRadius = VDWRadius;
        this.covalentRadius = covalentRadius;
        this.electronegativity = electronegativity;
        this.valenceElectrons = valenceElectrons;
    }

    public int getAtomicNumber() {
        return getId();
    }

    public void setAtomicNumber(byte atomicNumber) {
        setId(atomicNumber);
    }

    public String getName() {
        return name;
    }

    public void setName(String elementName) {
        this.name = elementName;
    }

    public float getVDWRadius() {
        return VDWRadius;
    }

    public void setVDWRadius(float VDWRadius) {
        this.VDWRadius = VDWRadius;
    }

    public float getCovalentRadius() {
        return covalentRadius;
    }

    public void setCovalentRadius(float covalentRadius) {
        this.covalentRadius = covalentRadius;
    }

    public float getElectronegativity() {
        return electronegativity;
    }

    public void setELctronegativity(float electronegativity) {
        this.electronegativity = electronegativity;
    }

    public byte getValenceElectrons() {
        return valenceElectrons;
    }

    public void setValenceElectrons(byte valenceElectrons) {
        this.valenceElectrons = valenceElectrons;
    }

    @Override
    public String toString() {
        return id + " " + identifier + " " + name + " (" + String.valueOf(VDWRadius) + ", " + String.valueOf(covalentRadius) + ")";
    }

    @Override
    public int compareTo(AtomType t) {
        if (getAtomicNumber() < t.getAtomicNumber()) {
            return -1;
        } else if (getAtomicNumber() == t.getAtomicNumber()) {
            return 0;
        } else {
            return 1;
        }
    }
}
