package com.caversoft.structure.primary;

import com.caversoft.color.Color;
import com.caversoft.structure.AbstractStructureElement;
import com.caversoft.structure.Structure;
import com.caversoft.structure.algorithm.dssp2.DSSPException;
import com.caversoft.structure.algorithm.dssp2.DSSP2;
import com.caversoft.structure.color.StructureColorController;
import com.caversoft.structure.color.StructureColorProfile;
import com.caversoft.structure.color.StructureColoringGroup;
import com.caversoft.structure.color.strategy.ChainColoringStrategy;
import com.caversoft.structure.secondary.SecondaryStructure;
import java.util.*;
import java.util.stream.IntStream;
import org.openide.util.Lookup;

/**
 * Representation of a single chain (molecule).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author25@nmanalyst.invalid">Barbora
 * Kozlíková</a>
 */
public class Chain extends AbstractStructureElement implements Comparable<Chain> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * The chain name (identifier).
     */
    private String identifier;
    /**
     * Atoms in the chain according to their serial numbers.
     * <p>
     * TODO: The serial numbers might not be unique and might be PDB specific.
     */
    private final Map<Integer, Atom> atoms;
    /**
     * The bonds between atoms withing the chain.
     */
    private final Set<Bond> bonds;
    /**
     * The bonds between atoms withing the chain mapped by their atoms.
     */
    private final Map<Atom, Set<Bond>> bondsPerAtom;
    /**
     * The list of residues belonging to the chain regardless to their sequence
     * order.
     */
    private final List<Residue> residues;
    /**
     * The list of amino acid residues.
     */
    private final List<Residue> aminoAcidResidues;
    /**
     * The secondary structure computed for the chain in every snapshot.
     */
    private final Map<Integer, SecondaryStructure> secondaryStructures;
    /**
     * The list of alpha carbon atoms.
     */
    private List<Atom> alphaCarbons;
    /**
     * The structure to which the chain belongs.
     */
    private transient Structure structure;
    /**
     * The flat determining the main chain for symmetry. The base chain has this
     * flag set to {@code true}, the other chains created by symmetry have this
     * flag set to {@code false}.
     */
    private transient boolean symmetryBaseChain = true;

    private int minResidueId = Integer.MAX_VALUE;
    private int maxResidueId = Integer.MIN_VALUE;

//==============================================================================
// Constructors
//==============================================================================
    /**
     * Constructs an empty {@link Chain}.
     *
     */
    public Chain() {
        identifier = " ";
        atoms = new HashMap<>();
        bondsPerAtom = new HashMap<>();
        bonds = new HashSet<>();
        residues = new ArrayList<>();
        secondaryStructures = new HashMap<>();
        aminoAcidResidues = new ArrayList<>();
    }

