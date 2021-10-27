package cz.caver.controller.selection;

import com.caversoft.core.gui.util.EventQueueUtils;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.StructureHelper;
import com.caversoft.structure.controller.StorableStructure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.controller.StructureEvent;
import com.caversoft.structure.controller.StructureListener;
import com.caversoft.structure.controller.StructureModificationListener;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import cz.caver.workspace.LoadContext;
import cz.caver.workspace.SaveContext;
import cz.caver.workspace.WorkspaceListener;
import cz.caver.workspace.annotation.WorkspaceMember;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import org.openide.util.Lookup;
import org.openide.util.lookup.ServiceProvider;

/**
 * Controls selections and events related to selections.
 *
 * @author <a href="author11@nmanalyst.invalid">Vilém Šustr</a>
 * @author <a href="mailto:author01@nmanalyst.invalid">Jan Byška</a>
 */
@ServiceProvider(service = SelectionController.class)
@WorkspaceMember(uuid = "b531083c-a845-447c-93de-7ec29a4c5ddd", dependecies = {"com.caversoft.loader.LoaderController"})
public final class SelectionController implements StructureListener, StructureModificationListener, WorkspaceListener {

//==============================================================================
// Enum
//==============================================================================
    /**
     * The enum describing parts of a structure that can be selected.
     */
    public enum SelectableStructurePart {
        AMINO_ACIDS, BACKBONE, BENZENS, DONORS, ACCEPTORS, LIGANDS, WATERS
    }

//==============================================================================
// Factory
//==============================================================================
    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the default instance of this controller
     */
    public final static SelectionController getDefault() {
        return Lookup.getDefault().lookup(SelectionController.class);
    }

//==============================================================================
// Methods
//==============================================================================
    /**
     * Selects a specified part of a structure.
     *
     * @param part      the part that will be selected
     * @param structure the structure whose part will be selected
     */
    public void select(SelectableStructurePart part, Structure structure) {
        switch (part) {
            case AMINO_ACIDS:
                selectAminoAcids(structure);
                break;
            case BACKBONE:
                selectBackbone(structure);
                break;
            case BENZENS:
                selectBenzens(structure);
                break;
            case DONORS:
                selectDonors(structure);
                break;
            case ACCEPTORS:
                selectAcceptors(structure);
                break;
            case LIGANDS:
                selectLigands(structure);
                break;
            case WATERS:
                selectWaters(structure);
                break;
        }
    }

    /**
     * Selects amino acids of a specified structure.
     *
     * @param structure the structure whose amino acids will be selected
     */
    public void selectAminoAcids(Structure structure) {
        selectAminoAcids(Collections.singleton(structure));
    }

