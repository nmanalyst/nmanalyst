package com.caversoft.structure.color;

import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.visitlab.data.removable.RemovableData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Base class which implements {@link Colorable} as a support for the
 * {@link com.caversoft.structure.Structure} class.
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public abstract class ColorableStructure extends RemovableData implements Colorable {

    /**
     * All unique atom chemical elements present in the entity.
     */
    protected Map<Integer, String> presentAtomElements;
    /**
     * All unique known residue types present in the entity.
     */
    protected Map<Integer, String> presentResidueTypes;
    /**
     * All unique unknown residue types present in the entity.
     */
    protected Map<String, Integer> presentUnknownResidueTypes;
    /**
     * All unique chain types present in the entity.
     */
    protected Map<Integer, String> presentChains;

    public ColorableStructure() {
        presentAtomElements = new HashMap<>();
        presentResidueTypes = new HashMap<>();
        presentUnknownResidueTypes = new HashMap<>();
        presentChains = new HashMap<>();
    }

    /**
     * Checks if there are some hydrogens present in the structure. This does
     * not necessarily mean that all residues are protonated.
     *
     * @return true if there are some hydrogens present, false otherwise
     */
    public boolean isHydrogenPresent() {
        return presentAtomElements.containsKey(1);
    }

    /**
     * Adds an atom element, if not already present in the entity.
     *
     * @param atom
     */
    public void addPresentAtomElement(Atom atom) {
        if (!presentAtomElements.containsKey(new Integer(atom.getElement()))) {
            presentAtomElements.put(new Integer(atom.getElement()), atom.getType().getIdentifier());
        }
    }

    /**
     * Adds a residue type, if not already present in the entity. Decides if it
     * is known or unknown.
     *
     * @param residue
     */
    public void addPresentResidueType(Residue residue) {
        // if residue not present already
        if (!presentResidueTypes.containsValue(residue.getIdentifier())) {
            presentResidueTypes.put(residue.getTypeId(), residue.getIdentifier());
        }
    }

    /**
     * Adds a chain type, if not already present in the entity.
     *
     * @param chain
     */
    public void addPresentChain(Chain chain) {
        int chainIdx = StructureHelper.toChainIdentifierIndex(chain.getIdentifier());
        if (!presentChains.containsKey(chainIdx)) {
            presentChains.put(chainIdx, String.valueOf(chain.getIdentifier()));
        }
    }

    /**
     * Removes chain type record of given chain.
     *
     * @param chain
     */
    public void removePresentChain(Chain chain) {
        presentChains.remove(StructureHelper.toChainIdentifierIndex(chain.getIdentifier()));
    }

    protected void clearPresentElementTypes() {
        presentAtomElements.clear();
        presentResidueTypes.clear();
        presentUnknownResidueTypes.clear();
        presentChains.clear();
    }

    /**
     * Refreshes present element types in the entity. Use after removal of an
     * element.
     */
    public void refreshPresentElementTypes(Collection<Residue> residuesCollection) {
        presentAtomElements.clear();
        presentResidueTypes.clear();
        presentUnknownResidueTypes.clear();

        List<Residue> residues = new ArrayList<>(residuesCollection);
        for (int r = 0; r < residues.size(); r++) {
            Residue residue = residues.get(r);
            for (int a = 0; a < residue.getAtoms().size(); a++) {
                Atom atom = residue.getAtoms().get(a);
                addPresentAtomElement(atom);
            }
            addPresentResidueType(residue);
        }

//        for (Residue residue : residues) {
//            for (Atom atom : residue.getAtoms()) {
//                addPresentAtomElement(atom);
//            }
//            addPresentResidueType(residue);
//        }
    }

    public Map<Integer, String> getPresentAtomElements() {
        return Collections.unmodifiableMap(presentAtomElements);
    }

    public Map<Integer, String> getPresentResidueTypes() {
        return Collections.unmodifiableMap(presentResidueTypes);
    }

    public Map<String, Integer> getPresentUnknownResidueTypes() {
        return Collections.unmodifiableMap(presentUnknownResidueTypes);
    }

    public Map<Integer, String> getPresentChains() {
        return Collections.unmodifiableMap(presentChains);
    }

    @Override
    public Map<Integer, String> getPresentElements(ColoringType type) {
        if (type.equals(StructureColorController.getDefault().ATOM_COLORING_TYPE)) {
            return getPresentAtomElements();
        } else if (type.equals(StructureColorController.getDefault().RESIDUE_COLORING_TYPE)) {
            return getPresentResidueTypes();
        } else if (type.equals(StructureColorController.getDefault().CHAIN_COLORING_TYPE)) {
            return getPresentChains();
        } else {
            return null;
        }
    }
    
}
