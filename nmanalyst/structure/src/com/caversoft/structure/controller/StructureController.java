package com.caversoft.structure.controller;

import com.caversoft.core.utilities.file.FileUtilities;
import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import com.caversoft.structure.StructureElement;
import com.caversoft.structure.symmetry.SymmetryController;
import cz.visitlab.structure.algorithm.BondComputation;
import com.caversoft.structure.algorithm.HydrogenComputation;
import com.caversoft.structure.algorithm.PartialChargeComputation;
import cz.caver.workspace.WorkspaceController;
import cz.visitlab.core.util.FileUtils;
import cz.visitlab.data.AbstractActivityController;
import java.awt.EventQueue;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import net.tascalate.concurrent.CompletableTask;
import net.tascalate.concurrent.Promise;
import net.tascalate.concurrent.Promises;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.util.Lookup;
import org.openide.util.RequestProcessor;
import org.openide.util.lookup.ServiceProvider;
import cz.visitlab.structure.controller.IStructureActivityListener;

/**
 * Singleton class for controlling structures and related events.
 */
@ServiceProvider(service = StructureController.class)
public class StructureController extends AbstractActivityController<Structure> {

//==============================================================================
// Variables
//==============================================================================
    /**
     * Log.
     */
    private Log log = new Log(getClass().getName());

    /**
     * Registered listeners for structure activity events.
     * <p>
     * JB: This is no longer used, instead we are using the notification system.
     */
    //private final List<IStructureActivityListener> structureActivityListeners = new ArrayList<>();
//==============================================================================
// Factory
//==============================================================================
    /**
     * Returns a default instance of this controller using the lookup API.
     *
     * @return the default instance of this controller
     */
    public final static StructureController getDefault() {
        return Lookup.getDefault().lookup(StructureController.class);
    }

//==============================================================================
// Aliases (mostly for backwards compatibility)
//==============================================================================
    /**
     * Alias for the {@link #getActiveDataItemsCount} method.
     */
    public int getActiveStructureCount() {
        return getActiveDataItemsCount();
    }

    /**
     * Alias for the {@link #getFirstActiveDataItem} method.
     */
    public Structure getFirstActiveStructure() {
        return getFirstActiveDataItem();
    }

    /**
     * Alias for the {@link #getActiveDataItems} method.
     */
    public HashSet<Structure> getActiveStructures() {
        return getActiveDataItems();
    }

    /**
     * Adds a structure activity event listener to the collection of listeners.
     *
     * @param listener the structure activity event listener to be added
     *
     * @deprecated use {@link #registerListener} instead
     */
    public void addStructureActivityListener(IStructureActivityListener listener) {
        registerListener(listener);
    }

    /**
     * Removes a structure activity event listener.
     *
     * @param listener the structure activity event listener to be removed
     *
     * @deprecated use {@link #removeListener} instead
     */
    public void removeStructureActivityListener(IStructureActivityListener listener) {
        removeListener(listener);
    }

//==============================================================================
// Activity Methods
//==============================================================================
    /**
     * Activates only a specified structure and deactivates all others.
     * <p>
     * Alias for the {@link #getActiveDataItems} method.
     *
     * @param structure the structure to activate
     */
    public void setActiveStructure(Structure structure) {
        setActiveDataItem(structure);
    }

    /**
     * Activates a specified structure.
     * <p>
     * This is an alias for {@link #addActiveDataItems} method for backward
     * compatibility.
     *
     * @param structure the structure to activate
     */
    public void addActiveStructure(Structure structure) {
        addActiveDataItem(structure);
    }

    /**
     * Activates a specified structures.
     * <p>
     * This is an alias for {@link #addActiveDataItems} method for backward
     * compatibility.
     *
     * @param structures the structures to activate
     */
    public void addActiveStructures(List<Structure> structures) {
        addActiveDataItems(structures);
    }