//==============================================================================
// Methods
//==============================================================================
//==============================================================================
// NOT CLEANED
//==============================================================================
    public void clearBonds() {
        bonds.clear();
        bondsPerAtom.clear();
    }

    /**
     * Factory method to create copy of a chain with new parent.
     *
     * @param other
     * @param structure
     *
     * @return new instance of chain
     */
    public static Chain newInstance(Chain other, Structure structure) {
        Chain chain = new Chain();
        chain.id = other.id;
        chain.structure = structure;
        for (Residue otherResidue : other.residues) {
            Residue residue = Residue.newInstance(otherResidue, chain);
            for (Atom atom : residue.getAtoms()) {
                chain.atoms.put(atom.getSerialNumber(), atom);
            }
            chain.residues.add(residue);
        }
        chain.identifier = other.identifier;
//        for (Bond otherBond : other.bonds) {
//            int firstAtomId = otherBond.getFirstAtom().getId();
//            int secondAtomId = otherBond.getSecondAtom().getId();
//            Bond bond = new Bond(molecule.atoms.get(firstAtomId), molecule.atoms.get(secondAtomId));
//            molecule.bonds.add(bond);
//        }
        return chain;
    }

    public String getIdentifier() {
        return identifier;
    }

    public void setIdentifier(String identifier) {
        this.identifier = identifier;
    }

    /**
     * Gets all the atoms in the chain (molecule).
     *
     * @return all atoms in the chain
     */
    public List<Atom> getAtoms() {
        return Collections.unmodifiableList(new ArrayList<>(atoms.values()));
    }

    /**
     * Gets count of atoms in the chain.
     *
     * @return number of atoms in the chain
     */
    public int getAtomCount() {
        return atoms.size();
    }

    /**
     * States whether chain has any atoms (is not empty).
     *
     * @return true if chain has any atoms, false otherwise.
     */
    public boolean hasAtoms() {
        return !atoms.isEmpty();
    }

    /**
     * Gets a list of all Alpha Carbon atoms in the chain.
     *
     * @return list containing all Alpha Carbons in the chain
     */
    public List<Atom> getAlphaCarbons() {
        if (alphaCarbons == null) {
            alphaCarbons = new ArrayList<>();
            for (Residue residue : residues) {
                for (Atom atom : residue.getAtoms()) {
                    if (atom.isAlphaCarbon()) {
                        alphaCarbons.add(atom);
                    }
                }
            }
        }
        return Collections.unmodifiableList(alphaCarbons);
    }

    public Collection<Residue> getResiduesRange(int startIndex, int endIndex) {
        Set<Residue> resids = new HashSet<>();

        for (int i = startIndex; i <= endIndex; i++) {
            resids.add(residues.get(i));
        }

        return resids;
    }

    /**
     * Returns atom according to its serial number.
     *
     * @param serialNumber atom's serial number
     *
     * @return atom
     */
    public Atom getAtom(int serialNumber) {
        return atoms.get(serialNumber);
    }

    /**
     * Inserts an atom record into the chain.
     *
     * @param atom atom to be inserted into the chain
     */
    public void addAtom(Atom atom) {
        atoms.put(atom.getSerialNumber(), atom);
    }

    /**
     * Removes given atom from the chain. Not recommended, use
     * structure.removeAtom(Atom atom) instead.
     *
     * @param atom
     */
    public void removeAtom(Atom atom) {
        atoms.remove(atom.getSerialNumber());
        // bonds containing the atom are removed from the chain
        if (hasBonds(atom)) {
            removeAtomBonds(atom);
        }
    }

    /**
     * Gets list of all residues which belong to the chain.
     *
     * @return list of all residues which belong to the chain
     */
    public List<Residue> getResidues() {
        return Collections.unmodifiableList(residues);
    }

    public Optional<Integer> getMinResidueId() {
        return minResidueId != Integer.MAX_VALUE ? Optional.of(minResidueId) : Optional.empty();
    }

    public Optional<Integer> getMaxResidueId() {
        return maxResidueId != Integer.MIN_VALUE ? Optional.of(maxResidueId) : Optional.empty();
    }

    /**
     * Gets list of all amino acid residues which belong to the chain.
     *
     * @return list of all amino acid residues which belong to the chain
     */
    public List<Residue> getAminoAcidResidues() {
        if (aminoAcidResidues.isEmpty() && !residues.isEmpty()) {
            for (Residue r : getResidues()) {
                if (r.isAminoAcid() && !r.isSolvent()) {
                    aminoAcidResidues.add(r);
                }
            }
        }
        return Collections.unmodifiableList(aminoAcidResidues);
    }

    /**
     * Gets residue by its sequence identifier (from PDB).
     * <p>
     * TODO change name to find* and return type to Optional<...>
     *
     * @param sequenceIdef
     *
     * @return
     */
    public Residue getResidue(String sequenceIdef) {
        return residues.stream()
                .filter(r -> r.getSequenceIdef().equals(sequenceIdef))
                .findAny()
                .orElse(null);
    }

    /**
     * Finds C-term residue in the chain.
     * <p>
     * TODO use sequence information from PDB
     *
     * @return C-term residue, or empty {@link Optional} if not found
     */
    public Optional<Residue> findCTermResidue() {
        Optional<Residue> cTerm = IntStream.range(0, residues.size())
                .map(i -> residues.size() - i - 1) // search from end
                .mapToObj(residues::get)
                .filter(r -> r.isAminoAcid())
                .findFirst();

        // check COO(H) group
        if (cTerm.isPresent()) {
            Atom C = cTerm.get().findAtom("C");
            if (C != null) {
                boolean carboxyl = C.getBonds().stream()
                        .map(b -> b.getOtherAtom(C))
                        .filter(a -> a.isOxygen())
                        .count() >= 2;
                if (carboxyl) {
                    return cTerm;
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Finds N-term residue in the chain.
     * <p>
     * TODO use sequence information from PDB
     *
     * @return N-term residue, or empty {@link Optional} if not found
     */
    public Optional<Residue> findNTermResidue() {
        Optional<Residue> nTerm = residues.stream()
                .filter(r -> r.isAminoAcid())
                .findFirst();

        // check no peptide bond, i.e., free amide group NH2(3+)
        if (nTerm.isPresent()) {
            Atom N = nTerm.get().findAtom("N");
            if (N != null) {
                boolean peptide = N.getBonds().stream()
                        .map(b -> b.getOtherAtom(N))
                        .filter(a -> a.isCarbon())
                        .count() >= 2;
                if (!peptide) {
                    return nTerm;
                }
            }
        }

        return Optional.empty();
    }

    /**
     * Adds a loaded residue to the chain.
     *
     * @param residue loaded residue
     */
    public void addResidue(Residue residue) {
        residue.setId(getStructure().generateResidueId());
        residue.setChain(this);

        if (!residue.isSolvent() && !residue.isLigand() && residue.isAminoAcid()) {
            int resId = residue.getId();
            if (resId < minResidueId) {
                minResidueId = resId;
            }
            if (resId > maxResidueId) {
                maxResidueId = resId;
            }
        }

        getStructure().addResidue(residue);
        residues.add(residue);
        aminoAcidResidues.clear(); // have to refresh amino acid residues
    }

    public void removeResidue(Residue residue) {
        residues.remove(residue);
        // have to refresh alpha carbons list
        alphaCarbons = null;
        aminoAcidResidues.clear(); // have to refresh amino acid residues
    }

    public void removeResidueBySequnceNumber(int sequenceNumber) {
        for (int i = residues.size() - 1; i >= 0; i--) {
            if (residues.get(i).getSequenceNumber() == sequenceNumber) {
                residues.remove(i);
                alphaCarbons = null;
                return;
            }
        }
        aminoAcidResidues.clear(); // have to refresh amino acid residues
    }

    /**
     * Returns number of residues in the chain.
     *
     * @return number of all loaded residues
     */
    public int getResidueCount() {
        return residues.size();
    }

    public boolean hasResidues() {
        return !residues.isEmpty();
    }

    /**
     * Determines, if chain contains only water or unknown residues.
     *
     * @return true, if all chains's residues are water (or other non-amino
     * acids), false othewise
     */
    public boolean hasNoAminoAcidResidue() {
        for (Residue residue : residues) {
            if (residue.isAminoAcid()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Finds out, if the chain contains any data.
     *
     * @return true if chain contains no atoms and residues, false otherwise
     */
    public boolean isEmpty() {
        return !(hasAtoms() || hasResidues());
    }

    /**
     * Returns all bonds in the chain.
     *
     * @return all bonds in the chain
     */
    public Set<Bond> getBonds() {
        //return Collections.unmodifiableSet(bonds);
        return bonds;
    }

    /**
     * Returns set of bonds belonging to given atom.
     *
     * @param atom atom for which the bonds will be found
     *
     * @return set of bonds for specific atom
     */
    public Set<Bond> getBonds(Atom atom) {
        Set<Bond> bs = bondsPerAtom.get(atom);
        if (bs == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(bs);
    }

    /**
     * Returns bond between two atoms.
     *
     * @param firstAtom first atom
     * @param secondAtom second atom
     *
     * @return bond instance between atoms if exists, null otherwise
     */
    public Bond getBond(Atom firstAtom, Atom secondAtom) {
        if (hasBonds(firstAtom)) {
            for (Bond bond : bondsPerAtom.get(firstAtom)) {
                if (bond.bondExists(firstAtom, secondAtom)) {
                    return bond;
                }
            }
        }
        return null;
    }

    /**
     * Adds a bond into the chain.
     *
     * @param bond
     */
    public void addBond(Bond bond) {
        // bond is added for its first atom
        if (!bondsPerAtom.containsKey(bond.getFirstAtom())) {
            bondsPerAtom.put(bond.getFirstAtom(), new HashSet<>());
        }
        bondsPerAtom.get(bond.getFirstAtom()).add(bond);
        // bond is added for its second atom
        if (!bondsPerAtom.containsKey(bond.getSecondAtom())) {
            bondsPerAtom.put(bond.getSecondAtom(), new HashSet<>());
        }
        bondsPerAtom.get(bond.getSecondAtom()).add(bond);
        // bond is added into collection of all bonds of the chain
        bonds.add(bond);
    }

    /**
     * Removes bonds belonging to given atom.
     *
     * @param atom atom instance to which bonds will be found and removed
     */
    private void removeAtomBonds(Atom atom) {
        for (Bond bond : atom.getBonds()) {
            // removes the bond record for the other atom in the bond
            bondsPerAtom.get(bond.getOtherAtom(atom)).remove(bond);

            // removing connected atoms from different chains
            if (!bond.getOtherAtom(atom).getChain().equals(atom.getChain())) {
                bond.getOtherAtom(atom).getChain().getBonds().remove(bond);
            }
        }

        if (bondsPerAtom.containsKey(atom)) {
            for (Bond b : bondsPerAtom.get(atom)) {
                bonds.remove(b);
            }

            bondsPerAtom.remove(atom);
        }

//        atomBonds.remove(atom);
//        // removes bonds for the atom from collection of all bonds of the chain
//        Set<Bond> tmpBonds = new HashSet<>(bonds);
//        for (Bond bond : tmpBonds) {
//            if ((bond.getFirstAtom().equals(atom)) || (bond.getSecondAtom().equals(atom))) {
//                bonds.remove(bond);
//            }
//        }
    }

    /**
     * Determines, if atom has any bonds.
     *
     * @param atom
     *
     * @return true if atom has any bonds, false otherwise
     */
    public boolean hasBonds(Atom atom) {
        return bondsPerAtom.containsKey(atom);
    }

    /**
     * Returns chain's secondary structures for particular snapshot.
     *
     * @param snapshotId
     *
     * @return secondary structure
     */
    public SecondaryStructure getSecondaryStructure(int snapshotId) {
        return secondaryStructures.get(snapshotId);
    }

    /**
     * FIXME fix or remove.
     *
     * @param snapshotId
     *
     * @deprecated Will be removed
     */
    @Deprecated
    public void computeSecondaryStructures(int snapshotId) {
        try {
//            DSSP dssp = new DSSP();
//            dssp.computeDSSP(structure, structure.getNearestSnaphotId());
            DSSP2.computeDSSP(structure, structure.getNearestSnaphotId(), false);
        } catch (DSSPException ex) {
            structure.setSecondaryStructureFailed(true);
        }
    }

    /**
     * Removes already computed secondary snapshots.
     *
     * @param snapshotId
     */
    public void removeSecondaryStructure(int snapshotId) {
        if (secondaryStructures.containsKey(snapshotId)) {
            secondaryStructures.remove(snapshotId);
        }
    }

    /**
     * Adds given secondary strucutre snapshot to the chain.
     *
     * @param snapshotId
     * @param secondaryStructure
     */
    public void addSecondaryStructure(int snapshotId, SecondaryStructure secondaryStructure) {
        secondaryStructures.put(snapshotId, secondaryStructure);
    }

    /**
     * Returns residue ID identifying residue corresponding to residue
     * identyfied by given residue ID in parent structure.
     *
     * @param resID Structure (global) residue ID
     *
     * @return Molecule (local) residue ID
     */
//    public int getLocalResidueID(int resID) {
//        int offset = 0;
//        for (Molecule m : getStructure().getMolecules()) {
//            if (this == m) {
//                break;
//            }
//            offset += m.getResidueCount();
//        }
//        return resID - offset;
//    }
    /**
     * Returns ID identifying alpha carbon atom corresponding to alpha carbon
     * atom identyfied by given ID in parent structure.
     *
     * @param alphaCID Structure (global) alpha C ID
     *
     * @return Chain (local) residue alpha C ID
     */
    @Deprecated
    public int getLocalAlphaCarbonID(int alphaCID) {
        int offset = 0;
        for (Chain c : getStructure().getChains()) {
            if (this == c) {
                break;
            }
            offset += c.getAlphaCarbons().size();
        }
        return alphaCID - offset;
    }

    public void setStructure(Structure structure) {
        this.structure = structure;
    }

    /**
     * Gets the structure to which the chain belongs.
     *
     * @return structure to which the chain belongs
     */
    @Override
    public Structure getStructure() {
        return structure;
    }

    /**
     * Assembles tooltip information about the chain.
     * <p>
     * TODO extract from model to some utility class, StructureHelper or
     * StructureTooltips?
     *
     * @return tooltip string or <b>null</b> when color profile is not available
     */
    public String getToolTipText() {
        StructureColorController colorController = Lookup.getDefault().lookup(StructureColorController.class);
        StructureColorProfile colorProfile = (StructureColorProfile) colorController.getColorProfile(StructureColoringGroup.ATOMS_AND_BONDS, getStructure());

        if (colorProfile == null) {
            // color profile probably not loaded yet
            return null;
        }

        Color color = ChainColoringStrategy.getColor(this, colorProfile);
        StringBuilder toolTipText = new StringBuilder();
        toolTipText.append("<html><div style='margin-top: 3px; padding: 1px; height: 20px; background-color: rgb(")
                .append(color.getRed()).append(", ").append(color.getGreen()).append(", ").append(color.getBlue()).append("); ");
        if ((Color.pythDist(color, Color.BLACK) < 280) && (color.getGreen() < 180)) {
            toolTipText.append(" color: WHITE;");
        }
        toolTipText.append("'><b><i>Chain:</i> ").append(identifier).append("</b></div><hr>");

        // structure
        toolTipText.append("<p><i>Structure:</i> ").append(structure.getName()).append("<br></p></html>");

        return toolTipText.toString();
    }

    @Override
    public String toString() {
        return String.valueOf(identifier);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (!(obj instanceof Chain)) {
            return false;
        }
        final Chain chain = (Chain) obj;
        return id == chain.getId();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 53 * hash + id;
        return hash;
    }

    @Override
    public int compareTo(Chain o) {
        return Integer.compare(getId(), o.getId());
    }

    /**
     * Whether the chain is a base chain of one or more symmetry chains.
     *
     * @return true if the chain is a base chain, false otherwise
     */
    public boolean isSymmetryBaseChain() {
        return symmetryBaseChain;
    }

    public void setSymmetryBaseChain(boolean state) {
        symmetryBaseChain = state;
    }

    public void sortResiduesBySequenceNumber() {
        Collections.sort(residues,
                (r1, r2) -> Integer.compare(r1.getSequenceNumber(), r2.getSequenceNumber()));
    }

}
