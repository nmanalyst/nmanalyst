/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.util;

import com.caversoft.structure.Structure;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMACombination;
import java.util.logging.Logger;
import java.util.logging.Level;

/**
 * Manages the loading context for workspace restoration. This class tracks
 * whether workspace loading is in progress and accumulates selection changes to
 * be applied in batch after loading completes.
 *
 * Thread-safe implementation using concurrent collections and atomic
 * operations.
 */
public class LoadingContextManager {

    private static final Logger LOG = Logger.getLogger(LoadingContextManager.class.getName());

    // Singleton instance - could also be managed by NMAController
    private static LoadingContextManager instance;

    // Core state tracking
    private final AtomicBoolean isWorkspaceLoading = new AtomicBoolean(false);
    private final AtomicBoolean isBatchProcessing = new AtomicBoolean(false);

    // Pending selection states per structure
    private final ConcurrentHashMap<Structure, PendingSelectionState> pendingStates = new ConcurrentHashMap<>();

    // Thread safety for complex operations
    private final ReadWriteLock stateLock = new ReentrantReadWriteLock();

    /**
     * Represents pending selection changes for a structure during loading
     */
    public static class PendingSelectionState {

        private final Set<NMA> modesToSelect = Collections.synchronizedSet(new LinkedHashSet<>());
        private final Set<NMA> modesToDeselect = Collections.synchronizedSet(new LinkedHashSet<>());
        private volatile NMACombination targetCombination;
        private volatile boolean shouldClearAllSelections = false;
        private volatile boolean hasBeenProcessed = false;

        public Set<NMA> getModesToSelect() {
            return modesToSelect;
        }

        public Set<NMA> getModesToDeselect() {
            return modesToDeselect;
        }

        public NMACombination getTargetCombination() {
            return targetCombination;
        }   
        
        /**
         * Adds a mode to be selected when batch is applied
         */
        public void addModeToSelect(NMA mode) {
            if (mode != null) {
                modesToDeselect.remove(mode);  // Remove from deselect if present
                modesToSelect.add(mode);
            }
        }

        /**
         * Adds a mode to be deselected when batch is applied
         */
        public void addModeToDeselect(NMA mode) {
            if (mode != null) {
                modesToSelect.remove(mode);  // Remove from select if present
                modesToDeselect.add(mode);
            }
        }

        /**
         * Sets the target combination that should be active after loading
         */
        public void setTargetCombination(NMACombination combination) {
            this.targetCombination = combination;
            if (combination != null) {
                // When setting a combination, its modes should be in the select list
                modesToSelect.addAll(combination.getNmaSet());
            }
        }

        /**
         * Marks that all selections should be cleared before applying new ones
         */
        public void markForClearAll() {
            this.shouldClearAllSelections = true;
        }

        /**
         * Clears all pending state
         */
        public void clear() {
            modesToSelect.clear();
            modesToDeselect.clear();
            targetCombination = null;
            shouldClearAllSelections = false;
            hasBeenProcessed = false;
        }

        /**
         * Checks if there are any pending changes
         */
        public boolean hasPendingChanges() {
            return !modesToSelect.isEmpty()
                    || !modesToDeselect.isEmpty()
                    || targetCombination != null
                    || shouldClearAllSelections;
        }
    }

    /**
     * Gets the singleton instance
     */
    public static synchronized LoadingContextManager getInstance() {
        if (instance == null) {
            instance = new LoadingContextManager();
        }
        return instance;
    }

    private LoadingContextManager() {
        // Private constructor for singleton
    }

