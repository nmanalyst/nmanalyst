package com.caversoft.structure.primary;

import com.caversoft.color.Color;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.primary.conformation.AlternateConformationHelper;
import com.caversoft.structure.secondary.SecondaryStructureTypeFamily;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.openide.util.Lookup;

/**
 * Representation of a single residue (amino acid).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora
 * Kozlíková</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">"Adam Jurčík</a>
 */
public class Residue extends AbstractStructureElement implements Comparable<Residue> {

//==============================================================================
// Variables
//==============================================================================
//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs an empty {@link Residue}.
     *
     */
    public Residue() {
        sequenceNumber = 0;
        insertionCode = 32; // space - ' '
        identifier = "";
        preferredAlternateLocation = 0;
        removedAlternateLocations = new ArrayList<>();
        secondaryStructureFamily = SecondaryStructureTypeFamily.UNDEFINED;
        protonationChanged = false;
        atoms = new ArrayList<>();
        chain = null;
        type = null;
    }
//==============================================================================
// NOT CLEANED
//==============================================================================
    /**
     * Residue ID: may not start from 1 and contain voids. Voids are important
     * for bonds computation - residues divided with a void are not bonded.
     */
    private int sequenceNumber;
    /**
     * If the sequenceNumber in the PDB file is not a number (data from 3DM
     * database) the sequenceNumber is increased automatically and a String is
     * stored.
     */
    private String sequenceIdef;
    /**
     * Residue insertion code. Records with same sequence numbers and different
     * insertion codes form two different residues.
     */
    private char insertionCode;
    /**
     * Residue identifier.
     */
    private String identifier;
    /**
     * Preferred residue's atoms alternate location.
     */
    private char preferredAlternateLocation;
    /**
     * Removed residue's atoms alternate locations.
     */
    private final List<Character> removedAlternateLocations;
    /**
     * Secondary structure family of the part to which this residue belongs to.
     */
    private SecondaryStructureTypeFamily secondaryStructureFamily;
    /**
     * Change of default protonation flag.
     */
    private boolean protonationChanged;
    /**
     * Residue's atoms.
     */
    private final List<Atom> atoms;
    /**
     * Related chain.
     */
    private Chain chain;
    /**
     * Details about a known residue.
     */
    private ResidueType type;

    /**
     * Factory method to create a copy of the residue {@code other} with the new
     * parent {@code chain}. {@code other}'s atoms are also copied.
     *
     * @param other residue to copy
     * @param chain parent of the new residue
     *
     * @return new residue instance
     */
    public static Residue newInstance(Residue other, Chain chain) {
        return newInstance(other, chain, true);
    }

    /**
     * Factory method to create a copy of the residue {@code other} with the new
     * parent {@code chain}.
     *
     * @param other residue to copy
     * @param chain parent of the new residue
     * @param copyAtoms whether to copy also atoms
     *
     * @return new residue instance
     */
    public static Residue newInstance(Residue other, Chain chain, boolean copyAtoms) {
        Residue residue = new Residue();

        residue.id = other.id;
        residue.chain = chain;

        if (copyAtoms) {
            other.atoms.forEach(otherAtom -> {
                residue.atoms.add(Atom.newInstance(otherAtom, residue));
            });
        }

        residue.sequenceNumber = other.sequenceNumber;
        residue.sequenceIdef = other.sequenceIdef;
        residue.insertionCode = other.insertionCode;
        residue.identifier = other.identifier;
        residue.preferredAlternateLocation = other.preferredAlternateLocation;
        residue.secondaryStructureFamily = other.secondaryStructureFamily;
        residue.type = other.type;

        return residue;
    }

    public Atom getAtomBySerialNumber(int id) {
        for (Atom a : atoms) {
            if (a.getSerialNumber() == id) {
                return a;
            }
        }

        return null;
    }

    /**
     * Gets the sequence number (PDB ID) of the residue.
     *
     * @return sequence number (PDB ID) of the residue
     */
    public int getSequenceNumber() {
        return sequenceNumber;
    }

