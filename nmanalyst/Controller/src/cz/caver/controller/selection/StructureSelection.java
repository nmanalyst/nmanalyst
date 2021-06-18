package cz.caver.controller.selection;

import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.color.ColorableStructure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.structure.primary.Bond;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Representation of selection on single structure. Part of global selection
 * (don't use separately).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author06@nmanalyst.invalid">Adam Jurčík</a>
 */
public class StructureSelection extends ColorableStructure implements Selection {

    /**
     * Related global selection.
     */
    private GlobalSelection selection;
    /**
     * Related structure.
     */
    private Structure structure;
    /**
     * Contains completely selected elements (all their subelements are
     * selected).
     */
    private Set<Atom> selectedAtoms;
    private Set<Residue> selectedResidues;
    private Set<Chain> selectedChains;
    /**
     * Contains partially selected elements (they have some selected
     * subelements, but the element itself is not selected).
     */
    private Set<Residue> partiallySelectedResidues;
    private Set<Chain> partiallySelectedChains;
    // TODO remove, implement as fine grained event
    private boolean selectionChanged = false;

    public StructureSelection(Structure structure, GlobalSelection selection) {
        this.structure = structure;
        this.selection = selection;

        selectedAtoms = new HashSet<>();
        selectedResidues = new HashSet<>();
        selectedChains = new HashSet<>();

        partiallySelectedResidues = new HashSet<>();
        partiallySelectedChains = new HashSet<>();
    }

    public GlobalSelection getGlobalSelection() {
        return selection;
    }

    public void setGlobalSelection(GlobalSelection globalSelection) {
        this.selection = globalSelection;
    }

    public Structure getStructure() {
        return structure;
    }

    public void setStructure(Structure structure) {
        this.structure = structure;
    }

    /**
     * Selection has been changed indication.
     *
     * @return whether the selection was changed
     */
    public boolean isChanged() {
        return selectionChanged;
    }
    
    /**
     * This is used when we need to indicate that the surface was recomputed after
     * the selection was changed.
     * @param changed 
     */
    public void cancelChanged() {
        selectionChanged = false;
    }

    /**
     * Indication whether the selection contains an element or not.
     * @return 
     */
    public boolean isEmpty() {
        return selectedAtoms.isEmpty() && selectedResidues.isEmpty() && selectedChains.isEmpty();
    }
    
    /**
     * Indicated whether the selection has been changed. Important when the
     * selection is visualized as a surface - indication to surface
     * recomputation.
     */
    public void selectionChanged() {
        this.selectionChanged = true;
    }

    /**
     * Adds given atom to selection.
     *
     * @param atom
     */
    private void addToSelection(Atom atom) {
        selectedAtoms.add(atom);
        addPresentAtomElement(atom);
        addPresentResidueType(atom.getResidue());
        addPresentChain(atom.getChain());
        selectionChanged = true;
    }

    /**
     * Adds given residue to selection.
     *
     * @param residue
     */
    private void addToSelection(Residue residue) {
        selectedResidues.add(residue);
        for (Atom atom : residue.getAtoms()) {
            addPresentAtomElement(atom);
        }
        addPresentResidueType(residue);
        addPresentChain(residue.getChain());
        selectionChanged = true;
    }

    /**
     * Adds given chain to selection.
     *
     * @param chain
     */
    private void addToSelection(Chain chain) {
        selectedChains.add(chain);
        for (Residue residue : chain.getResidues()) {
            addPresentResidueType(residue);
            for (Atom atom : residue.getAtoms()) {
                addPresentAtomElement(atom);
            }
        }
        addPresentChain(chain);
        selectionChanged = true;
    }

    /**
     * Removes given atom from selection.
     *
     * @param atom
     */
    private void removeFromSelection(Atom atom) {
        selectedAtoms.remove(atom);
        selectionChanged = true;
    }

    /**
     * Removes given residue from selection.
     *
     * @param residue
     */
    private void removeFromSelection(Residue residue) {
        selectedResidues.remove(residue);
        selectionChanged = true;
    }

    /**
     * Completely selects given chain.
     *
     * @param chain
     */
    private void removeFromSelection(Chain chain) {
        selectedChains.remove(chain);
        selectionChanged = true;
    }

    /**
     * Determines if given atom is present in selection.
     *
     * @param atom
     * @return true if atom is present in selection, false otherwise
     */
    private boolean isInSelection(Atom atom) {
        return selectedAtoms.contains(atom);
    }

    /**
     * Determines if given residue is present in selection.
     *
     * @param residue
     * @return true if residue is present in selection, false otherwise
     */
    private boolean isInSelection(Residue residue) {
        return selectedResidues.contains(residue);
    }

    /**
     * Determines if given chain is present in selection.
     *
     * @param chain
     * @return true if chain is present in selection, false otherwise
     */
    private boolean isInSelection(Chain chain) {
        return selectedChains.contains(chain);
    }

    /**
     * Test if given residue is partially selected, i.e. some of its atoms are
     * completely selected.
     *
     * @param residue
     * @return
     */
    public boolean isPartiallySelected(Residue residue) {
        return partiallySelectedResidues.contains(residue);
    }

    /**
     * Test if given chain is partially selected, i.e. some of its residues are
     * partially or completely selected.
     *
     * @param chain
     * @return
     */
    private boolean isPartiallySelected(Chain chain) {
        return partiallySelectedChains.contains(chain);
    }

    /**
     * Checks if given atom has any parent in selection.
     *
     * @param atom
     * @return
     */
    private boolean hasSelectedParents(Atom atom) {
        return (isInSelection(atom.getResidue()) || isInSelection(atom.getChain()));
    }

    /**
     * Checks if given residue has any parent in selection.
     *
     * @param residue
     * @return
     */
    private boolean hasSelectedParents(Residue residue) {
        return isInSelection(residue.getChain());
    }

    /**
     * Determines whether residue has any selected children.
     *
     * @param residue
     * @return
     */
    private boolean hasSelectedChildren(Residue residue) {
        if (isInSelection(residue)) {
            return true;
        }
        for (Atom atom : residue.getAtoms()) {
            if (isInSelection(atom)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if any of atom's siblings is in completely selected.
     *
     * @param atom
     * @return true if one or more siblings are selected, false if none sibling
     * is selected
     */
    private boolean hasSelectedSiblings(Atom atom) {
        for (Atom a : atom.getResidue().getAtoms()) {
            if (!a.equals(atom)) {
                if (isInSelection(a)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Checks if any of residue's siblings is in completely selected.
     *
     * @param residue
     * @return true if one or more siblings are selected, false if none sibling
     * is selected
     */
    private boolean hasSelectedSiblings(Residue residue) {
        for (Residue r : getResidues()) {
            if (!r.equals(residue)) {
                if (r.getChain().equals(residue.getChain())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Indicates whether all siblings of given atom (including the atom) are
     * selected.
     *
     * @param atom
     * @return
     */
    private boolean hasAllSiblingsSelected(Atom atom) {
        return selectedAtoms.containsAll(atom.getResidue().getAtoms());
    }

    /**
     * Indicates whether all siblings of given residue (including the residue)
     * are selected.
     *
     * @param residue
     * @return
     */
    private boolean hasAllSiblingsSelected(Residue residue) {
        return selectedResidues.containsAll(residue.getChain().getResidues());
    }

    /**
     * Sets parents of given atom as partially selected.
     *
     * @param atom
     */
    private void partiallySelectParents(Atom atom) {
        if (!isPartiallySelected(atom.getResidue())) {
            partiallySelectedResidues.add(atom.getResidue());
        }
        if (!isPartiallySelected(atom.getChain())) {
            partiallySelectedChains.add(atom.getChain());
        }
    }

    /**
     * Sets parents of given residue as partially selected.
     *
     * @param residue
     */
    private void partiallySelectParents(Residue residue) {
        if (!isPartiallySelected(residue.getChain())) {
            partiallySelectedChains.add(residue.getChain());
        }
    }

    /**
     * Determines whether chain has any selected children.
     *
     * @param chain
     * @return
     */
    private boolean hasSelectedChildren(Chain chain) {
        if (isInSelection(chain)) {
            return true;
        }
        for (Residue residue : chain.getResidues()) {
            if (isInSelection(residue)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks if atom and its siblings are selected. In that case deselects them
     * and sets parent residue as selected. Then checks selection on the residue
     * level.
     *
     * @param atom
     */
    private void mergeSelectionUp(Atom atom) {
        // if all atoms in the residue are selected
        if (hasAllSiblingsSelected(atom)) {
            // all atoms are deselected
            selectedAtoms.removeAll(atom.getResidue().getAtoms());
            // residue is completely selected
            addToSelection(atom.getResidue());
            partiallySelectedResidues.remove(atom.getResidue());
        }
        // same for the residue
        if (hasAllSiblingsSelected(atom.getResidue())) {
            selectedResidues.removeAll(atom.getChain().getResidues());
            addToSelection(atom.getChain());
            partiallySelectedChains.remove(atom.getChain());
        }
    }

    /**
     * Checks if residue and its siblings are selected. In that case deselects
     * them and sets parent residue as selected.
     *
     * @param residue
     */
    private void mergeSelectionUp(Residue residue) {
        // if all residues in the molecule are selected
        if (hasAllSiblingsSelected(residue)) {
            selectedResidues.removeAll(residue.getChain().getResidues());
            addToSelection(residue.getChain());
            partiallySelectedChains.remove(residue.getChain());
        }
    }

    /**
     * Deselects all elements belonging to given residue.
     *
     * @param residue
     */
    private void deselectSubtree(Residue residue) {
        for (Atom atom : residue.getAtoms()) {
            if (isInSelection(atom)) {
                removeFromSelection(atom);
            }
        }
        partiallySelectedResidues.remove(residue);
    }

    /**
     * Deselects all elements belonging to given chain.
     *
     * @param chain
     */
    private void deselectSubtree(Chain chain) {
        for (Residue residue : chain.getResidues()) {
            if (isInSelection(residue)) {
                removeFromSelection(residue);
                deselectSubtree(residue);
            }
        }
        partiallySelectedChains.remove(chain);
    }

    /**
     * Deselects directly selected element (such element, that is contained in
     * this.selection) and corrects paths with partially selected elements
     *
     * @param atom
     */
    private void deselectCompletely(Atom atom) {
        removeFromSelection(atom);
        if (!hasSelectedSiblings(atom)) {
            partiallySelectedResidues.remove(atom.getResidue());
        }
        if (!hasSelectedSiblings(atom.getResidue())) {
            partiallySelectedChains.remove(atom.getChain());
        }
    }

    /**
     * Deselects completely selected element (such element, that is contained in
     * this.selection) and corrects paths with partially selected elements
     *
     * @param residue
     */
    private void deselectCompletely(Residue residue) {
        removeFromSelection(residue);
        if (!hasSelectedSiblings(residue)) {
            partiallySelectedChains.remove(residue.getChain());
        }
    }

    /**
     * Deselects indirectly selected element (such element that is not contained
     * in
     * <code>selection</code>, but one of his ancestors does). Before
     * deselection we have to select all other elements in subtree, root of
     * which is selected ancestor, except of deselected element and elements in
     * path to it.
     *
     * @param atom
     */
    private void deselectPartially(Atom atom) {
        for (Atom a : atom.getResidue().getAtoms()) {
            if (!a.equals(atom)) {
                addToSelection(a);
            }
        }
        partiallySelectedResidues.add(atom.getResidue());
        if (isInSelection(atom.getResidue())) {
            removeFromSelection(atom.getResidue());
        } else {
            for (Residue r : atom.getChain().getResidues()) {
                if (!r.equals(atom.getResidue())) {
                    addToSelection(r);
                }
            }
            partiallySelectedChains.add(atom.getChain());
            if (isInSelection(atom.getChain())) {
                removeFromSelection(atom.getChain());
            }
        }
    }

    /**
     * Deselects indirectly selected element (such element that is not contained
     * in
     * <code>selection</code>, but one of his ancestors does). Before
     * deselection we have to select all other elements in subtree, root of
     * which is selected ancestor, except of deselected element and elements in
     * path to it.
     *
     * @param residue
     */
    private void deselectPartially(Residue residue) {
        for (Residue r : residue.getChain().getResidues()) {
            if (!r.equals(residue)) {
                addToSelection(r);
            }
        }
        partiallySelectedChains.add(residue.getChain());
        if (isInSelection(residue.getChain())) {
            removeFromSelection(residue.getChain());
        }
    }

    private void select(Atom atom) {
        addToSelection(atom);
        partiallySelectParents(atom);
        mergeSelectionUp(atom);
    }

    private void select(Residue residue) {
        addToSelection(residue);
        deselectSubtree(residue);
        mergeSelectionUp(residue);
        partiallySelectParents(residue);
    }

    private void select(Chain chain) {
        addToSelection(chain);
        deselectSubtree(chain);
    }

    private void deselect(Atom atom) {
        if (isInSelection(atom)) {
            deselectCompletely(atom);
        } else {
            deselectPartially(atom);
        }
    }

    private void deselect(Residue residue) {
        if (isInSelection(residue)) {
            deselectCompletely(residue);
        } else {
            deselectPartially(residue);
        }
    }

    private void deselect(Chain chain) {
        if (isInSelection(chain)) {
            removeFromSelection(chain);
        }
    }

    private boolean isSelected(Atom atom) {
        return (isInSelection(atom) || isInSelection(atom.getResidue()) || isInSelection(atom.getChain()));
    }

    private boolean isSelected(Residue residue) {
        return (isInSelection(residue) || isInSelection(residue.getChain()));
    }

    private boolean isSelected(Chain molecule) {
        return isInSelection(molecule);
    }

    @Override
    public void select(StructureElement element) {
        if (!isSelected(element)) {
            if (element instanceof Atom) {
                select((Atom) element);                              
            }
            if (element instanceof Residue) {
                select((Residue) element);
            }
            if (element instanceof Chain) {
                select((Chain) element);
            }
        }
    }

    @Override
    public void select(Collection<? extends StructureElement> elements) {
        for (StructureElement element : elements) {
            select(element);
        }
    }

    /**
     * Selects all elements from given structure.
     *
     * @param structure
     */
    @Override
    public void selectAll() {
        for (Chain chain : structure.getChains()) {
            if (!isSelected(chain)) {
                select(chain);
            }
        }
    }

    @Override
    public void deselect(StructureElement element) {
        if (isSelected(element)) {
            if (element instanceof Atom) {
                deselect((Atom) element);
            } else if (element instanceof Residue) {
                deselect((Residue) element);
            } else if (element instanceof Chain) {
                deselect((Chain) element);
            }
            refreshPresentElementTypes();
        }
    }

    @Override
    public void deselect(Collection<? extends StructureElement> elements) {
        for (StructureElement element : elements) {
            deselect(element);
        }
    }

    /**
     * Deselects all elements from given structure.
     *
     * @param structure
     */
    @Override
    public void deselectAll() {
//        for (Chain chain : structure.getChains()) {
//            if (isSelected(chain)) {
//                deselect(chain);
//            } else {
//                for (Residue residue : chain.getResidues()) {
//                    if (isSelected(residue)) {
//                        deselect(residue);
//                    } else {
//                        for (Atom atom : residue.getAtoms()) {
//                            if (isSelected(atom)) {
//                                deselect(atom);
//                            }
//                        }
//                    }
//                }
//
//            }
//        }
        clear();
    }

    @Override
    public void invert() {
        for (Chain chain : structure.getChains()) {
            if (isSelected(chain)) {
                deselect(chain);
            } else {
                if (!isPartiallySelected(chain)) {
                    select(chain);
                } else {
                    for (Residue residue : chain.getResidues()) {
                        if (isSelected(residue)) {
                            deselect(residue);
                        } else {
                            if (!isPartiallySelected(residue)) {
                                select(residue);
                            } else {
                                for (Atom atom : residue.getAtoms()) {
                                    if (isSelected(atom)) {
                                        deselect(atom);
                                    } else {
                                        select(atom);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public boolean isSelected(StructureElement element) {
        if (element instanceof Atom) {
            return isSelected((Atom) element);
        } else if (element instanceof Residue) {
            return isSelected((Residue) element);
        } else if (element instanceof Chain) {
            return isSelected((Chain) element);
        }
        return false;
    }

    public void clear() {
        selectedAtoms.clear();
        selectedChains.clear();
        selectedResidues.clear();
        partiallySelectedResidues.clear();
        partiallySelectedChains.clear();
        clearPresentElementTypes();
        selectionChanged = true;
    }

//    public Structure toStructure() {
//        Structure newStructure = new Structure();
//        newStructure.setName(structure.getCode() + " (" + selection.getName() + ")");
//
//        // selected and partially selected chains, residues and atoms are added to the newly created structure
//        for (Molecule chain : selectedMolecules) {
//            newStructure.addMolecule(chain);
//        }
//        for (Molecule chain : partiallySelectedMolecules) {
//            newStructure.addMolecule(chain);
//        }
//        for (Residue residue : selectedResidues) {
//            newStructure.addResidue(residue., residue);
//        }
//        for (Residue residue : partiallySelectedResidues) {
//
//        }
//        return newStructure;
    //throw new UnsupportedOperationException();
    //}
    /**
     * Gets the count of atoms in the structure selection.
     *
     * @return total number of atoms in the structure selection
     */
    public int getAtomCount() {
        return getAtoms().size();
    }

    /**
     * Gets all the atoms in the structure selection.
     *
     * @return all the atoms in the structure selection
     */
    @Override
    public Set<Atom> getAtoms() {
        Set<Atom> atoms = new HashSet<>();
        for (Chain chain : selectedChains) {
            atoms.addAll(chain.getAtoms());
        }
        for (Residue residue : selectedResidues) {
            atoms.addAll(residue.getAtoms()); 
        }
        atoms.addAll(selectedAtoms);
        return atoms;
    }
    
    /**
     * Gets all the atoms in the structure selection including their alternate location.
     * @return all the atoms including their alternate location
     */
    public Set<Atom> getAllAtoms() {
        Set<Atom> atoms = new HashSet<>();
        for (Chain chain : selectedChains) { //Je to potreba??????
            atoms.addAll(chain.getAtoms()); //pridat do chain
        }
        for (Residue residue : selectedResidues) {
            atoms.addAll(residue.getAllAtoms());
        }
        atoms.addAll(selectedAtoms);
        return atoms;
    }
    
    /**
     * Gets all the residues in the structure selection.
     *
     * @return all the residues in the structure selection
     */
    @Override
    public Set<Residue> getResidues() {
        Set<Residue> residues = new HashSet<>();
        for (Chain chain : selectedChains) {
            residues.addAll(chain.getResidues());
        }
        residues.addAll(selectedResidues);
        return residues;
    }

    public Set<Residue> getPartiallySelectedResidues() {
        return partiallySelectedResidues;
    }

    @Override
    public Set<Chain> getChains() {
        return selectedChains;
    }

    /**
     * Returns bonds between atoms in this selection. Bonds are <b>not</b>
     * cached.
     * 
     * @return bonds between atoms
     */
    public Set<Bond> getBonds() {
        Set<Atom> atoms = getAtoms();
        return atoms.stream()
                .map(a -> a.getBonds())
                .flatMap(bs -> bs.stream())
                .filter(b -> atoms.contains(b.getFirstAtom()) && atoms.contains(b.getSecondAtom()))
                .collect(Collectors.toSet());
    }
    
    @Override
    public Site toSite(Structure relatedStructure) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    private void refreshPresentElementTypes() {
        presentAtomElements.clear();
        presentResidueTypes.clear();
        presentUnknownResidueTypes.clear();
        presentChains.clear();

        for (Atom atom : getAtoms()) {
            addPresentAtomElement(atom);
        }
        Set<Residue> allSelectedResidues = new HashSet<>(selectedResidues);
        allSelectedResidues.addAll(partiallySelectedResidues);
        for (Residue residue : allSelectedResidues) {
            addPresentResidueType(residue);
        }
        Set<Chain> allSelectedChains = new HashSet<>(selectedChains);
        allSelectedChains.addAll(partiallySelectedChains);
        for (Chain chain : allSelectedChains) {
            addPresentChain(chain);
        }
    }

    @Override
    public int hashCode() {
        int hash = 3;
        hash = 89 * hash + this.selection.getId();
        hash = 89 * hash + this.structure.getId();
        return hash;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final StructureSelection other = (StructureSelection) obj;
        if (!this.selection.equals(other.selection)) {
            return false;
        }
        return (this.structure.equals(other.structure));
    }
    
}