    /**
     * Deactivates a specified collection of data items.
     * <p>
     * This is an alias for {@link #removeActiveDataItems} method for backward
     * compatibility.
     *
     * @param structures the collection of structure to remove
     */
    public void removeActiveStructures(List<Structure> structures) {
        removeActiveDataItems(structures);
    }

    /**
     * Removes a specified structure from active structures.
     * <p>
     * This is an alias for {@link #removeActiveDataItem} method for backward
     * compatibility.
     *
     * @param structure the structure to remove
     */
    public void removeActiveStructure(Structure structure) {
        removeActiveDataItem(structure);
    }

    /**
     * Sets all structures as active.
     */
    public void setAllStructuresActive() {
        List<Structure> addedStructures = new ArrayList<>();
        for (Structure structure : structures) {
            if (!activeDataItems.contains(structure)) {
                activeDataItems.add(structure);
                addedStructures.add(structure);
            }
        }
        if (!addedStructures.isEmpty()) {
            IStructureActivityListener.fireActiveStructuresAdded(this, addedStructures);
        }
    }

    /**
     * Inverts the current selection of active structures.
     */
    public void invertSelection() {
        List<Structure> notSelectedStructure = new ArrayList<>();
        List<Structure> selectedStructure = new ArrayList<>();
        for (Structure structure : structures) {
            if (!activeDataItems.contains(structure)) {
                activeDataItems.add(structure);
                notSelectedStructure.add(structure);
            } else {
                activeDataItems.remove(structure);
                selectedStructure.add(structure);
            }
        }
        if (!notSelectedStructure.isEmpty()) {
            IStructureActivityListener.fireActiveStructuresAdded(this, notSelectedStructure);
        }
        if (!selectedStructure.isEmpty()) {
            IStructureActivityListener.fireActiveStructuresRemoved(this, selectedStructure);
        }
    }

    /**
     * Clears the list of active structures.
     * <p>
     * This is an alias for {@link #clearActiveDataItems} method for backward
     * compatibility.
     */
    public void clearActiveStructures() {
        clearActiveDataItems();
    }

//==============================================================================
// Methods (Structure Removal)
//==============================================================================
    /**
     * Removes a specified list of structures.
     *
     * @param structures the structures to remove
     */
    public void removeStructures(List<Structure> structures) {
        this.structures.removeAll(structures);
        locks.keySet().removeAll(structures);

        // mark all structure as removed
        for (Structure structure : structures) {
            structure.markedAsRemoved();
        }

        // if structure was active
        removeActiveStructures(structures);

        // close atom positions resource
        for (Structure structure : structures) {
            closeAtomPositions(structure);
        }

        if (isEmpty()) {
            workspaceController.setStructuresModified(false);
        }

        for (Structure structure : structures) {
            log.info("Structure " + structure.getName() + " (" + structure.getSourceFileName() + ") closed.");
            fireStructureRemoved(structure);
        }
    }

    /**
     * Removes a specified structure.
     *
     * @param structure the structure to remove
     */
    public void removeStructure(Structure structure) {
        structures.remove(structure);
        structure.markedAsRemoved();

        // if structure was active
        if (activeDataItems.contains(structure)) {
            removeActiveStructure(structure);
            // if no structure is active and some structures are left
            if (activeDataItems.isEmpty() && !structures.isEmpty()) {
                // first structure is set as activeDataItems
                setActiveStructure(structures.iterator().next());
            }
        }

        // close atom positions resource
        closeAtomPositions(structure);

        if (isEmpty()) {
            workspaceController.setStructuresModified(false);
        }

        log.info("Structure " + structure.getName() + " (" + structure.getSourceFileName() + ") closed.");
        fireStructureRemoved(structure);
    }

