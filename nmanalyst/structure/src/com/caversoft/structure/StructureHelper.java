package com.caversoft.structure;

import com.caversoft.structure.algorithm.BondComputation;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Bond;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import org.apache.commons.lang3.CharUtils;
import org.openide.util.Lookup;

/**
 * The utility class providing helper functions related to a structure.
 *
 * @author <a href="mailto:author07@nmanalyst.invalid">Ondřej Strnad</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
public class StructureHelper {

    // 64 = 1 offset + 62 letter + 1 reserved
    private static final int CHAIN_IDENTIFIER_INDEX_BASE = 64;
    private static final int CHAIN_IDENTIFIER_SYMBOL_INDEX_SHIFT = 1;
    private static final int CHAIN_IDENTIFIER_INDEX_UPPER_OFFSET = '9' - '0' + 1;
    private static final int CHAIN_IDENTIFIER_INDEX_LOWER_OFFSET
            = CHAIN_IDENTIFIER_INDEX_UPPER_OFFSET + 'Z' - 'A' + 1;

    public static Vector3f getMin(Collection<Atom> atoms) {
        float x = Float.MAX_VALUE;
        float y = Float.MAX_VALUE;
        float z = Float.MAX_VALUE;

        for (Atom a : atoms) {
            Vector3f pos = a.getPosition();
            x = Math.min(x, pos.x);
            y = Math.min(x, pos.y);
            z = Math.min(x, pos.z);
        }

        return new Vector3f(x, y, z);
    }

    public static Vector3f getMax(Collection<Atom> atoms) {
        float x = -Float.MAX_VALUE;
        float y = -Float.MAX_VALUE;
        float z = -Float.MAX_VALUE;

        for (Atom a : atoms) {
            Vector3f pos = a.getPosition();
            x = Math.max(x, pos.x);
            y = Math.max(x, pos.y);
            z = Math.max(x, pos.z);
        }

        return new Vector3f(x, y, z);
    }

    /**
     * Generates a chain identifier based on already taken identifiers. The new
     * identifier is generated as a sequence of one or more uppercase letters.
     * The sequence starts with A-Z, then AA-AZ are used, etc.
     *
     * @param chains
     *
     * @return a unique (w.r.t. to {@code chains}) chain identifier
     */
    public static String generateChainIdentifier(Collection<Chain> chains) {
        Set<String> used = chains.stream()
                .map(c -> c.getIdentifier())
                .collect(Collectors.toSet());

        int idx = 0;
        String identifier;
        do {
            // map [0-N] to base64 [0-9A-Za-z] encoding
            int idx26 = idx;
            int idx64 = 0;
            int base64 = 1;
            do {
                int symbol = idx26 % ('Z' - 'A' + 1);

                idx64 += (10 + symbol + CHAIN_IDENTIFIER_SYMBOL_INDEX_SHIFT) * base64;
                base64 *= CHAIN_IDENTIFIER_INDEX_BASE;

                idx26 /= ('Z' - 'A' + 1);
            } while (idx26 > 0);

            identifier = toChainIdentifier(idx64);
            idx++;
        } while (used.contains(identifier));

        return identifier;
    }

    /**
     * Returns a chain identifier based on its unique numerical representation.
     * The representation is defined using base64 [0-9A-Za-z] system where the
     * used digits are starting from {@code 1}.
     * <p>
     * The method handles chain identifiers correctly up to 5-letter names.
     *
     * @param index chain index
     *
     * @return chain indentifier
     */
    public static String toChainIdentifier(int index) {
        StringBuilder idef = new StringBuilder();

        int symbolIdx;
        while (index > 0) {
            symbolIdx = (index % CHAIN_IDENTIFIER_INDEX_BASE);
            symbolIdx -= CHAIN_IDENTIFIER_SYMBOL_INDEX_SHIFT; // allow identifiers as '00'

            // expand symbols from range [0-61] to [0-9A-Za-z]
            char letter;
            if (symbolIdx < 10) { // 0-9
                letter = (char) ('0' + symbolIdx);
            } else if (symbolIdx < 36) { // A-Z
                letter = (char) ('A' + symbolIdx - CHAIN_IDENTIFIER_INDEX_UPPER_OFFSET);
            } else { // a-z
                letter = (char) ('a' + symbolIdx - CHAIN_IDENTIFIER_INDEX_LOWER_OFFSET);
            }

            idef.append(letter);

            index /= CHAIN_IDENTIFIER_INDEX_BASE;
        }

        return idef.reverse().toString();
    }

    /**
     * Returns a unique numerical representation of a chain identifier. The
     * representation is defined using base64 [0-9A-Za-z] system where the used
     * digits are starting from {@code 1}.
     * <p>
     * The method handles chain identifiers correctly up to {@code 5} letter
     * names.
     *
     * @param chain identifier
     *
     * @return chain index
     *
     * @throws IllegalArgumentException if {@code identifier} is not purely
     * ASCII alphanumeric
     */
    public static int toChainIdentifierIndex(String identifier) {
        int index = 0;
        int base = 1;

        String reversed = new StringBuilder(identifier).reverse().toString();
        for (char ch : reversed.toCharArray()) {
            // compact symbols from range [0-9A-Za-z] to [0-61]
            int symbolIdx;
            if (CharUtils.isAsciiNumeric(ch)) {
                symbolIdx = ch - '0';
            } else if (CharUtils.isAsciiAlphaUpper(ch)) {
                symbolIdx = ch - 'A' + CHAIN_IDENTIFIER_INDEX_UPPER_OFFSET;
            } else if (CharUtils.isAsciiAlphaLower(ch)) {
                symbolIdx = ch - 'a' + CHAIN_IDENTIFIER_INDEX_LOWER_OFFSET;
            } else {
                throw new IllegalArgumentException("identifier " + identifier + " is not purely ASCII alphanumeric");
            }

            symbolIdx += CHAIN_IDENTIFIER_SYMBOL_INDEX_SHIFT; // allow identifiers as '00'

            index += symbolIdx * base;
            base *= CHAIN_IDENTIFIER_INDEX_BASE;
        }

        return index;
    }

    public static void renumberAtoms(Structure structure, int firstIndex, int increment) {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);

        int index = firstIndex;
        for (Atom atom : structure.getAtoms()) {
            atom.setSerialNumber(index);
            index += increment;
        }

        // recompute all bonds due to changed atom serial numbers that are used to compute Atom hash codes
        BondComputation.computeBonds(structure);

        sc.updateStructure(structure);
    }

    public static void renumberResidues(Structure structure, int firstIndex, int increment) {
        StructureController sc = Lookup.getDefault().lookup(StructureController.class);

        int index = firstIndex;
        for (Residue residue : structure.getResidues()) {
            residue.setSequenceNumber(index);
            index += increment;
        }

        sc.updateStructure(structure);
    }

    /**
     * Computes a center of mass of a given residue.
     * <p>
     * Internally calls {@link #getCenter(Residue, int)}.
     *
     * @param residue the residue
     * @return the residue center
     */
    public static Vector3f getCenter(Residue residue) {
        return getCenter(residue, residue.getStructure().getCurrentKeyframe());
    }

    /**
     * Computes a center of mass of a given residue in a specified keyframe.
     *
     * @param residue the residue
     * @param keyframe the keyframe
     * @return the residue center
     */
    public static Vector3f getCenter(Residue residue, int keyframe) {
        Vector3f center = new Vector3f();
        residue.getAllAtoms().stream().forEach(atom -> {
            Vector3f p = atom.getPosition(keyframe);
            if (p != null) {
                center.add(p);
            }
        });

        center.scale(1f / Math.max(1, residue.getAllAtoms().size()));
        return center;
    }

    public static Vector3f getCenter(Chain chain) {
        Vector3f center = new Vector3f();
        for (Residue residue : chain.getResidues()) {
            center.add(getCenter(residue));
        }

        center.scale(1f / Math.max(1, chain.getResidueCount()));

        return center;
    }

    public static Vector3f getCenterOfAtoms(Collection<Atom> atoms) {
        if (atoms.isEmpty()) {
            throw new IllegalArgumentException("atoms is empty");
        }

        Atom atom = atoms.iterator().next();
        int snapshot = atom.getStructure().getCurrentKeyFrameSafe();

        return getCenterOfAtoms(atoms, snapshot);
    }

    public static Vector3f getCenterOfAtoms(Collection<Atom> atoms, int snapshot) {
        Vector3f center = new Vector3f();
        for (Atom atom : atoms) {
            center.add(atom.getPosition(snapshot));
        }

        center.scale(1f / Math.max(1, atoms.size()));
        return center;
    }

    public static Vector3f getCenter(Set<StructureElement> elements) {
        Vector3f center = new Vector3f();
        for (StructureElement element : elements) {
            if (element instanceof Atom) {
                center.add(((Atom) element).getPosition());
            } else if (element instanceof Residue) {
                center.add(getCenter((Residue) element));
            } else if (element instanceof Chain) {
                center.add(getCenter((Chain) element));
            }
        }

        center.scale(1f / Math.max(1, elements.size()));

        return center;
    }

    public static List<Atom> getBenzeneAtoms(Residue residue) {
        List<Atom> atomsFormingBenzene = new ArrayList<>();

        // get all carbons from the current residue
        // only carbons that contain 2 bonds to another carbon are selected
        // TODO: check if the rule is correct!!!
        atomsFormingBenzene.addAll(residue.getAllAtoms());
        filterBenzenCarbons(atomsFormingBenzene);

        // filter only those 6 carbons that are in circle together with a double bond
        if (atomsFormingBenzene.size() == 6) {
            sortBenzenCarbons(atomsFormingBenzene);
        } else { // residue doesn't contain benzene
            atomsFormingBenzene.clear();
        }

        return atomsFormingBenzene;
    }

    /**
     * Leaves only carbons that form Benzene core.
     *
     * @param atoms
     */
    private static void filterBenzenCarbons(List<Atom> atoms) {
        List<Atom> toRemove = new ArrayList<>();
        for (Atom atom : atoms) {
            if (atom.isCarbon()) {
                short count = 0;
                Set<Atom> usedAtoms = new HashSet<>();
                for (Bond bond : atom.getBonds()) {
                    Atom otherAtom = bond.getOtherAtom(atom);
                    if (!usedAtoms.contains(otherAtom)) { // ignore bonds that goes in both directions
                        if (!otherAtom.isCarbon()) {
                            //toRemove.add(oa);
                        } else if (atoms.contains(otherAtom)) {
                            usedAtoms.add(otherAtom);
                            count++;
                        }
                    }
                }

                if (count < 2) {
                    toRemove.add(atom);
                }
            } else {
                toRemove.add(atom);
            }
        }

        if (!toRemove.isEmpty()) {
            for (Atom tr : toRemove) {
                atoms.remove(tr);
            }

            filterBenzenCarbons(atoms);
        }
    }

    /**
     * Sorting of atoms as they go around the circle.
     *
     * @param atoms
     */
    private static void sortBenzenCarbons(List<Atom> atoms) {
        List<Atom> tmp = new ArrayList<>(atoms);
        atoms.clear();

        Atom workingAtom = tmp.get(0);
        tmp.remove(workingAtom);
        atoms.add(workingAtom);

        while (!tmp.isEmpty()) {
            for (Bond b : workingAtom.getBonds()) {
                Atom oa = b.getOtherAtom(workingAtom);

                if (oa.isCarbon() && tmp.contains(oa)) {
                    tmp.remove(oa);
                    atoms.add(oa);
                    workingAtom = oa;
                }
            }
        }
    }

    /**
     * Retrieves the center point of selected structures.
     *
     * @param structures
     * @return
     */
    public static Vector3f getCenter(Collection<Structure> structures) {
        // computes the center of selected structures
        Vector3f center = new Vector3f();
        for (Structure structure : structures) {
            center.add(StructureHelper.getCenterOfAtoms(structure.getAtoms()));
        }
        center.scale(1f / structures.size());

        return center;
    }

    /**
     * Returns atoms for a structure {@code element}.
     * 
     * @param element structure element
     * 
     * @return structure {@code element}'s atoms
     */
    public static List<Atom> getAtoms(StructureElement element) {
        if (element instanceof Chain) {
            return ((Chain) element).getAtoms();
        } else if (element instanceof Residue) {
            return ((Residue) element).getAtoms();
        } else if (element instanceof Atom) {
            return Collections.singletonList((Atom) element);
        } else {
            throw new IllegalArgumentException("unknown structure element " + element);
        }
    }
    
    /**
     * Returns a set of atoms for structure {@code elements}.
     * 
     * @param elements structure elements
     * 
     * @return atoms contained in {@code elements}
     */
    public static Set<Atom> getAtoms(Collection<? extends StructureElement> elements) {
        return elements.stream()
                .flatMap(e -> getAtoms(e).stream())
                .collect(Collectors.toSet());
    }
    
    /**
     * Retrieves atoms from the structure filtered by their serial numbers.
     * Atoms are in same order as the list of serial numbers.
     * <p>
     * TODO rename to findAtoms
     *
     * @param structure
     * @param serialNumbers
     * @return
     */
    public static List<Atom> getAtoms(Structure structure, List<Integer> serialNumbers) {
        List<Atom> result = new ArrayList<>();
        for (int serialNumber : serialNumbers) {
            result.add(structure.getAtomBySerialNumber(serialNumber));
        }
        return result;
    }

    /**
     * Finds atoms by their identifiers. For more info see
     * {@link Structure#findAtoms(String)}.
     *
     * @param structure
     * @param identifiers
     *
     * @return found atoms
     */
    public static Set<Atom> findAtoms(Structure structure, Collection<String> identifiers) {
        return findAtoms(structure.getAtoms(), identifiers, null);
    }

    /**
     * Finds atoms by their identifiers. For more info see
     * {@link Structure#findAtoms(String)}.
     *
     * @param structure
     * @param chainIdefs
     * @param atomIdefs
     * @param found identifiers for that an atom was found
     *
     * @return found atoms
     */
    public static Set<Atom> findAtoms(Structure structure, Collection<String> chainIdefs, Collection<String> atomIdefs, Set<String> found) {
        Set<Atom> foundAtoms = new LinkedHashSet<>(atomIdefs.size());

        Set<Chain> chains = findChains(structure, chainIdefs);
        for (Chain ch : chains) {
            Set<Atom> atoms = findAtoms(ch.getAtoms(), atomIdefs, found);
            foundAtoms.addAll(atoms);
        }

        return foundAtoms;
    }

    private static Set<Atom> findAtoms(Collection<Atom> atoms, Collection<String> identifiers, Set<String> found) {
        Set<Atom> allFoundAtoms = new LinkedHashSet<>(identifiers.size());
        for (String idef : identifiers) {
            Set<Atom> foundAtoms = Structure.findAtoms(atoms, idef);

            allFoundAtoms.addAll(foundAtoms);

            if (found != null && !foundAtoms.isEmpty()) {
                found.add(idef);
            }
        }

        return allFoundAtoms;
    }

    /**
     * Returns residues for a structure {@code element}.
     * 
     * @param element structure element
     * 
     * @return structure {@code element}'s residues
     */
    public static List<Residue> getResidues(StructureElement element) {
        if (element instanceof Atom) {
            return Collections.singletonList(((Atom) element).getResidue());
        } else if (element instanceof Residue) {
            return Collections.singletonList(((Residue) element));
        } else if (element instanceof Chain) {
            return ((Chain) element).getResidues();
        } else {
            throw new IllegalArgumentException("unknown structure element " + element);
        }
    }
    
    /**
     * Returns a set of residues for structure {@code elements}.
     * 
     * @param elements structure elements
     * 
     * @return residues containing or contained in {@code elements}
     */
    public static Set<Residue> getResidues(Collection<? extends StructureElement> elements) {
        return elements.stream()
                .flatMap(e -> getResidues(e).stream())
                .collect(Collectors.toSet());
    }
    
    /**
     * Retrieves residues according to atoms.
     *
     * @param atoms
     * @return
     */
    public static Set<Residue> getResidues(Set<Atom> atoms) {
        Set<Residue> residues = new HashSet<>();
        for (Atom a : atoms) {
            residues.add(a.getResidue());
        }
        return residues;
    }
    
    /**
     * Retrieves residues from the structure filtered by their serial numbers.
     * <p>
     * TODO rename to findResidues
     *
     * @param structure
     * @param serialNumbers
     * @return
     */
    public static Set<Residue> getResidues(Structure structure, Set<Integer> serialNumbers) {
        Set<Residue> residues = new HashSet<>(structure.getResidues());
        for (Iterator<Residue> residuesIt = residues.iterator(); residuesIt.hasNext();) {
            Residue residue = residuesIt.next();
            if (!serialNumbers.contains(residue.getSequenceNumber())) {
                residuesIt.remove();
            }
        }
        return residues;
    }

    /**
     * Finds residues by their identifiers. For more info see
     * {@link Structure#findResidues(String)}.
     *
     * @param structure
     * @param identifiers
     *
     * @return residues
     */
    public static Set<Residue> findResidues(Structure structure, Collection<String> identifiers) {
        return findResidues(structure.getResidues(), identifiers, null);
    }

    /**
     * Finds residues by their identifiers. For more info see
     * {@link Structure#findResidues(String)}.
     *
     * @param structure
     * @param chainIdefs
     * @param residueIdefs
     * @param found identifiers for that a residue was found
     *
     * @return residues
     */
    public static Set<Residue> findResidues(Structure structure, Set<String> chainIdefs, Collection<String> residueIdefs, Set<String> found) {
        Set<Residue> foundResidues = new LinkedHashSet<>(residueIdefs.size());

        Set<Chain> chains = findChains(structure, chainIdefs);
        for (Chain ch : chains) {
            Set<Residue> residues = findResidues(ch.getResidues(), residueIdefs, found);
            foundResidues.addAll(residues);
        }

        return foundResidues;
    }

    private static Set<Residue> findResidues(Collection<Residue> residues, Collection<String> identifiers, Set<String> found) {
        Set<Residue> allFoundResidues = new LinkedHashSet<>(identifiers.size());
        for (String idef : identifiers) {
            Set<Residue> foundResidues = Structure.findResidues(residues, idef);

            allFoundResidues.addAll(foundResidues);

            if (found != null && !foundResidues.isEmpty()) {
                found.add(idef);
            }
        }

        return allFoundResidues;
    }

    /**
     * Finds C-term residues.
     * 
     * @param structure
     * 
     * @return C-term residues or an empty set
     */
    public static Set<Residue> findCTermResidues(Structure structure) {
        return structure.getChains().stream()
                .map(c -> c.findCTermResidue())
                .filter(r -> r.isPresent())
                .map(r -> r.get())
                .collect(Collectors.toSet());
    }
    
    /**
     * Finds N-term residues.
     * 
     * @param structure
     * 
     * @return N-term residues or an empty set
     */
    public static Set<Residue> findNTermResidues(Structure structure) {
        return structure.getChains().stream()
                .map(c -> c.findNTermResidue())
                .filter(r -> r.isPresent())
                .map(r -> r.get())
                .collect(Collectors.toSet());
    }
    
    /**
     * Returns a chain for a structure {@code element}.
     *
     * @param atoms
     * @return
     */
    public static Chain getChain(StructureElement element) {
        if (element instanceof Atom) {
            return ((Atom) element).getChain();
        } else if (element instanceof Residue) {
            return ((Residue) element).getChain();
        } else if (element instanceof Chain) {
            return (Chain) element;
        } else {
            throw new IllegalArgumentException("unknown structure element " + element);
        }
    }

    /**
     * Finds chains by their identifiers. For more info see
     * {@link Structure#getChain(String)}.
     *
     * @param elements structure elements
     * 
     * @return chains containing {@code elements}
     */
    public static Set<Chain> getChains(Collection<? extends StructureElement> elements) {
        return elements.stream()
                .map(StructureHelper::getChain)
                .collect(Collectors.toSet());
    }
    
    /**
     * Finds chains by their identifiers. For more info see
     * {@link Structure#getChain(String)}.
     *
     * @param structure
     * @param identifiers
     *
     * @return residues
     */
    public static Set<Chain> findChains(Structure structure, Collection<String> identifiers) {
        return findChains(structure, identifiers, null);
    }

    /**
     * Finds chains by their identifiers. For more info see
     * {@link Structure#getChain(String)}.
     *
     * @param structure
     * @param identifiers
     * @param found found chain identifiers or {@code null} if not interested
     *
     * @return chains
     */
    public static Set<Chain> findChains(Structure structure, Collection<String> identifiers, Set<String> found) {
        Set<Chain> chains = new LinkedHashSet<>(identifiers.size());
        for (String idef : identifiers) {
            Chain chain = structure.getChain(idef);
            if (chain != null) {
                chains.add(chain);
                if (found != null) {
                    found.add(idef);
                }
            }
        }
        return chains;
    }

    /**
     * Deeply copies {@code origChain}. All sub-elements (residues, atoms) will
     * be also deeply copied.
     *
     * @param origChain original chain
     * @param atomSerialNumberGenerator atom serial number generator
     * @param residueCrossReferences residue cross references
     * 
     * @return deeply copied chain
     */
    public static Chain deeplyCopyChain(Chain origChain, Supplier<Integer> atomSerialNumberGenerator,
            Map<Residue, Residue> residueCrossReferences) {
        
        Structure structure = origChain.getStructure();

        Chain newChain = new Chain();
        newChain.setStructure(structure);

        Map<Atom, Atom> atomCrossReferences = new HashMap<>();

        for (Residue origResidues : origChain.getResidues()) {
            Residue newResidue = Residue.newInstance(origResidues, newChain, false);
            // AJ: not needed, atoms not copied
//            newResidue.removeAllAtoms();

            for (Atom origAtom : origResidues.getAllAtoms()) {
                Atom newAtom = Atom.newInstance(origAtom, newResidue);
                
                // generate unique serial number, see Chain.atoms
                newAtom.setSerialNumber(atomSerialNumberGenerator.get());
                
                // add atom to resiude, chain and structure, ID is generated
                newResidue.addAtom(newAtom);
                
                atomCrossReferences.put(origAtom, newAtom);
                structure.getAtomPositions()
                        .addPosition(structure.getCurrentKeyFrameSafe(), new Vector3f(origAtom.getPosition()));
            }
            
            newChain.addResidue(newResidue);
            residueCrossReferences.put(newResidue, origResidues);
        }

        // copy all bonds
        for (Bond b : origChain.getBonds()) {
            Bond newBond = new Bond(atomCrossReferences.get(b.getFirstAtom()), atomCrossReferences.get(b.getSecondAtom()));
            newChain.addBond(newBond);
        }

        return newChain;
    }
    
    /**
     * Replaces the residue with a new one.
     *
     * @param oldResidue
     * @param atomsPositions
     */
    public static void replaceResidue(Residue oldResidue, List<Vector3f> atomsPositions) {
        Structure structure = oldResidue.getStructure();

        // replace residues
        structure.removeResidue(oldResidue);
        Residue newResidue = Residue.newInstance(oldResidue, oldResidue.getChain());
        oldResidue.getChain().addResidue(newResidue);

        // add atoms to atomPositions
        for (int i = 0; i < newResidue.getAtoms().size(); i++) {
            Atom a = newResidue.getAtoms().get(i);
            a.setId(structure.generateAtomId());
            structure.addAtom(a);
            structure.getAtomPositions().addPosition(structure.getCurrentKeyFrameSafe(), atomsPositions.get(i));
        }
    }

    /**
     * Removes hydrogen atoms from the structure.
     *
     * @param structure modified structure
     * @return removed hydrogen atoms
     */
    public static Set<Atom> removeHydrogenAtoms(Structure structure) {
        Set<Atom> removedAtoms = new HashSet<>();
        structure.getAtoms().stream()
                .filter((a) -> (a.isHydrogen()))
                .forEachOrdered((a) -> {
                    removedAtoms.add(a);
                });

        structure.removeAtoms(removedAtoms);
        structure.updateAtomPositions();
        // present element types are refreshed
        structure.refreshPresentElementTypes();

        return removedAtoms;
    }

    /**
     * Removes water residues from the structure.
     *
     * @param structure
     * @return remove water residues
     */
    public static List<Residue> removeWaterResidues(Structure structure) {
        List<Residue> removedResidues = new ArrayList<>();

        for (Residue residue : structure.getWaterResidues()) {
            removedResidues.add(Residue.newInstance(residue, residue.getChain()));
        }

        Set<Atom> removedAtoms = new HashSet<>();
        for (Residue residue : structure.getWaterResidues()) {
            if (residue.isSolvent()) {
                // remove all atoms of the residue (the residue (and chain) is then automatically removed)
                removedAtoms.addAll(residue.getAllAtoms());
            }
        }

        if (!removedAtoms.isEmpty()) {
            structure.removeAtoms(removedAtoms);
            structure.updateAtomPositions();
            // present element types are refreshed
            structure.refreshPresentElementTypes();
        }

        return removedResidues;
    }

    /**
     * Removes all ligands from the structure.
     *
     * @param structure
     * @return removed ligand residues
     */
    public static List<Residue> removeLigands(Structure structure) {
        Set<String> ligands = new HashSet<>();
        for (Residue r : structure.getLigands()) {
            ligands.add(r.getIdentifier());
        }

        return removeLigands(structure, ligands);
    }

    /**
     * Removes ligands from the structure.
     *
     * @param structure
     * @param residueIdefs
     * @return removed ligand residues
     */
    public static List<Residue> removeLigands(Structure structure, Set<String> residueIdefs) {
        List<Residue> removedResidues = new ArrayList<>();

        for (Residue residue : structure.getResidues()) {
            if (residueIdefs.contains(residue.getIdentifier()) || residueIdefs.contains(residue.toString())) {
                removedResidues.add(residue);
            }
        }

        Set<Atom> removedAtoms = new HashSet<>();
        for (int i = removedResidues.size() - 1; i >= 0; i--) {
            // removing only residues
            Residue residue = removedResidues.get(i);
            removedAtoms.addAll(residue.getAllAtoms());
        }

        structure.removeAtoms(removedAtoms);
        structure.updateAtomPositions();
        // present element types are refreshed
        structure.refreshPresentElementTypes();

        return removedResidues;
    }

}