    /**
     * Sets the sequence number (PDB ID) of the residue.
     *
     * @param sequenceNumber sequence number (PDB ID) of the residue
     */
    public void setSequenceNumber(int sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public String getSequenceIdef() {
        return sequenceIdef;
    }

    /**
     *
     * @param sequenceIdef
     */
    public void setSequenceIdef(String sequenceIdef) {
        this.sequenceIdef = sequenceIdef;
    }

    public String getChainSequenceIdef() {
        return chain.getIdentifier() + ":" + sequenceNumber;
    }

    /**
     * Returns the residue's insertion code.
     *
     * @return insertion code of the residue
     */
    public char getInsertionCode() {
        return insertionCode;
    }

    /**
     * Sets the residue's insertion code.
     *
     * @param insertionCode
     */
    public void setInsertionCode(char insertionCode) {
        this.insertionCode = insertionCode;
    }

    /**
     * Sets the residue's identifier.
     *
     * @param identifier
     */
    public void setIdentifier(String identifier) {
        this.identifier = identifier;
        type = Chemistry.getResidueType(identifier);
    }

    /**
     * Gets the residue's identifier.
     *
     * @return residue's identifier
     */
    public String getIdentifier() {
        return identifier;
    }

    /**
     * Gets residue type of a <b>known</b> residue.
     *
     * @return residue type or {@code null} if residue is unknown
     */
    public ResidueType getType() {
        return type;
    }

    public Integer getTypeId() {
        if (type != null) {
            return type.getId();
        } else {
            Integer unknownTypeId = getStructure().getPresentUnknownResidueTypes().get(identifier);
            if (unknownTypeId != null) {
                return unknownTypeId;
            } else {
                return id;
            }
        }
    }

    public SecondaryStructureTypeFamily getSecondaryStructureFamily() {
        return secondaryStructureFamily;
    }

    public void setSecondaryStructureFamily(SecondaryStructureTypeFamily secondaryStructureFamily) {
        this.secondaryStructureFamily = secondaryStructureFamily;
    }

    /**
     * Adds an atom to the residue and generates and sets its unique ID. Also
     * adds atom record to the residue's parent chain and to structure.
     *
     * @param atom loaded atom
     */
    public void addAtom(Atom atom) {
        atom.setId(getStructure().generateAtomId());
        atom.setResidue(this);

        Chain ch = getChain();
        ch.addAtom(atom);
        ch.getStructure().addAtom(atom);
        ch.getStructure().addPresentAtomElement(atom);

        atoms.add(atom);

        // change element number for WATERS
        if (isSolvent()) {
            switch (atom.getElement()) {
                case 1:
                    atom.setElement((byte) 113);
                    break;
                case 8:
                    atom.setElement((byte) 114);
                    break;
            }
        }
    }

    /**
     * Removes given atom from the residue. Not recommended, use
     * structure.removeAtom(Atom atom) instead.
     *
     * @param atom
     */
    public void removeAtom(Atom atom) {
        atoms.remove(atom);
    }

    /**
     * Gets all atoms which belong to the residue. Returns atoms with preferred
     * alternate location.
     *
     * @return set of all atoms which belong to the residue
     */
    public List<Atom> getAtoms() {
        if (preferredAlternateLocation != 0) {
            List<Atom> atm = new ArrayList<>();
            for (Atom atom : atoms) {
                if (atom.getAlternateLocation() != 0) {
                    if (atom.getAlternateLocation() == preferredAlternateLocation) {
                        atm.add(atom);
                    }
                } else {
                    atm.add(atom);
                }
            }
            return atm; //Collections.unmodifiableList(atm);
        }
        return atoms; //Collections.unmodifiableList(atoms);
    }

    /**
     * Returns all atoms in the residue including duplicite atoms with alternate
     * location.
     *
     * @return
     */
    public List<Atom> getAllAtoms() {
        return Collections.unmodifiableList(atoms);
    }

    /**
     * Determines if residue is empty (has no atoms). Returns true if and only
     * if when the residue has no preffered location atoms neighter alternate
     * location atoms.
     *
     * @return true if residue has no atoms, false otherwise
     */
    public boolean isEmpty() {
        return getAllAtoms().isEmpty();
    }

    /**
     * Checks if the atom with specified name (PDB identifier) is present in the
     * residue.
     *
     * @param atomName name of the atom element
     *
     * @return atom instance or null, if no such atom is present in this residue
     */
    public Atom findAtom(String atomName) {
        for (Atom atom : getAtoms()) {
            if (atom.getName().equals(atomName)) {
                return atom;
            }
        }
        return null;
    }

    /**
     * Gets all atoms with non-empty alternate location record.
     *
     * @return list of atoms with alternate location
     */
    public List<Atom> getAtomsWithAlternateLocation() {
        List<Atom> altLocAtoms = new ArrayList<>();
        for (Atom atom : atoms) {
            if (atom.getAlternateLocation() != 0) {
                altLocAtoms.add(atom);
            }
        }
        return Collections.unmodifiableList(altLocAtoms);
    }

    /**
     * Computes preferred alternate location flag for residue's atoms Residue's
     * atoms with higher occurence probability are prefered. Other alternate
     * locations will be removed.
     */
    public void processAlternateLocations() {
        removedAlternateLocations.clear();
        Map<Character, Float> pst = new HashMap<>();
        Map<Character, Integer> pstCounter = new HashMap<>();
        List<Atom> alternateLocations = this.getAtomsWithAlternateLocation();
        for (Atom atom : alternateLocations) {
            Character locId = atom.getAlternateLocation();
            if (!pst.containsKey(locId)) {
                pst.put(locId, 0f);
                pstCounter.put(locId, 1);
            }
            pst.put(locId, pst.get(locId) + atom.getOccupancy());
            pstCounter.put(locId, pstCounter.get(locId) + 1);
        }

        char bestId = 0;

        SortedSet<AlternateConformationHelper> ao = new TreeSet<>();
        for (char alt : pst.keySet()) {
            ao.add(new AlternateConformationHelper(alt, pst.get(alt) / pstCounter.get(alt)));
        }
        if (!ao.isEmpty()) {
            bestId = ao.last().getLocation();
        }

        // there are no atoms with alternate location in this residue
//        float bestPst = -1;
//        for (Entry<Character, Float> entry : pst.entrySet()) {
//            float value = entry.getValue() / pstCounter.get(entry.getKey());
//            if (value > bestPst) {
//                bestId = entry.getKey();
//                bestPst = value; // entry.getValue();
//            }
//        }
        for (Character c : pst.keySet()) {
            if (c != bestId) {
                removedAlternateLocations.add(c);
            }
        }
        preferredAlternateLocation = bestId;
    }

    /**
     * Returns the preferred alternate location.
     *
     * @return preferred alternate location code
     */
    public char getPreferredAlternateLocation() {
        return preferredAlternateLocation;
    }

    /**
     * Returns the alternate locations which were removed from the residue.
     *
     * @return removed alternate location codes
     */
    public List<Character> getRemovedAlternateLocations() {
        return removedAlternateLocations;
    }

    /**
     * Determines, if a <b>known</b> residue is an amino acid.
     *
     * @return true, if residue is an amino acid, false otherwise
     */
    public boolean isAminoAcid() {
        return type != null && type.isAminoAcid();
    }

    /**
     * Determines, if a <b>known</b> residue iis one of the base 20 amino acids.
     *
     * @return true, if residue is one of the base 20 amino acids, false
     * otherwise
     */
    public boolean isBase20AminoAcid() {
        return type != null && type.isBase20AminoAcid();
    }

    /**
     * Determines, if a <b>known</b> residue is one of the explicitly protonated
     * amino acids.
     *
     * @return true, if residue is one of the explicitly protonated amino acids,
     * false otherwise
     */
    public boolean isExplicitlyProtonatedAminoAcid() {
        return type != null && type.isExplicitlyProtonatedAminoAcid();
    }

    /**
     * Determines, if a <b>known</b> residue is a nucleobase.
     *
     * @return true, if residue is a nucleobase, false otherwise
     */
    public boolean isNucleobase() {
        return type != null && type.isNucleobase();
    }

    /**
     * Determines, if a <b>known</b> residue is a solvent.
     *
     * @return true, if residue belongs to solvent, false otherwise or unknown
     */
    public boolean isSolvent() {
        return type != null && type.isSolvent();
    }

    /**
     * Determines, if residue is a ligand.
     *
     * @return true, if residue is a ligand or <b>unknown</b>, false otherwise
     *
     * @deprecated A residue might be ligand or <b>unknown</b>.
     */
    @Deprecated
    public boolean isLigand() {
        return type == null || type.isLigand();
    }

    /**
     * Determines, if this residue is directly followed by given residue.
     *
     * @param other given residue
     *
     * @return true, if this residue is directly followed by given residue,
     * false otherwise.
     */
    public boolean isFollowedBy(Residue other) {
        Atom carbon = null, nitrogen = null;
        for (Atom a : getAtoms()) {
            if (a.getName().equals("C")) {
                carbon = a;
            }
        }
        for (Atom a : other.getAtoms()) {
            if (a.getName().equals("N")) {
                nitrogen = a;
            }
        }
        if (carbon != null && nitrogen != null) {
            if (getChain().equals(other.getChain())) {
                // TODO can be optimized
                Bond b = getChain().getBond(carbon, nitrogen);
                if (b != null) {
                    return true;
                }
//                for (Bond b : getChain().getBonds()) {
//                    if (b.bondExists(carbon, nitrogen)) {
//                        return true;
//                    }
//                }
            }
        }
        return false;
    }

//    /**
//     * Returns average position of atoms in the residue.
//     *
//     * @return average position of atoms in the residue
//     */
//    public Vector3f getAverageAtomPosition() {
//        float x = 0f, y = 0f, z = 0f;
//        for (Atom atom : getAtoms()) {
//            x += atom.getFirstSnapshotPosition().x;
//            y += atom.getFirstSnapshotPosition().y;
//            z += atom.getFirstSnapshotPosition().z;
//        }
//
//        int n = getAtoms().size();
//        return new Vector3f(x / n, y / n, z / n);
//    }
    public Vector3f getAlphaCarbonPosition() {
        Atom atom = getAlphaCarbon();
        if (atom != null) {
            return atom.getFirstSnapshotPosition();
        }

        return null;
    }

    public Atom getAlphaCarbon() {
        for (Atom atom : getAtoms()) {
            if (atom.isAlphaCarbon()) {
                return atom;
            }
        }

        return null;
    }

    /**
     * States if the residue's default protonation has been changed manually.
     *
     * @return true if residue's default protonation has been changed, false
     * otherwise
     */
    public boolean protonationChanged() {
        return protonationChanged;
    }

    public void setProtonationChanged(boolean protonationChanged) {
        this.protonationChanged = protonationChanged;
    }

    /**
     * Gets the chain to which the residue belongs.
     *
     * @return chain to which the residue belongs
     */
    public Chain getChain() {
        return chain;
    }

    /**
     * Sets the chain, to which the residue belongs.
     *
     * @param chain
     */
    public void setChain(Chain chain) {
        this.chain = chain;
    }

    @Override
    public Structure getStructure() {
        return getChain().getStructure();
    }

    /**
     * Assembles tooltip information about the residue.
     *
     * @return tooltip string or <b>null</b> when color profile is not available
     */
    public String getToolTipText() {
        StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
        StructureColorProfile colorProfile
                = (StructureColorProfile) colorController.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, getStructure());

        if (colorProfile == null) {
            // color profile probably not loaded yet
            return null;
        }

        ResidueType rt = getType();
        StringBuilder toolTipText = new StringBuilder();
        toolTipText.append("<html>");
        //toolTipText += "<i>ID:</i> " + id + "<br>";

        String rtName, rtHydrophobicity;
        if (rt != null) {
            rtName = " (" + rt.getName() + ")";
            rtHydrophobicity = String.valueOf(rt.getHydrophobicity());
        } else {
            rtName = " (Unknown/Ligand)";
            rtHydrophobicity = " Unknown";
        }
        Color color = colorProfile.getColor(StructureColorController.getDefault().RESIDUE_COLORING_TYPE, getTypeId());
        toolTipText.append("<div style='margin-top: 3px; padding: 1px; height: 20px; background-color: rgb(")
                .append(color.getRed()).append(", ").append(color.getGreen()).append(", ").append(color.getBlue()).append("); ");
        if ((Color.pythDist(color, Color.BLACK) < 280) && (color.getGreen() < 180)) {
            toolTipText.append("color: WHITE;");
        }
        toolTipText.append("'><b> ").append(sequenceNumber).append(" ").append(getIdentifier()).append("</b>")
                .append(rtName)
                .append("</div><hr><p>");
        // insertion code
        if (insertionCode != ' ') {
            toolTipText.append("<i>Insertion code:</i> ").append(insertionCode).append("<br>");
        }
        // structure
        toolTipText.append("<i>Structure:</i> ").append(chain.getStructure().getName()).append("<br>");
        // secondary structure family
        toolTipText.append("<i>Secondary structure type:</i> ").append(secondaryStructureFamily).append("<br>");
        toolTipText.append("<i>Hydrophobicity:</i> ").append(rtHydrophobicity).append("<br>");
        toolTipText.append("</p></html>");

        return toolTipText.toString();
    }

