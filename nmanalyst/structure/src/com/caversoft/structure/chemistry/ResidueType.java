package com.caversoft.structure.chemistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Representation of a single known type of a residue. This class is immutable.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class ResidueType extends ChemistryDataType implements Comparable<ResidueType> {

    /**
     * Shortcut representation of the residue.
     */
    private String shortcut;
    /**
     * Full name of the residue.
     */
    private String name;
    /**
     * The residue hydropathy.
     */
    private float hydropathy;
    /**
     * The residue hydrophobicity.
     */
    private float hydrophobicity;
    /**
     * List containing residue donors - atoms (table values).
     */
    private List<String> donors;
    /**
     * List containing residue acceptors - atoms (table values).
     */
    private List<String> acceptors;
    /**
     * Map of partial charges of atoms taken from CHARMM22.
     */
    private Map<String, Float> partialCharges = Collections.emptyMap();
    /**
     * Side chain charge.
     */
    private Charge charge;
    /**
     * Biochemical type of residue: amino acid, nucleobase, solvent, ligand.
     */
    private Type type;

    /**
     * Creates a residue type from given data.
     *
     * @param id internal ID of the residue in the residueTypes.xml file
     * @param type biochemical type of a residue
     * @param identifier three-letter name of the residue
     * @param shortcut one-letter ID of the residue
     * @param name full residue name
     * @param hydropathy
     * @param hydrophobicity
     * @param donors
     * @param acceptors
     * @param charge
     */
    public ResidueType(int id, Type type, String identifier, String shortcut, String name,
            float hydropathy, float hydrophobicity, List<String> donors, List<String> acceptors,
            Charge charge) {
        super(id, identifier);
        this.type = type;
        this.shortcut = shortcut;
        this.name = name;
        this.hydropathy = hydropathy;
        this.hydrophobicity = hydrophobicity;
        this.donors = new ArrayList<>(donors);
        this.acceptors = new ArrayList<>(acceptors);
        this.charge = charge;
    }

    /**
     * TODO experimental, see com.caversoft.core.switchmap.*, probably remove
     *
     * @param properties
     */
    public ResidueType(Map<String, String> properties) {
        super(Integer.parseInt(properties.get("id")), properties.get("identifier"));
    }

    public String getShortcut() {
        return shortcut;
    }

    public String getName() {
        return name;
    }

    public float getHydropathy() {
        return hydropathy;
    }

    public float getHydrophobicity() {
        return hydrophobicity;
    }

    public List<String> getDonors() {
        return Collections.unmodifiableList(donors);
    }

    public List<String> getAcceptors() {
        return Collections.unmodifiableList(acceptors);
    }

    /**
     * Returns atom's partial charge based on given atom name.
     *
     * @param atomName
     * @return atom's partial charge
     */
    public float getPartialCharge(String atomName) {
        Float pch = partialCharges.get(atomName);
        if (pch == null) {
            pch = Float.MAX_VALUE;
        }
        return pch;
    }

    /**
     * Sets the partial charges map.
     *
     * @param partialCharges
     */
    void setPartialCharges(Map<String, Float> partialCharges) {
        this.partialCharges = new HashMap<>(partialCharges);
    }

    /**
     * Gets residue's side chain charge.
     *
     * @return
     */
    public Charge getCharge() {
        return charge;
    }

    /**
     * Gets residue's type, i.e., whether residue is amino acid, nucleobase,
     * solvent or ligand.
     *
     * @return
     */
    public Type getType() {
        return type;
    }

    /**
     * Tests whether residue is amino acid.
     *
     * @return true, if residue is amino acid, false otherwise
     */
    public boolean isAminoAcid() {
        return type == Type.AMINO_ACID_BASE_20 || type == Type.AMINO_ACID_EXTRA;
    }

    /**
     * Tests whether residue is one of the base 20 amino acids.
     *
     * @return true, if residue is base amino acids, false otherwise
     */
    public boolean isBase20AminoAcid() {
        return type == Type.AMINO_ACID_BASE_20;
    }

    /**
     * Tests whether residue is one of the explicitly protonated amino acids.
     *
     * @return true, if residue one of the explicitly protonated amino acids,
     * false otherwise
     */
    public boolean isExplicitlyProtonatedAminoAcid() {
        return type == Type.AMINO_ACID_EXTRA;
    }

    /**
     * Tests whether residue is nucleobase.
     *
     * @return true, if residue is nucleobase, false otherwise
     */
    public boolean isNucleobase() {
        return type == Type.NUCLEOBASE;
    }

    /**
     * Tests whether residue is solvent.
     *
     * @return true, if residue is solvent, false otherwise
     */
    public boolean isSolvent() {
        return type == Type.SOLVENT;
    }

    /**
     * Tests whether residue is ligand.
     *
     * @return true, if residue is ligand, false otherwise
     */
    public boolean isLigand() {
        return type == Type.LIGAND;
    }

    @Override
    public String toString() {
        return identifier + " (" + shortcut + ") " + name;
    }

    @Override
    public int compareTo(ResidueType t) {
        return identifier.compareTo(t.getIdentifier());
    }

    public static enum Type {
        AMINO_ACID_BASE_20, AMINO_ACID_EXTRA, NUCLEOBASE, SOLVENT, LIGAND
    }

    public static enum Charge {
        NEGATIVE, NEUTRAL, POSITIVE
    }

}