    /**
     * Selects amino acids of specified structures.
     *
     * @param structures the structures whose amino acids will be selected
     */
    public void selectAminoAcids(Collection<Structure> structures) {
        List<StructureElement> selectedElements = new ArrayList<>();
        for (Structure s : structures) {
            for (Residue r : s.getResidues()) {
                if (r.isAminoAcid()) {
                    selectedElements.add(r);
                }
            }
        }

        if (selectedElements.isEmpty()) {
            return;
        }

        if (!getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : getActiveSelections()) {
                selection.select(selectedElements);
                fireSelectionElementsAdded(selection, selectedElements);
            }
        } else {
            Structure first = structures.stream().findFirst().get();
            GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " amino acids");
            selection.select(selectedElements);
            addSelection(selection.getName(), selection, programmaticSelection);
        }
    }

    /**
     * Selects backbone atoms of a specified structure.
     *
     * @param structure the structure whose backbone atoms will be selected
     */
    public void selectBackbone(Structure structure) {
        selectBackbone(Collections.singleton(structure));
    }

    /**
     * Selects backbone atoms of specified structures.
     *
     * @param structures the structures whose backbone atoms will be selected
     */
    public void selectBackbone(Collection<Structure> structures) {
        List<StructureElement> selectedElements = new ArrayList<>();
        for (Structure structure : structures) {
            selectedElements.addAll(structure.getBackboneAtoms());
        }

        if (selectedElements.isEmpty()) {
            return;
        }

        if (!getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : getActiveSelections()) {
                selection.select(selectedElements);
                fireSelectionElementsAdded(selection, selectedElements);
            }
        } else {
            Structure first = structures.stream().findFirst().get();
            GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " backbone");
            selection.select(selectedElements);
            addSelection(selection.getName(), selection, programmaticSelection);
        }
    }

    /**
     * Selects benzen atoms of a specified structure.
     *
     * @param structure the structure whose benzen atoms will be selected
     */
    public void selectBenzens(Structure structure) {
        selectBenzens(Collections.singleton(structure));
    }

    /**
     * Selects benzen atoms of specified structures.
     *
     * @param structures the structures whose benzen atoms will be selected
     */
    public void selectBenzens(Set<Structure> structures) {
        Set<StructureElement> atomsToSelect = new HashSet<>();
        for (Structure structure : structures) {
            for (Residue r : structure.getResidues()) {
                atomsToSelect.addAll(StructureHelper.getBenzeneAtoms(r));
            }
        }

        Structure first = structures.stream().findFirst().get();
        GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " benzenes");
        selection.select(atomsToSelect);
        addSelection(selection.getName(), selection, programmaticSelection);
    }

    /**
     * Selects donor atoms of a specified structure.
     *
     * @param structure the structure whose donor atoms will be selected
     */
    public void selectDonors(Structure structure) {
        selectDonors(Collections.singleton(structure));
    }

    /**
     * Selects donor atoms of specified structures.
     *
     * @param structures the structures whose donor atoms will be selected
     */
    public void selectDonors(Set<Structure> structures) {
        List<StructureElement> selectedElements = new ArrayList<>();
        for (Structure structure : structures) {
            selectedElements.addAll(structure.getDonors());
        }

        if (selectedElements.isEmpty()) {
            return;
        }

        if (!getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : getActiveSelections()) {
                selection.select(selectedElements);
                fireSelectionElementsAdded(selection, selectedElements);
            }
        } else {
            Structure first = structures.stream().findFirst().get();
            GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " donors");
            selection.select(selectedElements);
            addSelection(selection.getName(), selection, programmaticSelection);
        }
    }

    /**
     * Selects acceptor atoms of a specified structure.
     *
     * @param structure the structure whose acceptor atoms will be selected
     */
    public void selectAcceptors(Structure structure) {
        selectAcceptors(Collections.singleton(structure));
    }

    /**
     * Selects acceptor atoms of specified structures.
     *
     * @param structures the structures whose acceptor atoms will be selected
     */
    public void selectAcceptors(Set<Structure> structures) {
        List<StructureElement> selectedElements = new ArrayList<>();
        for (Structure structure : structures) {
            selectedElements.addAll(structure.getAcceptors());
        }

        if (selectedElements.isEmpty()) {
            return;
        }

        if (!getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : getActiveSelections()) {
                selection.select(selectedElements);
                fireSelectionElementsAdded(selection, selectedElements);
            }
        } else {
            Structure first = structures.stream().findFirst().get();
            GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " acceptors");
            selection.select(selectedElements);
            addSelection(selection.getName(), selection, programmaticSelection);
        }
    }

    /**
     * Selects ligands within a specified structure.
     *
     * @param structure the structure whose ligands will be selected
     */
    public void selectLigands(Structure structure) {
        selectLigands(Collections.singleton(structure));
    }

    /**
     * Selects ligands within specified structures.
     *
     * @param structures the structures whose ligands will be selected
     */
    public void selectLigands(Collection<Structure> structures) {
        List<StructureElement> selectedElements = new ArrayList<>();
        for (Structure structure : structures) {
            selectedElements.addAll(structure.getLigands());
        }

        if (selectedElements.isEmpty()) {
            return;
        }

        if (!getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : getActiveSelections()) {
                selection.select(selectedElements);
                fireSelectionElementsAdded(selection, selectedElements);
            }
        } else {
            Structure first = structures.stream().findFirst().get();
            GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " ligands");
            selection.select(selectedElements);
            addSelection(selection.getName(), selection, programmaticSelection);
        }
    }

    /**
     * Selects water molecules within a specified structure.
     *
     * @param structure the structure whose water molecules will be selected
     */
    public void selectWaters(Structure structure) {
        selectWaters(Collections.singleton(structure));
    }

    /**
     * Selects water molecules within specified structures.
     *
     * @param structures the structures whose water molecules will be selected
     */
    public void selectWaters(Set<Structure> structures) {
        List<StructureElement> selectedElements = new ArrayList<>();
        for (Structure structure : structures) {
            for (Residue residue : structure.getResidues()) {
                if (residue.isSolvent()) {
                    selectedElements.add(residue);
                }
            }
        }

        if (selectedElements.isEmpty()) {
            return;
        }

        if (!getActiveSelections().isEmpty()) {
            for (GlobalSelection selection : getActiveSelections()) {
                selection.select(selectedElements);
                fireSelectionElementsAdded(selection, selectedElements);
            }
        } else {
            Structure first = structures.stream().findFirst().get();
            GlobalSelection selection = new GlobalSelection(generateSelectionId(), first.getName() + " waters");
            selection.select(selectedElements);
            addSelection(selection.getName(), selection, programmaticSelection);
        }
    }