    @Override
    public String toString() {
        if (insertionCode != ' ' && (int) insertionCode != 0) {
            return String.valueOf(sequenceNumber) + insertionCode + " " + getChain().getIdentifier() + " " + getIdentifier();
        } else {
            return String.valueOf(sequenceNumber) + " " + getIdentifier();
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (!(obj instanceof Residue)) {
            return false;
        }
        final Residue residue = (Residue) obj;
        return id == residue.id && chain == residue.chain;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 53 * hash + id + chain.getId();
        return hash;
    }

    @Override
    public int compareTo(Residue o) {
        return Integer.compare(id, o.id);
    }

    public void removeAllAtoms() {
        atoms.clear();
    }

    // List<String> chainsToIgnoreList
    public int resolveResidueSequenceChainNumber() {
        Chain chainItem = this.getChain();
        //int chainCounting = chainItem.getId();
        int totalResidueCount = 0;

        /*for (int i = 1; i < chainCounting; i++) {
            totalResidueCount += this.getStructure().getChains().get(i).getResidues().stream().filter(r
                    -> r.isAminoAcid() && !r.isSolvent()).count();
        }*/
        // No counting to factor in gaps and holes?
        // Maximum sequenceNumber of the previous residue  
        List<Chain> structureChainList = this.getStructure().getChains();
        int chainItemIndex = structureChainList.indexOf(chainItem);
        Chain previousChainItem = null;
        if (structureChainList.size() - 1 >= chainItemIndex && chainItemIndex != 0) {
            previousChainItem = structureChainList.get(chainItemIndex - 1);
            if (previousChainItem != null) {
                List<Residue> previousResidueList = previousChainItem.getResidues();
                List<Residue> totalResidueCountList = previousResidueList.stream().filter(r -> r.isAminoAcid()
                        && !r.isSolvent()).collect(Collectors.toList());
                totalResidueCount = totalResidueCountList.get(totalResidueCountList.size() - 1).getSequenceNumber();
            }
            // Plus the last numbers of the chains before it, so that a third chain numbered like the second does not
            // repeat its keys; the keys of a first and a second chain stay as they are
            for (int i = 0; i < chainItemIndex - 1; i++) {
                List<Residue> earlierResidueList = structureChainList.get(i).getResidues().stream()
                        .filter(r -> r.isAminoAcid() && !r.isSolvent()).collect(Collectors.toList());
                if (!earlierResidueList.isEmpty()) {
                    totalResidueCount += earlierResidueList.get(earlierResidueList.size() - 1).getSequenceNumber();
                }
            }
        } else {
            totalResidueCount = 0;
        }

        // Be carefull for chain not starting at 1
        return this.getSequenceNumber() + totalResidueCount;
    }
}