    /**
     * Removes all currently loaded structures.
     */
    public void clearStructures() {
        clearActiveStructures();
        List<Structure> structuresToRemove = new ArrayList<>(structures);
        for (Structure structure : structuresToRemove) {
            structures.remove(structure);
            structure.markedAsRemoved();

            // close atom positions resource
            closeAtomPositions(structure);

            log.info("Structure " + structure.getName() + " (" + structure.getSourceFileName() + ") closed.");
            fireStructureRemoved(structure);
        }
        workspaceController.setStructuresModified(false);
    }

//==============================================================================
// Methods (Locks)
//==============================================================================
    /**
     * Locks the structure for reading.
     * <p>
     * Note that if the controller does not contains the structure, the method
     * does nothing.
     *
     * @param structure the structure to lock
     */
    public void lockStructureRead(Structure structure) {
        if (locks.containsKey(structure)) {
            locks.get(structure).readLock().lock();
        } else {
            // fails silently
        }
    }

    /**
     * Locks the structure for writing.
     * <p>
     * Note that if the controller does not contains the structure, the method
     * does nothing.
     *
     * @param structure the structure to lock
     */
    public void lockStructureWrite(Structure structure) {
        if (locks.containsKey(structure)) {
            locks.get(structure).writeLock().lock();
        } else {
            // fails silently
        }
    }

    /**
     * Locks the structure for reading (if possible).
     * <p>
     * Note that if the controller does not contains the structure, the method
     * does nothing.
     *
     * @param structure the structure to lock
     *
     * @return {@code true} if the structure was locked; {@code false otherwise}
     */
    public boolean tryLockStructureRead(Structure structure) {
        if (locks.containsKey(structure)) {
            return locks.get(structure).readLock().tryLock();
        } else {
            return false;
        }
    }

    /**
     * Unlocks the structure for reading.
     * <p>
     * Note that if the controller does not contains the structure, the method
     * does nothing.
     *
     * @param structure the structure to unlock
     */
    public void unlockStructureRead(Structure structure) {
        if (locks.containsKey(structure)) {
            locks.get(structure).readLock().unlock();
        } else {
            // fails silently
        }
    }

    /**
     * Unlocks the structure for writing.
     * <p>
     * Note that if the controller does not contains the structure, the method
     * does nothing.
     *
     * @param structure the structure to unlock
     */
    public void unlockStructureWrite(Structure structure) {
        if (locks.containsKey(structure)) {
            locks.get(structure).writeLock().unlock();
        } else {
            // fails silently
        }
    }

//==============================================================================
// AbstractDataController
//==============================================================================
    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link IStructureActivityListener}s are notified.
     */
    @Override
    protected void onActiveDataItemAdded(Structure item) {
        IStructureActivityListener.fireActiveStructureAdded(this, item);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link IStructureActivityListener}s are notified.
     */
    @Override
    protected void onActiveDataItemAdded(List<Structure> items) {
        IStructureActivityListener.fireActiveStructuresAdded(this, items);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link IStructureActivityListener}s are notified.
     */
    @Override
    protected void onActiveDataItemRemoved(Structure item) {
        IStructureActivityListener.fireActiveStructureRemoved(this, item);
    }

    /**
     * {@inheritDoc}
     * <p>
     * When invoked the {@link IStructureActivityListener}s are notified.
     */
    @Override
    protected void onActiveDataItemRemoved(List<Structure> items) {
        IStructureActivityListener.fireActiveStructuresRemoved(this, items);
    }

