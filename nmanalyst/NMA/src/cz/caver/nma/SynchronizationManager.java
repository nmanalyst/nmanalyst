/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma;

/**
 *
 * @author Pierre
 */
import java.util.logging.Logger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;

/**
 * Manages synchronization between NMA UI components to prevent circular updates
 * and ensure consistent state propagation.
 */
public class SynchronizationManager {

    private static final Logger LOG = Logger.getLogger(SynchronizationManager.class.getName());

    // [UpdateSource enum remains the same as before]
    public enum UpdateSource {
        MAIN_SLIDER("MainSlider"),
        FLUCTUATION_SLIDER("FluctuationSlider"),
        NMA_LIST_SEL("NmaListSel"),
        TEST_LIST_SEL("TestListSel"),
        COMPARATIVE_TOGGLE("ComparativeToggle"),
        STRUCTURE_CHANGE("StructureChange"),
        EXTERNAL_API("ExternalAPI"),
        WORKSPACE_LOAD("WorkspaceLoad");

        private final String name;

        UpdateSource(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private UpdateSource currentUpdateSource = null;
    private final AtomicBoolean isUpdating = new AtomicBoolean(false);
    private final ReentrantLock updateLock = new ReentrantLock();
    private boolean debugMode = true;

    public boolean beginUpdate(UpdateSource source) {
        if (updateLock.tryLock()) {
            try {
                if (isUpdating.compareAndSet(false, true)) {
                    currentUpdateSource = source;
                    if (debugMode) {
                        LOG.log(Level.FINE, "Update started from source: {0}", source);
                    }
                    return true;
                }
            } finally {
                updateLock.unlock();
            }
        }

        LOG.log(Level.WARNING, "Update blocked - another update in progress from: {0}", currentUpdateSource);
        return false;
    }

    // [Rest of methods remain the same, just update LOG calls to use Level.FINE/WARNING/SEVERE]
    public void endUpdate() {
        updateLock.lock();
        try {
            UpdateSource previousSource = currentUpdateSource;
            currentUpdateSource = null;
            isUpdating.set(false);

            if (debugMode && previousSource != null) {
                LOG.log(Level.FINE, "Update completed from source: {0}", previousSource);
            }
        } finally {
            updateLock.unlock();
        }
    }

    public boolean shouldPropagate(UpdateSource target) {
        updateLock.lock();
        try {
            boolean should = !isUpdating.get()
                    || (currentUpdateSource != target && currentUpdateSource != null);

            if (debugMode && !should) {
                LOG.log(Level.FINE, "Blocking circular update: {0} -> {1}",
                        new Object[]{currentUpdateSource, target});
            }

            return should;
        } finally {
            updateLock.unlock();
        }
    }

    public void executeUpdate(UpdateSource source, Runnable updateOperation) {
        if (beginUpdate(source)) {
            try {
                updateOperation.run();
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Error during update from source: " + source, e);
            } finally {
                endUpdate();
            }
        }
    }

    public UpdateSource getCurrentUpdateSource() {
        return currentUpdateSource;
    }

    public boolean isUpdating() {
        return isUpdating.get();
    }

    public void setDebugMode(boolean debug) {
        this.debugMode = debug;
    }
}
