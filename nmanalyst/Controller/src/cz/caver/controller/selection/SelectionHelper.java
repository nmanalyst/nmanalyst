package cz.caver.controller.selection;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.chemistry.Chemistry;
import com.caversoft.structure.chemistry.ResidueType;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.console.command.CommandHelper;
import com.caversoft.core.math.geometry.utilities.VectorUtilities;
import com.caversoft.core.utilities.strings.StringUtilities;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Vector3f;
import org.apache.commons.lang3.math.NumberUtils;
import org.openide.util.Lookup;

/**
 *
 * @author Ondrej Strnad <author07@nmanalyst.invalid>
 * @author Adam Jurcik <author06@nmanalyst.invalid>
 */
public class SelectionHelper {

    private static StructureController structureController = Lookup.getDefault().lookup(StructureController.class);
    private static SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);

    /**
     * Selects atoms from provided collection within the given distance in the 
     * given snapshot.
     * @param atoms
     * @param pos
     * @param distance
     * @param snapId
     * @return 
     */
    public static Set<Atom> selectAtomsWithinDistance(Collection<Atom> atoms, Vector3f pos, float distance, int snapId) {
        Set<Atom> selected = new HashSet<>();
        
        for(Atom a : atoms) {
            if(VectorUtilities.distance(a.getPosition(snapId), pos) < distance) {
                selected.add(a);
            }
        }
        
        return selected;
    }
    
    /**
     * Selects relevant structures according to the provided identifier.
     *
     * @param idef
     * @return
     */
    public static Set<Structure> selectStructures(String idef) {
        Set<Structure> selectedStructures = new HashSet<>();

        HashSet<String> idefs = new HashSet<>(Arrays.asList(idef.toLowerCase().split(",")));

        if (CommandHelper.ALL.equals(idef)) {
            selectedStructures.addAll(structureController.getStructures());
        } else {
            for (Structure struct : structureController.getStructures()) {
                if (idefs.contains(struct.toString().toLowerCase())) {
                    selectedStructures.add(struct);
                }
            }
        }

        return selectedStructures;
    }

    /**
     *
     * @param idef
     * @return
     */
    public static Structure selectStructure(String idef) {
        Set<Structure> structures = selectStructures(idef);

        if (structures.isEmpty()) {
            return null;
        } else {
            return structures.iterator().next();
        }
    }

    /**
     *
     * @param structure
     * @param elementType
     * @param identifiers
     * @return
     */
    public static Set<StructureElement> selectStructureElements(Structure structure,
            String elementType,
            String identifiers) {
        return selectStructureElements(structure, elementType, identifiers, null, null, null);
    }

    /**
     * Finds for all structure elements according to the specified 'elementType'
     * that match the 'match' parameter in the given structure. Search can be
     * constrained for several 'chains' only. 'allKeys' container contains all
     * keys that were selected 'usedKeys' container contains all keys that pass
     * the 'match' parameters.
     *
     * @param structure
     * @param elementType
     * @param identifiers
     * @param chain
     * @param usedKeys
     * @param allKeys
     * @return
     */
    public static Set<StructureElement> selectStructureElements(Structure structure,
            String elementType,
            String identifiers,
            Chain chain,
            Set<String> usedKeys,
            Set<String> allKeys) {
        Set<StructureElement> elements = new HashSet<>();

        String[] idefs = identifiers.split(",");
        for (int i = 0; i < idefs.length; i++) {
            String idef = idefs[i];
            if (idef.contains("-")) { // range eg. 10-20
                idef = idef.replace(" ", "");
                String from = idef.substring(0, idef.indexOf("-"));
                String to = idef.substring(idef.indexOf("-") + 1);

                switch (elementType.toLowerCase()) {
                    case CommandHelper.ATOM:
                        Atom fromA = findClosestFollowingAtom(structure, chain, from);
                        Atom toA = findClosestPreceedingAtom(structure, chain, to);

                        // there is no atom in the given interval
                        if (fromA == null || toA == null || fromA.getSerialNumber() > Integer.parseInt(to) || toA.getSerialNumber() < Integer.parseInt(from)) {
                            return elements;
                        }

                        List<Atom> filteredA;

                        if (chain == null) {
                            filteredA = structure.getAtoms();
                        } else {
                            filteredA = chain.getAtoms();
                        }

                        List<Atom> atoms = SelectionHelper.<Atom>getElementRange(filteredA, fromA, toA);

                        // store all selected keys
                        if (usedKeys != null && allKeys != null) {
                            for (Atom atom : atoms) {
                                usedKeys.add(Integer.toString(atom.getSerialNumber()));
                                allKeys.add(Integer.toString(atom.getSerialNumber()));
                            }
                        }

                        elements.addAll(atoms);
                        break;
                    case CommandHelper.RESIDUE:
                        Residue fromR = findClosestFollowingResidue(structure, chain, from);
                        Residue toR = findClosestPreceedingResidue(structure, chain, to);

                        // there is no residue in the given interval
                        if (fromR == null || toR == null || fromR.getSequenceNumber() > Integer.parseInt(to) || toR.getSequenceNumber() < Integer.parseInt(from)) {
                            return elements;
                        }

                        List<Residue> filteredR;

                        if (chain == null) {
                            filteredR = structure.getResidues();
                        } else {
                            filteredR = chain.getResidues();
                        }

                        List<Residue> residues = SelectionHelper.<Residue>getElementRange(filteredR, fromR, toR);

                        // store all selected keys
                        if (usedKeys != null && allKeys != null) {
                            for (Residue residue : residues) {
                                usedKeys.add(residue.getSequenceIdef());
                                allKeys.add(residue.getSequenceIdef());
                            }
                        }

                        elements.addAll(residues);
                        break;
                    case CommandHelper.CHAIN:
                        Chain fromC = structure.getChain(from);
                        Chain toC = structure.getChain(to);

                        elements.addAll(SelectionHelper.<Chain>getElementRange((chain == null ? structure.getChains() : new ArrayList<>(Arrays.asList(chain))), fromC, toC));
                        break;
                }
            } else {
                Set<Chain> chains = null;

                if (chain != null) {
                    chains = new HashSet<>(Arrays.asList(chain));
                }


                // select the proper chain if required
                if (idef.contains(":")) {
                    String[] splitted = idef.split(":");
                    Chain ch = structure.getChain(splitted[0]);

                    if (ch != null) {
                        chains = new HashSet<>();
                        chains.add(ch);
                    }

                    idef = splitted[1];
                }
                switch (elementType.toLowerCase()) {
                    case CommandHelper.ATOM:
                        elements.addAll(selectAtoms(idef, structure, chains, usedKeys, allKeys));
                        break;
                    case CommandHelper.RESIDUE:
                        elements.addAll(selectResidues(idef, structure, chains, usedKeys, allKeys));
                        break;
                    case CommandHelper.CHAIN:
                        elements.add(structure.getChain(idef));
                        break;
                }
            }
        }
        return elements;
    }

    /**
     * Returns atoms contained in specified chains only.
     *
     * @param atoms
     * @param chains
     * @return
     */
    private static List<Atom> filterAtomsByChains(List<Atom> atoms, Set<Chain> chains) {
        List<Atom> selected = new ArrayList<>();

        for (Atom a : atoms) {
            if (chains == null || chains.contains(a.getResidue().getChain())) {
                selected.add(a);
            }
        }

        return selected;
    }

    /**
     * Finds the closest atom equal or after in sequence according to
     * {@literal  idef} in given chain (if specified).
     *
     * @param structure
     * @param chain
     * @param idef
     * 
     * @return
     */
    public static Atom findClosestFollowingAtom(Structure structure, Chain chain, String idef) {
//        Set<Atom> atoms = structure.findAtoms(idef);
//
//        if (!atoms.isEmpty()) {
//            return atoms.iterator().next();
//        }
//
//        if (StringUtilities.isNumeric(idef)) {
//            int sernum = Integer.parseInt(idef);
//
//            List<Atom> searchAtoms = (chain == null ? structure.getAtoms() : chain.getAtoms());
//            for (Atom atom : searchAtoms) {
//                if (atom.getSerialNumber() > sernum) {
//                    return atom;
//                }
//            }
//
//        }
//
//        return null;
        
        if (StringUtilities.isNumeric(idef)) {
            int atomsSerialNumber = Integer.parseInt(idef);
            if (chain != null) {
                Atom atom = chain.getAtom(atomsSerialNumber);
                if (atom != null) {
                    return atom;
                }
            }
            
            List<Atom> atomsToSearch = new ArrayList<>();
            if (chain != null) {
                atomsToSearch.addAll(chain.getAtoms());
            } else {
                atomsToSearch.addAll(structure.getAtoms());
            }

            for (Atom atom : atomsToSearch) {
                if (atom.getSerialNumber() > atomsSerialNumber) {
                    return atom;
                }
            }
        }

        return null;
    }

    /**
     * Finds the closest residue equal or after in sequence according to
     * {@literal idef} in given chain (if specified).
     *
     * @param structure
     * @param chain
     * @param idef
     * 
     * @return
     */
    public static Residue findClosestFollowingResidueOriginal(Structure structure, Chain chain, String idef) {
        Set<Residue> residues = new HashSet<>();
        if (chain != null) {
            residues.add(chain.getResidue(idef));
        } else {
            residues.addAll(structure.findResidues(idef));
        }

        if (!residues.isEmpty()) {
            return residues.iterator().next();
        }

        if (StringUtilities.isNumeric(idef)) {
            int seqId = Integer.parseInt(idef);

            List<Residue> searchResidues = new ArrayList<>();
            if (chain == null) {
                searchResidues.addAll(structure.getResidues());
            } else {
                searchResidues.add(chain.getResidue(idef));
            }

            for (Residue residue : searchResidues) {
                if (residue.getSequenceNumber() > seqId) {
                    return residue;
                }
            }
        }

        return null;
    }

    /**
     * Finds the closest residue equal or after in sequence according to
     * {@literal idef} in given chain (if specified).
     *
     * @param structure
     * @param chain
     * @param idef
     * 
     * @return
     */
    public static Residue findClosestFollowingResidue(Structure structure, Chain chain, String idef) {
        if (chain != null) {
            Residue residue = chain.getResidue(idef);
            if (residue != null) {
                return residue;
            }
        }
        
        List<Residue> residuesToSearch = new ArrayList<>();
        if (chain != null) {
            residuesToSearch.addAll(chain.getResidues());
        } else {
            residuesToSearch.addAll(structure.getResidues());
        }
        
        if (StringUtilities.isNumeric(idef)) {
            int seqId = Integer.parseInt(idef);
            for (Residue residue : residuesToSearch) {
                if (residue.getSequenceNumber() > seqId) {
                    return residue;
                }
            }
        }

        return null;
    }

    /**
     * Finds the closest atom equal or before in sequence according to
     * {@literal  idef} in given chain (if specified).
     *
     * @param structure
     * @param idef
     * @return
     */
    /**
     * Finds the closest atom equal or before in sequence according to
     * {@literal  idef} in given chain (if specified).
     *
     * @param structure
     * @param idef
     * @return
     */
    public static Atom findClosestPreceedingAtom(Structure structure, Chain chain, String idef) {
//        Set<Atom> atoms = structure.findAtoms(idef);
//
//        if (!atoms.isEmpty()) {
//            return atoms.iterator().next();
//        }
//
//        if (StringUtilities.isNumeric(idef)) {
//            int sernum = Integer.parseInt(idef);
//
//            List<Atom> searchAtoms = (chain == null ? structure.getAtoms() : chain.getAtoms());
//            for (int i = searchAtoms.size() - 1; i >= 0; i--) {
//                Atom atom = searchAtoms.get(i);
//
//                if (atom.getSerialNumber() < sernum) {
//                    return atom;
//                }
//            }
//
//        }
        
        if (StringUtilities.isNumeric(idef)) {
            int atomsSerialNumber = Integer.parseInt(idef);
            if (chain != null) {
                Atom atom = chain.getAtom(atomsSerialNumber);
                if (atom != null) {
                    return atom;
                }
            }
            
            List<Atom> atomsToSearch = new ArrayList<>();
            if (chain != null) {
                atomsToSearch.addAll(chain.getAtoms());
            } else {
                atomsToSearch.addAll(structure.getAtoms());
            }

            for (int i = atomsToSearch.size() - 1; i >= 0; i--) {
                Atom atom = atomsToSearch.get(i);
                if (atom.getSerialNumber() < atomsSerialNumber) {
                    return atom;
                }
            }
        }
        
        return null;
    }

    /**
     * Finds the closest residue equal or before in sequence according to
     * {@literal  idef} in given chain (if specified).
     *
     * @param structure
     * @param idef
     * @return
     */
    public static Residue findClosestPreceedingResidueOriginal(Structure structure, Chain chain, String idef) {
        Set<Residue> residues = new HashSet<>();
        if (chain != null) {
            residues.add(chain.getResidue(idef));
        } else {
            residues.addAll(structure.findResidues(idef));
        }

        if (!residues.isEmpty()) {
            return residues.iterator().next();
        }

        if (StringUtilities.isNumeric(idef)) {
            int seqId = Integer.parseInt(idef);

            List<Residue> searchResidues = (chain == null ? structure.getResidues() : chain.getResidues());
            for (int i = searchResidues.size() - 1; i >= 0; i--) {
                Residue residue = searchResidues.get(i);

                if (residue.getSequenceNumber() < seqId) {
                    return residue;
                }
            }
        }
        return null;
    }

    /**
     * Finds the closest residue equal or before in sequence according to
     * {@literal  idef} in given chain (if specified).
     *
     * @param structure
     * @param idef
     * @return
     */
    public static Residue findClosestPreceedingResidue(Structure structure, Chain chain, String idef) {
//        Set<Residue> residues = new HashSet<>();
//        if(chain != null) {
//            residues.add(chain.getResidue(idef));
//        } else {
//            residues.addAll(structure.findResidues(idef));
//        }        
//
//        if (!residues.isEmpty()) {
//            return residues.iterator().next();
//        }
//
//        if (StringUtilities.isNumeric(idef)) {
//            int seqId = Integer.parseInt(idef);
//
//            List<Residue> searchResidues = (chain == null ? structure.getResidues() : chain.getResidues());
//            for (int i = searchResidues.size() - 1; i >= 0; i--) {
//                Residue residue = searchResidues.get(i);
//
//                if (residue.getSequenceNumber() < seqId) {
//                    return residue;
//                }
//            }
//        }
        
        if (chain != null) {
            Residue residue = chain.getResidue(idef);
            if (residue != null) {
                return residue;
            }
        }
        
        List<Residue> residuesToSearch = new ArrayList<>();
        if (chain != null) {
            residuesToSearch.addAll(chain.getResidues());
        } else {
            residuesToSearch.addAll(structure.getResidues());
        }
        
        if (StringUtilities.isNumeric(idef)) {
            int seqId = Integer.parseInt(idef);
            for (int i = residuesToSearch.size() - 1; i >= 0; i--) {
                Residue currentResidue = residuesToSearch.get(i);
                if (currentResidue.getSequenceNumber() < seqId) {
                    return currentResidue;
                }
            }
        }

        return null;
    }

    /**
     * Returns residues contained in specified chains only.
     *
     * @param residues
     * @param chains
     * @return
     */
    private static List<Residue> filterResiduesByChains(List<Residue> residues, Set<Chain> chains) {
        List<Residue> selected = new ArrayList<>();

        for (Residue r : residues) {
            if (chains == null || chains.contains(r.getChain())) {
                selected.add(r);
            }
        }

        return selected;
    }

    /**
     * Loop through all selections and select those that are listed.
     *
     * @param selectionsNames
     * @return
     */
    public static Set<GlobalSelection> selectSelectionsByName(String[] selectionsNames) {
        Set<GlobalSelection> selections = new HashSet<>();

        for (String selName : selectionsNames) {
            GlobalSelection sel = selectionController.getSelection(selName);

            if (sel != null) {
                selections.add(sel);
            }
        }

        return selections;
    }

    /**
     * Retrieves a sublist of elements from given list.
     *
     * @param <T>
     * @param elements
     * @param from
     * @param to
     * @return
     */
    public static <T extends StructureElement> List<T> getElementRange(List<T> elements, T from, T to) {
        List<T> selected = new ArrayList<>();

        if (from != null && to != null) {
            int indexFrom = elements.indexOf(from);
            int indexTo = elements.indexOf(to);

            if (indexFrom > -1 && indexTo > -1) {
                for (int i = indexFrom; i <= indexTo; i++) {
                    selected.add(elements.get(i));
                }
            }
        }

        return selected;
    }

    /**
     * Finds for all residues that match the 'match' parameter in the given
     * structure. Search can be constrained for several 'chains' only. 'allKeys'
     * container contains all keys that were selected 'usedKeys' container
     * contains all keys that pass the 'match' parameters.
     *
     * @param match
     * @param structure
     * @param chains
     * @param usedKeys
     * @param allKeys
     * @return
     */
    public static Set<Residue> selectResidues(String match, Structure structure, Set<Chain> chains, Set<String> usedKeys, Set<String> allKeys) {
        String[] sRess = null;

        if (match.length() > 0) {
            sRess = match.toLowerCase().replace(" ", "").split(",");

            if (allKeys != null) {
                allKeys.addAll(Arrays.asList(sRess));
            }
        }

        // selection of residues
        Set<Residue> residuesToSelect = new HashSet<>();
        if (sRess != null) {
            for (Residue res : structure.getResidues()) {
                if (chains != null
                        && !chains.contains(res.getChain())) {
                    continue;
                }

                ResidueType rType = Chemistry.getResidueType(res.getIdentifier());
                if (rType == null) {
                    continue;
                }

                String resName = res.getIdentifier().toLowerCase();
                String sequenceNum = Integer.toString(res.getSequenceNumber());
                String resIdef = rType.getShortcut().toLowerCase() + sequenceNum;

                for (String s : sRess) {
                    if (resName.contains(s)
                            || resIdef.equals(s)
                            || sequenceNum.equals(s)) {

                        if (usedKeys != null) {
                            usedKeys.add(s);
                        }

                        residuesToSelect.add(res);
                        break;
                    }
                }
            }
        }

        return residuesToSelect;
    }

    /**
     *
     * @param match
     * @param structure
     * @param chains
     * @param usedKeys
     * @param allKeys
     * @return
     */
    public static Set<Atom> selectAtoms(String match, Structure structure, Set<Chain> chains, Set<String> usedKeys, Set<String> allKeys) {
        String[] sAtms = null;

        if (match.length() > 0) {
            sAtms = match.toLowerCase().replace(" ", "").split(",");

            if (allKeys != null) {
                allKeys.addAll(Arrays.asList(sAtms));
            }
        }

        Set<Atom> atomsToSelect = new HashSet<>();
        if (sAtms != null) {
            for (Atom atom : structure.getAtoms()) {
                if (chains != null&& !chains.contains(atom.getChain())) {
                    continue;
                }

                String atomName = atom.getName().toLowerCase().replace(" ", "");
                String atomIdef = atomName + atom.getSerialNumber();
                String atomElementIdef = atom.getType().getIdentifier().toLowerCase().replace(" ", "") + atom.getSerialNumber();

                for (String string : sAtms) {
                    if (Integer.toString(atom.getSerialNumber()).equals(string)
                            || (!NumberUtils.isDigits(string) && atomName.equals(string)) 
                            || (!NumberUtils.isDigits(string) && atomName.contains(string))
                            || (!NumberUtils.isDigits(string) && atomElementIdef.equals(string))
                            || atomIdef.equals(string)) {

                        if (usedKeys != null) {
                            usedKeys.add(string);
                        }

                        atomsToSelect.add(atom);
                        break;
                    }
                }
            }
        }

        return atomsToSelect;
    }
}
