package cz.caver.controller.selection;

import com.caversoft.color.Colorable;
import com.caversoft.color.ColoringType;
import com.caversoft.core.lock.SimpleLockable;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.sites.Site;
import com.caversoft.sites.SiteSource;
import cz.caver.controller.selection.color.SelectionColorController;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.openide.util.Lookup;

/**
 * Selection across multiple structures (contains multiple structure
 * selections).
 *
 * @author <a href="mailto:author11@nmanalyst.invalid">Vilém Šustr</a>
 */
public class GlobalSelection extends SimpleLockable implements Selection, Colorable {

    private StructureController structureController;
    private SelectionController selectionController = Lookup.getDefault().lookup(SelectionController.class);
    /**
     * Unique selection ID set by the selection manager when created.
     */
    private int id;
    /**
     * Name of the selection.
     */
    private String name;
    /**
     * Visibility flag (true, if selection is visible).
     */
    private boolean visible;
    /**
     * Structure selections mapped by their structure.
     */
    private Map<Structure, StructureSelection> structureSelections;

    public GlobalSelection(int id, String name) {
        init(id);
        this.name = name;
        visible = true;
        // structure selections for all currently existing structures are added to the selection
        for (Structure structure : structureController.getStructures()) {
            StructureSelection ss = new StructureSelection(structure, this);
            addStructureSelection(structure, ss);
            // structure selection for the selection is also added to the structure
            selectionController.addStructureSelection(structure, id, ss);
        }
    }

    // Minimal key that distinguishes residues across structures
    private static final class ResidueKey {

        final int structureId;          // identity-based: guarantees uniqueness per loaded Structure
        final String chainId;
        final int seq;
        final char ins;                 // '\0' if absent