//==============================================================================
// NOT CLEANED
//==============================================================================
    private final Log log = new Log(SelectionController.class);

    private StructureController structureController;
    /**
     * Unique ID of currently loaded selections.
     */
    private int selectionIdCounter;
    /**
     * Programmatic selection flag. If true, firing events is avoided. This is used because of speed.
     */
    private boolean programmaticSelection;
    /**
     * Contains all registered selection event listeners.
     */
    private List<SelectionListener> selectionListeners;
    /**
     * Contains all registered listeners for selection activity events.
     */
    private List<SelectionActivityListener> selectionActivityListeners;
    /**
     * Contains all registered selection change event listeners.
     */
    private List<SelectionChangeListener> selectionChangeListeners;
    /**
     * Map of selections according to their IDs.
     */
    private Map<Integer, GlobalSelection> selections;
    /**
     * Structure selections for structures mapped by selection ID.
     */
    private Map<Structure, Map<Integer, StructureSelection>> structureSelections;
    /**
     * List of selections which are active.
     */
    private List<GlobalSelection> activeSelections;
    /**
     * Last activated selection.
     */
    private GlobalSelection lastActiveSelection;

    public SelectionController() {
        structureController = Lookup.getDefault().lookup(StructureController.class);
        init();
        resetSelectionIdCounter();
        programmaticSelection = false;
        selectionListeners = new ArrayList<>();
        selectionActivityListeners = new ArrayList<>();
        selectionChangeListeners = new ArrayList<>();
        selections = new HashMap<>();
        activeSelections = new ArrayList<>();
        structureSelections = new HashMap<>();
        lastActiveSelection = null;
    }

    private void init() {
        structureController.addStructureListener(this);
        structureController.addStructureModificationListener(this);
    }

    /**
     * Generates a new unique selection ID.
     *
     * @return new selection ID
     */
    public int generateSelectionId() {
        return selectionIdCounter++;
    }

    /**
     * Returns current selection id counter.
     *
     * @return
     */
    public int getSelectionIdCounter() {
        return selectionIdCounter;
    }

    public void resetSelectionIdCounter() {
        selectionIdCounter = 1;
    }

    /**
     * Finds selection by given name.
     *
     * @param name name of desired selection
     *
     * @return selection with given name or null in case of such selection was not found
     */
    public GlobalSelection getSelection(String name) {
        for (GlobalSelection selection : selections.values()) {
            if (selection.getName().equals(name)) {
                return selection;
            }
        }
        return null;
    }

    /**
     * Gets all existing global selections.
     *
     * @return all existing global selections.
     */
    public List<GlobalSelection> getSelections() {
        return new ArrayList<>(selections.values());
    }

    public boolean isProgrammaticSelection() {
        return programmaticSelection;
    }

    public void setProgrammaticSelection() {
        programmaticSelection = true;
    }

    public void setSelectionsChanged() {
        for (GlobalSelection gs : getActiveSelections()) {
            for (StructureSelection ss : gs.getStructureSelections().values()) {
                ss.selectionChanged();
            }
        }
    }