//==============================================================================
// NOT CLEANED
//==============================================================================
    private WorkspaceController workspaceController = Lookup.getDefault().lookup(WorkspaceController.class);
    /**
     * Unique ID of currently loaded structure.
     */
    private int structureIdCounter;
    /**
     * Registered listeners for basic structure events.
     */
    private final List<StructureListener> structureListeners;
    /**
     * Registered listeners for structure change events.
     */
    private final List<StructureModificationListener> structureModificationListeners;
    /**
     * Registered listeners for structure lock events.
     */
    private final List<StructureLockListener> structureLockListeners;
    /**
     * Registered listeners for structures order events.
     */
    private final List<StructuresOrderListener> structureOrderListeners;
    /**
     * Stored structures.
     */
    private final List<Structure> structures = new ArrayList<>();
    private final Map<Structure, String> originalNames = new HashMap<>();

    /**
     * External structure data synchronization.
     */
    private final Map<Structure, ReentrantReadWriteLock> locks;
    /**
     * Request processor for post-processing structures.
     */
    private final RequestProcessor rp = new RequestProcessor("CA-Structure-Post-Processor", 1, true);

    public StructureController() {
        structureIdCounter = 0;
        structureListeners = new ArrayList<>();
        structureModificationListeners = new ArrayList<>();
        structureLockListeners = new ArrayList<>();
        structureOrderListeners = new ArrayList<>();
        locks = Collections.synchronizedMap(new HashMap<>()); // TODO is sync needed and is it safe?
    }

    /**
     * Generates a new unique structure ID. Uses monotonically increasing
     * counter that never resets.
     *
     * @return ID for new structure
     */
    private int generateStructureId() {
        // Overflow protection: if we somehow reach MAX_VALUE, 
        // use a fallback based on current time
        if (structureIdCounter == Integer.MAX_VALUE) {
            log.warn("Structure ID counter reached MAX_VALUE, using time-based fallback");
            structureIdCounter = (int) (System.currentTimeMillis() & 0x7FFFFFFF);
        }
        return ++structureIdCounter;
    }

    /**
     * @deprecated This method should NOT be called. Structure IDs must remain
     * globally unique across the application lifecycle to prevent equality
     * collisions with stale async references. Workspace loading does not
     * require ID reset as Structure IDs are not persisted.
     *
     * Kept for backward compatibility but logs a warning if called.
     */
    @Deprecated
    public void resetStructureIdCounter() {
        log.warn("resetStructureIdCounter() called - this is deprecated and may cause "
                + "Structure equality collisions. Stack trace for debugging:",
                new Exception("Call site trace"));
        // Do NOT actually reset: structureIdCounter = 0;
    }

    /**
     * Finds loaded structure by given name.
     *
     * @param name name of desired structure
     *
     * @return structure with given name or null in case of such structure was
     * not found
     */
    public Structure getStructure(String name) {
        for (Structure structure : structures) {
            if (structure.getName().equalsIgnoreCase(name)) {
                return structure;
            }
        }
        return null;
    }

    /**
     * Rename existing structure.
     *
     * @param structure loaded structure
     * @param structureName desired name of structure
     *
     * @return true if successful or false if structure with such name (ignoring
     * case) is present
     */
    public boolean renameStructure(Structure structure, String structureName) {
        for (Structure other : structures) {
            if (other.getId() != structure.getId()
                    && // only check for same name in other structures
                    other.getName().equalsIgnoreCase(structureName)) {
                return false;
            }
        }
        structure.setName(structureName);
        fireStructureChanged(structure, false);
        return true;
    }

    /**
     * Returns all existing structures.
     *
     * @return all structures
     */
    public List<Structure> getStructures() {
        return structures;
    }

    public int getStructureCount() {
        return structures.size();
    }

    public Structure getFirstStructure() {
        return structures.isEmpty() ? null : structures.get(0);
    }

    /**
     * Can be used to checked whether the structure really exists. Dependant
     * controllers (e.g. RenderManager) can be out of sync when a structure is
     * removed.
     *
     * @param structure
     *
     * @return whether the structure exists or not
     */
    public boolean structureExists(Structure structure) {
        return structures.contains(structure);
    }

    /**
     * Adds structure to the structure controller. Structures are added
     * asynchronously so that the calling thread (EDT) is not blocked.
     *
     * @param structures structures to be added to the application
     * @param ph progress handle
     *
     * @return promise which can be used to chain async operations or to wait
     */
    public Promise<Void> addStructure(Structure structure) {
        return addStructures(Collections.singletonList(structure), null);
    }

    /**
     * Adds structures to the structure controller. Structures are added
     * asynchronously so that the calling thread (EDT) is not blocked.
     *
     * @param structures structures to be added to the application
     * @param ph progress handle
     *
     * @return promise which can be used to chain async operations or to wait
     */
    public Promise<Void> addStructures(List<Structure> structures, ProgressHandle ph) {
        if (structures == null || structures.isEmpty()) {
            return Promises.success(null);
        }

        return CompletableTask
                .supplyAsync(() -> preprocessStructures(structures, ph), rp)
                .thenAcceptAsync(sme -> addStructuresImpl(structures, sme), EventQueue::invokeLater);
    }

    /**
     * Assigns structure ID, validates name and computes, .e.g, bonds.
     */
    private Map<Structure, Set<StructureElement>> preprocessStructures(
            List<Structure> structures, ProgressHandle ph) {

        Map<Structure, Set<StructureElement>> modifications = new HashMap<>();

        for (Structure s : structures) {
            if ((s.getId() == 0) || (s.getId() <= structureIdCounter)) {
                s.setId(generateStructureId());
            } else {
                // AJ: proably this is used when loading workspace
                // FIXME structure controller should store this for itself
                structureIdCounter = s.getId();
            }

            // if structure is MD simulation, its name is set according to parent directory
            if (s.isDynamic()) {
                List<File> sources = s.getSources();
                String firstSourceName = sources.get(0).getName();
                if ("pdb".equals(FileUtils.getFileExtension(firstSourceName))) {
                    boolean sameSource = true;
                    for (int i = 1; i < sources.size(); i++) {
                        if (!sources.get(i).getName().startsWith(firstSourceName)) {
                            sameSource = false;
                            break;
                        }
                    }

                    if (sameSource) {
                        // dynamics was loaded from multiple MODELs
                        s.setName(FileUtilities.getFileName(sources.get(0).getName()));
                    } else {
                        s.setName(sources.get(0).getParentFile().getName());
                    }
                }
            }

            // load symmetries
            Set<StructureElement> modifiedElements = null;
            try {
                boolean symmetries = s.getSymmetries().size() > 1;
                if (symmetries) {
                    // WARNING toggling structure symmetry fires events before structure addition
                    SymmetryController sc = Lookup.getDefault().lookup(SymmetryController.class);
                    modifiedElements = sc.toggleAllStructureSymmetry(s, true);
                }
            } catch (Exception ex) {
                log.error("Enabling symmetries failed", ex);
            }
            if (modifiedElements != null) {
                modifications.put(s, modifiedElements);
            }

            // structure is postprocessed
            postprocessStructure(s, ph);
        }

        return modifications;
    }

    /**
     * Adds preprocessed structures and fires events.
     */
    private void addStructuresImpl(List<Structure> structures, Map<Structure, Set<StructureElement>> modifications) {
        for (Structure s : structures) {
            String originalName = s.getName();

            // structure's unique name is ensured
            long similar = getStructures().stream()
                    .filter(s2 -> s.getName().equals(originalNames.get(s2))).count();

            if (similar > 0) { // if a structure with similar name has been found
                // structure might not have PDB ID, i.e., may be null
                long similarPDBId = getStructures().stream()
                        .filter(s2 -> Objects.equals(s.getPDBId(), s2.getPDBId())).count();

                if (s.getPDBId() != null && similarPDBId > 0) {
                    if (s.isDynamic()) {
                        File firstSnapshotSource = s.getTopologySource();
                        if (firstSnapshotSource == null) {
                            firstSnapshotSource = s.getSources().get(0);
                        }
                        s.setName(firstSnapshotSource.getParentFile().getName() + " (" + (similarPDBId + 1) + ")");
                    } else {
                        s.setName(s.getPDBId() + " (" + (similarPDBId + 1) + ")");
                    }
                } else {
                    s.setName(s.getName() + " (" + (similar + 1) + ")");
                }
            }

            // structure is added
            this.structures.add(s);
            originalNames.put(s, originalName);
            locks.put(s, new ReentrantReadWriteLock());

            // listeners are notified about structure addition
            fireStructureAdded(s);

            // fire elements added if some
            Set<StructureElement> modifiedElements = modifications.get(s);
            if (modifiedElements != null) {
                fireStructureElementsAdded(s, new ArrayList<>(modifiedElements));
            }

            // logs are performed, events fired
            log.info("Structure " + s.getName() + " (" + s.getSourceFileName() + ") opened.");
        }

        // sets last structure as active
        if (!this.structures.isEmpty()) {
            Structure last = this.structures.get(this.structures.size() - 1);
            setActiveStructure(last);
        }
    }

    /**
     * Performs all postprocessing algorithms on loaded structure.
     *
     * @param structure loaded structure to be postprocessed
     * @param ph progress handle for custom message displaying
     */
    private void postprocessStructure(Structure structure, ProgressHandle ph) {
        // missing C-terminus oxygen is added
        HydrogenComputation hc = new HydrogenComputation();
        hc.addOxygensToCTerms(structure);
        // computation of bonds which were not present in the PDB file
//        if (ph != null) {
//            if (structure.getSnapshotCount() == 1) {
//                ph.setDisplayName("Computing bonds " + structure.getPDBId() + "...");
//            } else {
//                ph.setDisplayName("Computing bonds for " + structure.getSource().get(0).getParentFile().getName() + "...");
//            }
//        }
        try {
            BondComputation.computeBonds(structure);
        } catch (Exception ex) {
            log.error("Bond computation failed", ex);
        }
        // computation of partial charges
//        if (ph != null) {
//            ph.setDisplayName("Computing partial charges for structure " + structure.getName() + "...");
//        }
        try {
            if (structure.getMaxPartialCharge() <= 0f && structure.getMinPartialCharge() <= 0f) {
                PartialChargeComputation.computePartialCharges(structure);
            }
        } catch (Exception ex) {
            log.error("Partial charge computation failed", ex);
        }

        // compute B-factor statistics, B-factor is -1 if it is not defined for atom
        double minBFactor = structure.getAtoms().stream()
                .mapToDouble(a -> a.getTemperatureFactor())
                .filter(bf -> bf > 0.0)
                .min().orElse(Double.NaN);
        double maxBFactor = structure.getAtoms().stream()
                .mapToDouble(a -> a.getTemperatureFactor())
                .filter(bf -> bf > 0.0)
                .max().orElse(Double.NaN);
        if (!Double.isNaN(minBFactor) /* && !Double.isNaN(maxBFactor) */) {
            structure.setMinTemperatureFactor((float) minBFactor);
            structure.setMaxTemperatureFactor((float) maxBFactor);
        }

        structure.refreshPresentElementTypes();
    }

    /**
     * The method is shortcut to
     * {@link #updateStructure(com.caversoft.structure.Structure, false)}.
     *
     * @param structure
     */
    public void updateStructure(Structure structure) {
        updateStructure(structure, false);
    }

    /**
     * The method provides API to change the structure data outside the
     * controller and to reflect these changes by firing a structure change
     * event.
     *
     * @param structure
     * @param secondaryStructure
     */
    public void updateStructure(Structure structure, boolean secondaryStructure) {
        lockStructureRead(structure);
        try {
            fireStructureChanged(structure, secondaryStructure);
        } finally {
            unlockStructureRead(structure);
        }
    }

    public void updateStructureAddedElements(Structure structure, List<? extends StructureElement> elements) {
        lockStructureRead(structure);
        try {
            fireStructureElementsAdded(structure, elements);
        } finally {
            unlockStructureRead(structure);
        }
    }

    public void updateStructureRemovedElements(Structure structure, List<? extends StructureElement> elements) {
        lockStructureRead(structure);
        try {
            fireStructureElementsRemoved(structure, elements);
        } finally {
            unlockStructureRead(structure);
        }
    }

    private void closeAtomPositions(Structure structure) {
        try {
            structure.getAtomPositions().close();
        } catch (Exception ex) {
            log.warn("Error closing atom positions for " + structure.getName() + ". " + ex.getMessage());
        }
    }

    // Event Listeners Management *********************************************
    /**
     * Adds a structure event listener to the collection of listeners.
     *
     * @param listener given structure event listener to be added
     */
    public void addStructureListener(StructureListener listener) {
        structureListeners.add(listener);
    }

    public void removeStructureListener(StructureListener listener) {
        structureListeners.remove(listener);
    }

    /**
     * Adds a structure activity event listener to the collection of listeners.
     *
     * @param listener given structure activity event listener to be added
     */
    public void addStructureModificationListener(StructureModificationListener listener) {
        structureModificationListeners.add(listener);
    }

    public void addStructuresOrderChangedListener(StructuresOrderListener listener) {
        structureOrderListeners.add(listener);
    }

    /**
     * Lets all the registered event listeners know, that a structure has been
     * added.
     *
     * @param structure currently added structure
     */
    private void fireStructureAdded(Structure structure) {
        if (!structureListeners.isEmpty()) {
            StructureEvent event = new StructureEvent(this, structure);
            for (int i = 0; i < structureListeners.size(); i++) {
                structureListeners.get(i).structureAdded(event);
            }
        }
    }

    /**
     * Lets all the registered event listeners know, that a structure has been
     * removed.
     *
     * @param structure currently removed structure
     */
    private void fireStructureRemoved(Structure structure) {
        if (!structureListeners.isEmpty()) {
            StructureEvent event = new StructureEvent(this, structure);
            for (int i = 0; i < structureListeners.size(); i++) {
                structureListeners.get(i).structureRemoved(event);
            }
        }
    }

    public void fireStructureOrderChangedEvent(List<Structure> structures) {
        if (!structureOrderListeners.isEmpty()) {
            StructuresEvent event = new StructuresEvent(this, structures);
            // xjurc: FIXME this is incorrect
            // elimination of concurency exception!!!
            //for (StructureListener structureEventListener : structureListeners) {
            for (int i = 0; i < structureOrderListeners.size(); i++) {
                structureOrderListeners.get(i).structuresOrderChanged(event);
            }
        }
    }

    /**
     * Lets all the registered event listeners know, that a structure has been
     * changed.
     *
     * @param structure currently changed structure
     */
    private void fireStructureChanged(Structure structure, boolean secondaryStructure) {
        if (!structureListeners.isEmpty()) {
            StructureEvent event = new StructureEvent(this, structure, secondaryStructure);
            // xjurc: FIXME this is incorrect
            // elimination of concurency exception!!!
            //for (StructureListener structureEventListener : structureListeners) {
            for (int i = 0; i < structureListeners.size(); i++) {
                structureListeners.get(i).structureChanged(event);
            }
        }
    }

    /**
     * Indicates whether there are any structures loaded.
     *
     * @return true if any structures are loaded, false otherwise
     */
    public boolean isEmpty() {
        return structures.isEmpty();
    }

    /**
     * Lets all the registered event listeners know, that structure's elements
     * have been added.
     *
     * @param structure related structure
     * @param addedElements removed elements
     */
    private void fireStructureElementsAdded(Structure structure, List<? extends StructureElement> addedElements) {
        structure.setInternallyModified(true);
        workspaceController.setStructuresModified(true);
        for (StructureModificationListener listener : structureModificationListeners) {
            listener.structureElementsAdded(structure, addedElements);
        }
    }

    /**
     * Lets all the registered event listeners know, that structure's elements
     * have been removed.
     *
     * @param structure related structure
     * @param removedElements removed elements
     */
    private void fireStructureElementsRemoved(Structure structure, List<? extends StructureElement> removedElements) {
        structure.setInternallyModified(true);
        workspaceController.setStructuresModified(true);
        for (StructureModificationListener listener : structureModificationListeners) {
            listener.structureElementsRemoved(structure, removedElements);
        }
    }

}