        ResidueKey(Residue r) {
            Structure s = r.getStructure();
            this.structureId = System.identityHashCode(s);
            this.chainId = r.getChain().getIdentifier();
            this.seq = r.getSequenceNumber();
            char ic = r.getInsertionCode();
            this.ins = (ic == 0 || ic == '\0') ? '\0' : ic;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ResidueKey)) {
                return false;
            }
            ResidueKey that = (ResidueKey) o;
            return structureId == that.structureId
                    && seq == that.seq
                    && ins == that.ins
                    && java.util.Objects.equals(chainId, that.chainId);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(structureId, chainId, seq, ins);
        }
    }

    /**
     * Structure-aware union of residues across all structures. Unlike
     * getResidues(), this does NOT collapse residues that share chain|seq|ins
     * on different structures.
     */
    public java.util.Set<Residue> getResiduesStructureAware() {
        java.util.LinkedHashMap<ResidueKey, Residue> map = new java.util.LinkedHashMap<>();
        for (StructureSelection ss : structureSelections.values()) {
            // ss.getResidues() is per-structure; duplicates across structures are preserved by our map
            for (Residue r : ss.getResidues()) {
                if (r != null) {
                    map.put(new ResidueKey(r), r);
                }
            }
        }
        return new java.util.LinkedHashSet<>(map.values());
    }

    /**
     * Structure-aware view grouped by structure. Handy when a caller wants
     * exactly the residues for one Structure without any cross-structure
     * effects.
     */
    public java.util.Map<Structure, java.util.Set<Residue>> getResiduesStructureAwareByStructure() {
        java.util.LinkedHashMap<Structure, java.util.Set<Residue>> out = new java.util.LinkedHashMap<>();
        for (java.util.Map.Entry<Structure, StructureSelection> e : structureSelections.entrySet()) {
            // copy into a LinkedHashSet to avoid TreeSet comparator side-effects
            java.util.LinkedHashSet<Residue> copy = new java.util.LinkedHashSet<>(e.getValue().getResidues());
            out.put(e.getKey(), copy);
        }
        return out;
    }

    /**
     * Structure-aware membership check. Uses the per-structure selection to
     * avoid cross-structure collisions.
     */
    public boolean containsResidueStructureAware(Residue r) {
        if (r == null) {
            return false;
        }
        StructureSelection ss = structureSelections.get(r.getStructure());
        return ss != null && ss.getResidues().contains(r);
    }

    /**
     * Structure-aware selected elements union. Useful if a caller wants to
     * rebuild residues from raw elements without cross-structure collapse.
     */
    public java.util.Set<StructureElement> getSelectedElementsStructureAware() {
        java.util.LinkedHashSet<StructureElement> elements = new java.util.LinkedHashSet<>();
        // keep atoms/residues/chains separate so callers can rebuild as they wish
        elements.addAll(getAtoms());    // atoms are already per-structure via StructureSelection
        elements.addAll(getResiduesStructureAware()); // use structure-aware residues
        elements.addAll(getChains());   // chains are per-structure by definition
        return elements;
    }

    public final void init(int id) {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        structureSelections = new HashMap<>();
        this.id = id;
    }

    public boolean isChanged() {
        for (StructureSelection ss : structureSelections.values()) {
            if (ss.isChanged()) {
                return true;
            }
        }

        return false;
    }

    public boolean isEmpty() {
        for (StructureSelection ss : structureSelections.values()) {
            if (!ss.isEmpty()) {
                return false;
            }
        }

        return true;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        selectionController.fireSelectionNameChanged(this);
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    /**
     * Get's all structure selection belonging to this global selection.
     *
     * @return all global selection's structure selections
     */
    public Map<Structure, StructureSelection> getStructureSelections() {
        return structureSelections;
    }

    /**
     * Adds given structure selection for given structure to the selection.
     *
     * @param structure
     * @param selection
     */
    public final void addStructureSelection(Structure structure, StructureSelection selection) {
        structureSelections.put(structure, selection);
    }

    /**
     * Removes structure selection related to given structure from selection.
     *
     * @param structure
     */
    public final void removeStructureSelection(Structure structure) {
        structureSelections.remove(structure);
    }

    @Override
    public void select(StructureElement element) {
        if (!isLocked()) {
            structureSelections.get(element.getStructure()).select(element);
        }
    }

    @Override
    public void select(Collection<? extends StructureElement> elements) {
        if (!isLocked()) {
            for (StructureElement element : elements) {
                structureSelections.get(element.getStructure()).select(element);
            }
        }
    }

    public Set<StructureElement> getSelectedElements() {
        Set<StructureElement> elements = new HashSet<>();

        elements.addAll(getAtoms());
        elements.addAll(getResidues());
        elements.addAll(getChains());

        return elements;
    }

    /**
     * Selects all elements in given structure.
     *
     * @param structure
     */
    public void select(Structure structure) {
        if (!isLocked()) {
            structureSelections.get(structure).selectAll();
        }
    }

    @Override
    public void selectAll() {
        if (!isLocked()) {
            for (StructureSelection structureSelection : structureSelections.values()) {
                structureSelection.selectAll();
            }
        }
    }

    @Override
    public void deselect(StructureElement element) {
        if (!isLocked()) {
            structureSelections.get(element.getStructure()).deselect(element);
        }
    }

    @Override
    public void deselect(Collection<? extends StructureElement> elements) {
        if (!isLocked()) {
            for (StructureElement element : elements) {
                structureSelections.get(element.getStructure()).deselect(element);
            }
        }
    }

    /**
     * Deselects all elements in given controllable structure.
     *
     * @param structure
     */
    public void deselect(Structure structure) {
        if (!isLocked()) {
            structureSelections.get(structure).deselectAll();
        }
    }

    @Override
    public void deselectAll() {
        if (!isLocked()) {
            for (StructureSelection ss : structureSelections.values()) {
                ss.deselectAll();
            }
        }
    }

    /**
     * Determines, if given structure element is selected.
     *
     * @param atom
     *
     * @return true if given atom is selected, false otherwise
     */
    @Override
    public boolean isSelected(StructureElement element) {
        StructureSelection ss = structureSelections.get(element.getStructure());
        if (ss == null) {
            return false;
        }
        return ss.isSelected(element);
    }

    /**
     * Determines, if given residue is partially selected, i.e. any of its atoms
     * are completely selected.
     *
     * @param residue
     * @return true if residue has any of its atoms selected, false otherwise
     */
    public boolean isPartiallySelected(Residue residue) {
        return structureSelections.get(residue.getStructure()).isPartiallySelected(residue);
    }

    @Override
    public void invert() {
        if (!isLocked()) {
            for (StructureSelection structureSelection : structureSelections.values()) {
                structureSelection.invert();
            }
        }
    }

    /**
     * Inverts selection for given structure.
     *
     * @param structure
     */
    public void invert(Structure structure) {
        if (!isLocked()) {
            structureSelections.get(structure).invert();
        }
    }

    public void clear() {
        if (!isLocked()) {
            for (StructureSelection ss : structureSelections.values()) {
                ss.clear();
            }
        }
    }

    /**
     * Gets the global selection's color profile.
     *
     * @return global selection's color profile
     */
//    @Override
//    public ColorProfile getColorProfile() {
//        return colorProfile;
//    }
    /**
     * Counts the atoms in the structure.
     *
     * @return number of the atoms in the structure
     */
    public int getAtomCount() {
        int atomCount = 0;
        for (StructureSelection ss : structureSelections.values()) {
            atomCount += ss.getAtomCount();
        }
        return atomCount;
    }

    /**
     * @deprecated TODO this might be needed when hash codes get broken due to
     * change of Residue.id and other ids
     */
    @Deprecated
    public void refreshSelection() {
        Set<Atom> selectedAtoms = new HashSet<>(getAtoms());
        Set<Residue> selectedResidues = new HashSet<>(getResidues());
        Set<Chain> selectedChains = new HashSet<>(getChains());

        clear();

        for (Chain chain : selectedChains) {
            select(chain);
        }
        for (Residue residue : selectedResidues) {
            select(residue);
        }
        for (Atom atom : selectedAtoms) {
            select(atom);
        }
    }

    /**
     * Assembles tooltip information about the selection.
     *
     * @return
     */
    public String getToolTipText() {
        String toolTipText = "<html>";
        toolTipText += "<b><i>Selection</i> " + name + "</b>";
        toolTipText += "</html>";
        return toolTipText;
    }

    @Override
    public String toString() {
        return name;
    }

    /**
     * Gets all atoms including their alternate locations.
     *
     * @return
     */
    @Override
    public Set<Atom> getAtoms() {
        Set<Atom> atoms = new TreeSet<>();
        for (StructureSelection structureSelection : structureSelections.values()) {
            atoms.addAll(structureSelection.getAllAtoms()); //ZMENA, nova metoda
        }
        return atoms;
    }

    @Override
    public Set<Residue> getResidues() {
        Set<Residue> residues = new TreeSet<>();
        for (StructureSelection structureSelection : structureSelections.values()) {
            residues.addAll(structureSelection.getResidues());
        }
        return residues;
    }

    @Override
    public Set<Chain> getChains() {
        Set<Chain> molecules = new TreeSet<>();
        for (StructureSelection structureSelection : structureSelections.values()) {
            molecules.addAll(structureSelection.getChains());
        }
        return molecules;
    }

    public Map<Integer, String> getPresentAtomElements() {
        Map<Integer, String> atomElements = new HashMap<>();
        for (StructureSelection ss : structureSelections.values()) {
            atomElements.putAll(ss.getPresentAtomElements());
        }
        return atomElements;
    }

    public Map<Integer, String> getPresentResidueTypes() {
        Map<Integer, String> residueTypes = new HashMap<>();
        for (StructureSelection ss : structureSelections.values()) {
            residueTypes.putAll(ss.getPresentResidueTypes());
        }
        return residueTypes;
    }

    public Map<String, Integer> getPresentUnknownResidueTypes() {
        Map<String, Integer> unknownResidueTypes = new HashMap<>();
        for (StructureSelection ss : structureSelections.values()) {
            unknownResidueTypes.putAll(ss.getPresentUnknownResidueTypes());
        }
        return unknownResidueTypes;
    }

    public Map<Integer, String> getPresentChainTypes() {
        Map<Integer, String> chainTypes = new HashMap<>();
        for (StructureSelection ss : structureSelections.values()) {
            chainTypes.putAll(ss.getPresentChains());
        }
        return chainTypes;
    }

    @Override
    public Map<Integer, String> getPresentElements(ColoringType type) {
        if (type.equals(SelectionColorController.getDefault().ATOM_COLORING_TYPE)) {
            return getPresentAtomElements();
        } else if (type.equals(SelectionColorController.getDefault().RESIDUE_COLORING_TYPE)) {
            return getPresentResidueTypes();
        } else if (type.equals(SelectionColorController.getDefault().CHAIN_COLORING_TYPE)) {
            return getPresentChainTypes();
        } else if (type.equals(SelectionColorController.getDefault().UNIFORM_COLORING_TYPE)) {
            Map<Integer, String> presentElements = new HashMap<>();
            presentElements.put(id, getName());
            return presentElements;
        } else {
            return null;
        }
    }

    /**
     * TODO what about chains
     *
     * @param relatedStructure
     * @return
     */
    @Override
    public Site toSite(Structure relatedStructure) {
        Site site = new Site(relatedStructure, SiteSource.CUSTOM);
        List<Atom> alreadyAddedAtoms = new ArrayList<>();

        // add residues
        for (Residue residue : getResidues()) {
            if (residue.getStructure() == relatedStructure) {
                site.addResidue(residue);
                alreadyAddedAtoms.addAll(residue.getAtoms());
            }
        }

        // add atoms
        for (Atom atom : getAtoms()) {
            if (atom.getStructure() == relatedStructure) {
                if (!alreadyAddedAtoms.contains(atom)) {
                    site.addAtom(atom);
                }
            }
        }

        return site;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 67 * hash + this.id;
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
        final GlobalSelection other = (GlobalSelection) obj;
        if (this.id != other.id) {
            return false;
        }
        return true;
    }

}