//    public int getSelectionNamePrefixCount(String prefix) {
//        int count = 0;
//        for (GlobalSelection selection : selections.values()) {
//            if (selection.getName().contains(prefix)) {
//                count++;
//            }
//        }
//        return count;
//    }
//    /**
//     * Selects given atom in all active selections.
//     *
//     * @param atom
//     */
//    public void select(Atom atom) {
//        if (activeSelections.isEmpty()) {
//            addSelection(null);
//        }
//        for (GlobalSelection selection : activeSelections) {
//            selection.select(atom);
//        }
//        fireSelectionElementAdded(atom);
//    }
//    /**
//     * Selects given residue in all active selections.
//     *
//     * @param residue
//     */
//    public void select(Residue residue) {
//        if (activeSelections.isEmpty()) {
//            addSelection(null);
//        }
//        for (GlobalSelection selection : activeSelections) {
//            selection.select(residue);
//        }
//        if (!programmaticSelection) {
//            fireSelectionElementAdded(residue);
//        } else {
//            programmaticSelection = false;
//        }
//    }
//    /**
//     * Selects given chain in all active selections.
//     *
//     * @param chain
//     */
//    public void select(Chain chain) {
//        if (activeSelections.isEmpty()) {
//            addSelection(null);
//        }
//        for (GlobalSelection selection : activeSelections) {
//            selection.select(chain);
//        }
//        fireSelectionElementAdded(chain);
//    }
    /**
     * Selects all elements in given structure.
     *
     * @param structure
     */
    public void select(Structure structure) {
        if (activeSelections.isEmpty()) {
            addSelection(null);
        }
        for (GlobalSelection selection : activeSelections) {
            // TODO fine grained event firing
            selection.select(structure);
            fireSelectionChanged(selection);
        }
    }

//    /**
//     * Deselects given atom in all active selections.
//     *
//     * @param atom
//     */
//    public void deselect(Atom atom) {
//        for (GlobalSelection selection : activeSelections) {
//            selection.deselect(atom);
//        }
//        fireSelectionElementRemoved(atom);
//    }
//    /**
//     * Deselects given residue in all active selections.
//     *
//     * @param residue
//     */
//    public void deselect(Residue residue) {
//        for (GlobalSelection selection : activeSelections) {
//            selection.deselect(residue);
//        }
//        if (!programmaticSelection) {
//            fireSelectionElementRemoved(residue);
//        } else {
//            programmaticSelection = false;
//        }
//    }
//    /**
//     * Deselects given residue in all active selections.
//     *
//     * @param chain
//     */
//    public void deselect(Chain chain) {
//        for (GlobalSelection selection : activeSelections) {
//            selection.deselect(chain);
//        }
//        fireSelectionElementRemoved(chain);
//    }
    /**
     * Deselects all elements in given structure.
     *
     * @param structure
     */
    public void deselect(Structure structure) {
        for (GlobalSelection selection : activeSelections) {
            // TODO fine grained event firing
            selection.deselect(structure);
            fireSelectionChanged(selection);
        }
    }

    /**
     * Deselects all elements.
     *
     * @param element
     */
    public void deselect(StructureElement element) {
        for (GlobalSelection selection : activeSelections) {
            // TODO fine grained event firing
            selection.deselect(element);
            fireSelectionChanged(selection);
        }
    }

    /**
     * Selects all elements in given structure.
     *
     * @param element
     */
    public void select(StructureElement element) {
        if (activeSelections.isEmpty()) {
            addSelection(null);
        }
        for (GlobalSelection selection : activeSelections) {
            // TODO fine grained event firing
            selection.select(element);
            fireSelectionChanged(selection);
        }
    }

    /**
     * Inverts selection for given structure elements.
     *
     * @param element to be inverted in the selection
     */
    public void invert(StructureElement element) {
        invert(Arrays.asList(element));
    }

    /**
     * Inverts selection for given structure elements.
     *
     * @param elements to be inverted in the selection
     */
    public void invert(Collection<? extends StructureElement> elements) {
        for (StructureElement e : elements) {
            if (isSelected(e)) {
                deselect(e);
            } else {
                select(e);
            }
        }
    }