    /**
     * Starts workspace loading context. After this call, selection events will
     * be accumulated instead of processed immediately.
     */
    public void startWorkspaceLoading() {
        stateLock.writeLock().lock();
        try {
            if (isWorkspaceLoading.compareAndSet(false, true)) {
                pendingStates.clear();  // Clear any old pending states
                LOG.log(Level.INFO, "Workspace loading context started - selection batching enabled");
            } else {
                LOG.log(Level.WARNING, "Attempted to start workspace loading but it was already active");
            }
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    /**
     * Ends workspace loading context. This does NOT automatically apply pending
     * selections - call applyPendingSelections() separately.
     */
    public void endWorkspaceLoading() {
        stateLock.writeLock().lock();
        try {
            if (isWorkspaceLoading.compareAndSet(true, false)) {
                LOG.log(Level.INFO, "Workspace loading context ended");
            } else {
                LOG.log(Level.WARNING, "Attempted to end workspace loading but it was not active");
            }
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    /**
     * Checks if workspace loading is currently in progress
     */
    public boolean isLoadingWorkspace() {
        return isWorkspaceLoading.get();
    }

    /**
     * Checks if batch processing is currently in progress
     */
    public boolean isBatchProcessing() {
        return isBatchProcessing.get();
    }

    /**
     * Sets the batch processing flag
     */
    public void setBatchProcessing(boolean processing) {
        isBatchProcessing.set(processing);
    }

    /**
     * Determines if selection events should be deferred
     */
    public boolean shouldDeferSelection() {
        return isWorkspaceLoading.get() && !isBatchProcessing.get();
    }

    /**
     * Gets or creates pending selection state for a structure
     */
    public PendingSelectionState getPendingState(Structure structure) {
        return pendingStates.computeIfAbsent(structure, k -> new PendingSelectionState());
    }

    /**
     * Records a selection change to be applied later
     */
    public void recordSelectionChange(Structure structure, NMA mode, boolean shouldBeSelected) {
        if (!shouldDeferSelection()) {
            LOG.log(Level.FINE, "Not deferring selection for mode {0} - not in loading context",
                    mode != null ? mode.getName() : "null");
            return;
        }

        stateLock.readLock().lock();
        try {
            PendingSelectionState state = getPendingState(structure);
            if (shouldBeSelected) {
                state.addModeToSelect(mode);
                LOG.log(Level.FINE, "Deferred selection of mode {0} for structure {1}",
                        new Object[]{mode.getName(), structure.getName()});
            } else {
                state.addModeToDeselect(mode);
                LOG.log(Level.FINE, "Deferred deselection of mode {0} for structure {1}",
                        new Object[]{mode.getName(), structure.getName()});
            }
        } finally {
            stateLock.readLock().unlock();
        }
    }

    /**
     * Records a combination to be set as active after loading
     */
    public void recordCombinationChange(Structure structure, NMACombination combination) {
        if (!shouldDeferSelection()) {
            return;
        }

        stateLock.readLock().lock();
        try {
            PendingSelectionState state = getPendingState(structure);
            state.setTargetCombination(combination);
            LOG.log(Level.FINE, "Deferred combination change for structure {0} with {1} modes",
                    new Object[]{structure.getName(),
                        combination != null ? combination.getNmaSet().size() : 0});
        } finally {
            stateLock.readLock().unlock();
        }
    }

    /**
     * Gets all structures with pending changes
     */
    public Set<Structure> getStructuresWithPendingChanges() {
        return new HashSet<>(pendingStates.keySet());
    }

    /**
     * Clears pending state for a specific structure
     */
    public void clearPendingState(Structure structure) {
        PendingSelectionState removed = pendingStates.remove(structure);
        if (removed != null) {
            removed.clear();
            LOG.log(Level.FINE, "Cleared pending state for structure {0}", structure.getName());
        }
    }

    /**
     * Clears all pending states
     */
    public void clearAllPendingStates() {
        stateLock.writeLock().lock();
        try {
            pendingStates.values().forEach(PendingSelectionState::clear);
            pendingStates.clear();
            LOG.log(Level.INFO, "Cleared all pending selection states");
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    /**
     * Checks if a structure has pending changes
     */
    public boolean hasPendingChanges(Structure structure) {
        PendingSelectionState state = pendingStates.get(structure);
        return state != null && state.hasPendingChanges();
    }
}