//    /**
//     * Inverses selection for given atom in the structure.
//     *
//     * @param atom to be inverted in the selection
//     */
//    public void invert(Atom atom) {
//        if (isSelected(atom)) {
//            deselect(atom);
//        } else {
//            select(atom);
//        }
//    }
//    /**
//     * Inverses selection for given residue in the structure.
//     *
//     * @param residue whose atoms will be inverted in the selection
//     */
//    public void invert(Residue residue) {
//        if (isSelected(residue)) {
//            deselect(residue);
//        } else {
//            select(residue);
//        }
//    }
//    /**
//     * Inverses selection for given chain in the structure.
//     *
//     * @param chain whose atoms will be inverted in the selection
//     */
//    public void invert(Chain chain) {
//        if (isSelected(chain)) {
//            deselect(chain);
//        } else {
//            select(chain);
//        }
//    }
    /**
     * Inverts selection for given structure.
     *
     * @param structure
     */
    public void invert(Structure structure) {
        if (activeSelections.isEmpty()) {
            addSelection(null);
        }
        for (GlobalSelection selection : activeSelections) {
            selection.invert(structure);
            fireSelectionChanged(selection);
        }
    }

    /**
     * Inverts given selection.
     *
     * @param selection
     */
    public void invert(GlobalSelection selection) {
        selection.invert();
        fireSelectionChanged(selection);
    }

    /**
     * Deselects all elements in given selection.
     *
     * @param selection
     */
    public void clear(GlobalSelection selection) {
        selection.clear();
        fireSelectionChanged(selection);
    }

    /**
     * Clears active selections.
     */
    public void clear() {
        for (GlobalSelection selection : activeSelections) {
            selection.clear();
        }
    }

    public boolean isSelected(Atom atom) {
        for (GlobalSelection selection : activeSelections) {
            if (selection.isSelected(atom)) {
                return true;
            }
        }
        return false;
    }

    public boolean isSelected(Residue residue) {
        for (GlobalSelection selection : activeSelections) {
            if (selection.isSelected(residue)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasSelectedChildren(Residue residue) {
        for (Atom atom : residue.getAtoms()) {
            if (isSelected(atom)) {
                return true;
            }
        }
        return false;
    }

    public boolean isSelected(StructureElement elem) {
        for (GlobalSelection selection : activeSelections) {
            if (selection.isSelected(elem)) {
                return true;
            }
        }
        return false;
    }

    public boolean isSelected(Chain chain) {
        for (GlobalSelection selection : activeSelections) {
            if (selection.isSelected(chain)) {
                return true;
            }
        }
        return false;
    }

    public boolean isSelected(Structure structure) {
        for (Chain chain : structure.getChains()) {
            if (!isSelected(chain)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Adds a selection to selection manager.
     *
     * @param name currently added selection's name
     *
     * @return selection
     */
    public GlobalSelection addSelection(String name) {
        return addSelection(name, new GlobalSelection(generateSelectionId(), name));
    }

    /**
     * Adds a selection to selection manager.
     *
     * @param name            currently added selection's name
     * @param globalSelection selection to add
     *
     * @return selection
     */
    public GlobalSelection addSelection(String name, GlobalSelection globalSelection) {
        return addSelection(name, globalSelection, true);
    }

    /**
     * Adds a selection to selection manager.
     *
     * @param name            currently added selection's name
     * @param globalSelection selection to add
     * @param activate        if true, selection is activated as well
     *
     * @return selection
     */
    public GlobalSelection addSelection(String name, GlobalSelection globalSelection, boolean activate) {
        // create a new selection
        GlobalSelection selection = globalSelection;
        // if name is null, create generic name
        if (name == null) {
            selection.setName("Selection" + (String.valueOf(selection.getId())));
        }
        selections.put(selection.getId(), selection);
        fireSelectionAdded(selection);
        // sets the selection as active
        if (activate) {
            activateSelection(selection);
        }
        return selection;
    }

    // TODO this is only prototype, update
    public void updateSelection(GlobalSelection selection) {
        fireSelectionChanged(selection);
    }

    public void updateSelectionProperties(GlobalSelection selection) {
        fireSelectionPropertiesChanged(selection);
    }

    /**
     * Removes selections that do not contain any element.
     */
    public void removeEmptySelections() {
        List<GlobalSelection> gsList = new ArrayList<>(selections.values());

        for (int i = gsList.size() - 1; i >= 0; i--) {
            GlobalSelection gs = gsList.get(i);

            if (gs.isEmpty()) {
                deactivateSelection(gs);
                removeSelection(gs);
            }
        }
    }

    /**
     * Removes given selection from selection manager.
     *
     * @param selection
     */
    public void removeSelection(GlobalSelection selection) {

        // if selection was active
        if (activeSelections.contains(selection)) {
            deactivateSelection(selection);
            // if no selection is set as active and other selections are present
//            if ((activeSelections.isEmpty()) && (!selections.isEmpty())) {
//                // selection with lowest id is found and set as active
//                List<GlobalSelection> possiblyActive = new ArrayList<GlobalSelection>();
//                possiblyActive.addAll(selections.values());
//                GlobalSelection lowestIdSelection = possiblyActive.get(0);
//                for (int i = 1; i < possiblyActive.size(); i++) {
//                    if (possiblyActive.get(i).getId() < lowestIdSelection.getId()) {
//                        lowestIdSelection = possiblyActive.get(i);
//                    }
//                }
//                setActiveSelection(lowestIdSelection);
//            }
        }
        if (selections.containsValue(selection)) {
            selections.remove(selection.getId());
            fireSelectionRemoved(selection);
        }
    }

    /**
     * Gets all active selections.
     *
     * @return active selections
     */
    public List<GlobalSelection> getActiveSelections() {
        return activeSelections;
    }

    /**
     * Returns number of active selections.
     *
     * @return active selection count
     */
    public int getActiveSelectionCount() {
        return activeSelections.size();
    }

    /**
     * Returns first active selection.
     *
     * @return first active selection
     *
     * @throws NoSuchElementException when there is not any active selection
     */
    public GlobalSelection getFirstActiveSelection() {
        return activeSelections.stream().findFirst().get();
    }

    /**
     * Sets given selection as active.
     *
     * @param selection
     */
    public void activateSelection(GlobalSelection selection) {
        addActiveSelection(selection);
        fireActiveSelectionAdded(selection);
    }

    /**
     * Sets given selection as the only active selection.
     *
     * @param selection
     */
    public void activateSelectionExclusively(GlobalSelection selection) {
        clearActiveSelections();
        addActiveSelection(selection);
        fireActiveSelectionAdded(selection);
    }

    /**
     * Sets given selections as active.
     *
     * @param selectionsToActivate
     */
    public void activateSelections(List<GlobalSelection> selectionsToActivate) {
        activeSelections.addAll(selectionsToActivate);
        fireActiveSelectionsAdded(selectionsToActivate);
    }

    /**
     * Determines whether given selection is active.
     *
     * @param selection
     *
     * @return true if selection is active, false otherwise
     */
    public boolean isActive(GlobalSelection selection) {
        return activeSelections.contains(selection);
    }

    /**
     * Adds given selection among active selections.
     *
     * @param selection
     */
    private void addActiveSelection(GlobalSelection selection) {
        // sets selection as active if it is not active already
        if (!isActive(selection)) {
            activeSelections.add(selection);
            lastActiveSelection = selection;
            //selectionPanels.get(selection).activate();
        }
    }

    /**
     * Removes given selections from active selections.
     *
     * @param selection
     */
    public void deactivateSelection(GlobalSelection selection) {
        activeSelections.remove(selection);
        fireActiveSelectionRemoved(selection);
    }

    /**
     * Removes all active selections.
     */
    public void clearActiveSelections() {
        List<GlobalSelection> selectionsToRemove = new ArrayList<>(activeSelections);
        activeSelections.clear();
        fireActiveSelectionsRemoved(selectionsToRemove);
    }

    /**
     * Sets given selection given locked flag.
     *
     * @param selection
     * @param locked
     */
    public void setSelectionLocked(GlobalSelection selection, boolean locked) {
        if (locked) {
            selection.acquireLock();
        } else {
            selection.unlock();
        }
    }

    public Map<Integer, StructureSelection> getStructureSelections(Structure structure) {
        return structureSelections.get(structure);
    }

    public void addStructureSelection(Structure structure, int selectionId, StructureSelection structureSelection) {
        structureSelections.get(structure).put(selectionId, structureSelection);
    }

    public void removeStructureSelection(Structure structure, int selectionId) {
        structureSelections.get(structure).remove(selectionId);
    }

    @Override
    public void structureAdded(StructureEvent e) {
        structureSelections.put(e.getStructure(), new HashMap<>());
        // new structure selection is added to all selections
        for (GlobalSelection selection : getSelections()) {
            StructureSelection ss = new StructureSelection(e.getStructure(), selection);
            selection.addStructureSelection(e.getStructure(), ss);
            // structure selection is also added to the structure
            addStructureSelection(e.getStructure(), selection.getId(), ss);
        }
    }

    @Override
    public void structureRemoved(StructureEvent e) {
        for (GlobalSelection selection : getSelections()) {
            selection.removeStructureSelection(e.getStructure());
        }
        // if no structure is present, all existing selections are removed
        if (structureController.getStructures().isEmpty()) {
            List<Integer> selectionIds = new ArrayList<>(selections.keySet());
            for (int id : selectionIds) {
                removeSelection(selections.get(id));
            }
            clearActiveSelections();
        }
    }

    @Override
    public void structureChanged(StructureEvent e) {
        // TODO?
    }

    @Override
    public Object save(SaveContext context) throws Exception {
        List<StorableGlobalSelection> toSave = new ArrayList<>();

        for (GlobalSelection gs : selections.values()) {
            StorableGlobalSelection storableGS = new StorableGlobalSelection();
            storableGS.name = gs.getName();
            //storableGS.visible = gs.isVisible();
            storableGS.wasActive = isActive(gs);

            for (Map.Entry<Structure, StructureSelection> ss : gs.getStructureSelections().entrySet()) {
                // get "StorableStructure" previously saved by "LoaderController"
                StorableStructure structure = context.getStorable(ss.getKey(), StorableStructure.class);
                StorableStructureSelection storableSS = new StorableStructureSelection(ss.getValue());
                storableGS.structureSelections.put(structure, storableSS);
            }
            toSave.add(storableGS);
            context.addStorable(gs, storableGS);
        }

        return toSave;
    }

    @Override
    public void load(Object data, LoadContext context) throws Exception {
        @SuppressWarnings("unchecked")
        List<StorableGlobalSelection> toLoad = (List<StorableGlobalSelection>) data;

        resetSelectionIdCounter();
        EventQueueUtils.invokeAndWait(() -> {
            for (StorableGlobalSelection storableSelection : toLoad) {
                GlobalSelection gs = new GlobalSelection(generateSelectionId(), storableSelection.name);
                //gs.setVisible(storableSelection.visible);
                // load structure selections contained in global selection
                for (Map.Entry<StorableStructure, StorableStructureSelection> structureSelection
                        : storableSelection.structureSelections.entrySet()) {
                    StorableStructureSelection storableSS = structureSelection.getValue();

                    // get Structure previously loaded by LoaderControlle
                    Structure structure = context.getObject(structureSelection.getKey(), Structure.class);
                    if (structure == null) {
                        // structure may not have been loaded, missing files or error
                        log.info("Selection not loaded. Missing structure " + structureSelection.getKey().name);
                        continue;
                    }

                    // restore the selection
                    StructureSelection ss = new StructureSelection(structure, gs);
                    ss.select(structure.getAtoms(storableSS.atomSerialNumbers));
                    for (String idef : storableSS.residueSequenceNumbers) {
                        ss.select(structure.findResidue(idef));
                    }
                    ss.select(structure.getChains(storableSS.chainIdentifiers));
                    gs.addStructureSelection(structure, ss);
                    // add structure selection to the controller
                    addStructureSelection(structure, gs.getId(), ss);
                }
                // add global selection
                addSelection(gs.getName(), gs, storableSelection.wasActive);
                context.addObject(storableSelection, gs);
            }
        });
    }

    @Override
    public void structureElementsAdded(Structure structure, List<? extends StructureElement> elements) {
        // nothing
    }

    @Override
    public void structureElementsRemoved(Structure structure, List<? extends StructureElement> elements) {
        for (GlobalSelection s : selections.values()) {
            for (StructureElement e : elements) {
                if (s.isSelected(e)) {
                    s.deselect(e);
                }
            }
            // FIXME this is needed as hash codes are broken by, e.g., Residue.id changes
            s.refreshSelection();
        }
    }

    /**
     * Lets all the registered listeners know, that selection's parameters have changed.
     *
     * @param selection
     */
//    public void fireSelectionChangedEvent(GlobalSelection selection) {
//        if (!selectionEventListeners.isEmpty()) {
//            SelectionEvent event = new SelectionEvent(this, null, selection);
//            for (int i = 0; i < selectionEventListeners.size(); i++) {
//                selectionEventListeners.get(i).selectionChanged(event);
//            }
//        }
//    }
    /**
     * *************************************************************************
     * Event Listeners Management ************************************************************************
     */
    /**
     * Adds a selection event listener to collection of listeners.
     *
     * @param listener given selection event listener to be added
     */
    public void addSelectionListener(SelectionListener listener) {
        selectionListeners.add(listener);
    }

    public void removeSelectionListener(SelectionListener listener) {
        selectionListeners.remove(listener);
    }

    /**
     * Adds a selection activity event listener to collection of listeners.
     *
     * @param listener given selection activity event listener to be added
     */
    public void addSelectionActivityListener(SelectionActivityListener listener) {
        selectionActivityListeners.add(listener);
    }

    public void removeSelectionActivityListener(SelectionActivityListener listener) {
        selectionActivityListeners.remove(listener);
    }

    /**
     * Adds a selection change event listener to collection of listeners.
     *
     * @param listener given selection change event listener to be added
     */
    public void addSelectionChangeListener(SelectionChangeListener listener) {
        selectionChangeListeners.add(listener);
    }

    public void removeSelectionChangeListener(SelectionChangeListener listener) {
        selectionChangeListeners.remove(listener);
    }

    /**
     * Lets all the registered selection event listeners know, that a selection has been added.
     *
     * @param selection currently added selection
     */
    private void fireSelectionAdded(GlobalSelection selection) {
        for (SelectionListener listener : selectionListeners) {
            listener.selectionAdded(selection);
        }
    }

    /**
     * Lets all the registered selection event listeners know, that a selection havs been removed.
     *
     * @param selection currently removed selection
     */
    private void fireSelectionRemoved(GlobalSelection selection) {
        for (SelectionListener listener : selectionListeners) {
            listener.selectionRemoved(selection);
        }
    }

    /**
     * Lets all the registered selection activity event listeners know, that selection(s) have been activated.
     *
     * @param selections currently activated selection(s)
     */
    private void fireActiveSelectionsAdded(List<GlobalSelection> selections) {
        for (SelectionActivityListener listener : selectionActivityListeners) {
            listener.activeSelectionsAdded(selections);
        }
    }

    /**
     * Lets all the registered selection activity event listeners know, that a selection has been activated.
     *
     * @param selection currently activated selection
     */
    private void fireActiveSelectionAdded(GlobalSelection selection) {
        List<GlobalSelection> activatedSelections = new ArrayList<>();
        activatedSelections.add(selection);
        fireActiveSelectionsAdded(activatedSelections);
    }

    /**
     * Lets all the registered selection activity event listeners know, that selection(s) have been deactivated.
     *
     * @param selections currently deactivated selection(s)
     */
    private void fireActiveSelectionsRemoved(List<GlobalSelection> selections) {
        for (SelectionActivityListener listener : selectionActivityListeners) {
            listener.activeSelectionsRemoved(selections);
        }
    }

    /**
     * Lets all the registered selection activity event listeners know, that a selection has been deactivated.
     *
     * @param selection currently deactivated selection
     */
    private void fireActiveSelectionRemoved(GlobalSelection selection) {
        List<GlobalSelection> deactivatedSelections = new ArrayList<>();
        deactivatedSelections.add(selection);
        fireActiveSelectionsRemoved(deactivatedSelections);
    }

    /**
     * Lets all the registered selection change event listeners know, that structure element(s) have been selected.
     *
     * @param elements added structure element(s)
     */
    private void fireSelectionElementsAdded(GlobalSelection selection, List<StructureElement> elements) {
        for (SelectionChangeListener listener : selectionChangeListeners) {
            listener.selectionElementsAdded(selection, elements);
        }
    }

    /**
     * Lets all the registered selection change event listeners know, that a structure element has been selected.
     *
     * @param element added structure element
     */
    private void fireSelectionElementAdded(GlobalSelection selection, StructureElement element) {
        fireSelectionElementsAdded(selection, Collections.singletonList(element));
    }

    /**
     * Lets all the registered selection change event listeners know, that structure element(s) have been deselected.
     *
     * @param elements removed structure element(s)
     */
    private void fireSelectionElementsRemoved(GlobalSelection selection, List<StructureElement> elements) {
        for (SelectionChangeListener listener : selectionChangeListeners) {
            listener.selectionElementsRemoved(selection, elements);
        }
    }

    /**
     * Lets all the registered selection change event listeners know, that a structure element has been deselected.
     *
     * @param element deselected structure element
     */
    private void fireSelectionElementRemoved(GlobalSelection selection, StructureElement element) {
        fireSelectionElementsRemoved(selection, Collections.singletonList(element));
    }
    
     /**
     * Lets all the registered selection change event listeners know, that a selection name changed.
     */
    public void fireSelectionNameChanged(GlobalSelection selection) {
        for (SelectionChangeListener listener : selectionChangeListeners) {
            listener.selectionNameChanged(selection);
        }
    }

    /**
     * Lets all the registered selection event listeners know, that a selection's parameters have been changed.
     *
     * @param selection currently changed selection
     */
    private void fireSelectionPropertiesChanged(GlobalSelection selection) {
        for (SelectionListener listener : selectionListeners) {
            listener.selectionPropertiesChanged(selection);
        }
    }
    
  

    /**
     * Lets all the registered selection change event listeners know, that selection elements have been added and/or
     * removed (e.g. invert).
     */
    public void fireSelectionChanged(GlobalSelection selection) {
        for (SelectionChangeListener listener : selectionChangeListeners) {
            listener.selectionChanged(selection);
        }
    }

}
