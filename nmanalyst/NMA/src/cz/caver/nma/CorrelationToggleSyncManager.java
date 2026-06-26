package cz.caver.nma;

import com.caversoft.structure.Structure;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import org.openide.util.actions.BooleanStateAction;

/**
 * Centralized manager to keep all correlation toggle buttons in sync throughout
 * the application
 */
public class CorrelationToggleSyncManager {

    private static final com.caversoft.log.Log LOG = new com.caversoft.log.Log(CorrelationToggleSyncManager.class);

    // Singleton pattern
    private static CorrelationToggleSyncManager instance;

    // Thread-safe list of toggle listeners
    private final List<CorrelationToggleListener> listeners = new CopyOnWriteArrayList<>();

    // Interface for toggle state change listeners
    public interface CorrelationToggleListener {

        void onCorrelationToggleStateChanged(boolean isSelected, Set<Structure> affectedStructures);
    }

    /**
     * Gets the singleton instance
     */
    public static synchronized CorrelationToggleSyncManager getInstance() {
        if (instance == null) {
            instance = new CorrelationToggleSyncManager();
        }
        return instance;
    }

    private CorrelationToggleSyncManager() {
        // Private constructor for singleton
    }

    /**
     * Register a GUI toggle button with this manager
     */
    public void registerToggleButton(JToggleButton toggleButton) {
        if (toggleButton == null) {
            return;
        }

        // Record original action listener
        java.awt.event.ActionListener[] originalListeners = toggleButton.getActionListeners();

        // Remove original listeners
        for (java.awt.event.ActionListener listener : originalListeners) {
            toggleButton.removeActionListener(listener);
        }

        // Add our custom listener that will notify others after executing the original
        toggleButton.addActionListener(e -> {
            // First execute all original listeners
            for (java.awt.event.ActionListener listener : originalListeners) {
                listener.actionPerformed(e);
            }

            // Then notify other toggle controls
            notifyToggleStateChanged(toggleButton.isSelected(), Collections.emptySet());
        });
    }

    /**
     * Register a menu bar action with this manager
     */
    public void registerMenuBarAction(BooleanStateAction action) {
        if (action == null) {
            return;
        }

        // Add listener that will be notified of toggle state changes
        addToggleListener((isSelected, affectedStructures) -> {
            // Only update if the current state differs
            if (action.getBooleanState() != isSelected) {
                action.setBooleanState(isSelected);
            }
        });
    }

    /**
     * Add a toggle state listener
     */
    public void addToggleListener(CorrelationToggleListener listener) {
        if (listener == null) {
            return;
        }
        listeners.add(listener);
    }

    /**
     * Remove a toggle state listener
     */
    public void removeToggleListener(CorrelationToggleListener listener) {
        listeners.remove(listener);
    }

    /**
     * Notify all listeners of a toggle state change
     */
    public void notifyToggleStateChanged(boolean isSelected, Set<Structure> affectedStructures) {
        SwingUtilities.invokeLater(() -> {
            for (CorrelationToggleListener listener : listeners) {
                try {
                    listener.onCorrelationToggleStateChanged(isSelected, affectedStructures);
                } catch (Exception ex) {
                    // Prevent listener exceptions from breaking the chain
                    LOG.error("Error in correlation toggle listener: " + ex.getMessage());
                }
            }
        });
    }

    /**
     * Update the state of all toggle controls based on given structures
     */
    public void updateAllTogglesState(Set<Structure> selectedStructures, NMAController nmaController) {
        if (selectedStructures == null || selectedStructures.isEmpty()) {
            notifyToggleStateChanged(false, Collections.emptySet());
            return;
        }

        // Determine proper toggle state based on selected structures
        // Only consider structures that have correlation data
        Set<Structure> computedStructures = selectedStructures.stream()
                .filter(s -> nmaController.getCorrMapByStruct(s) != null
                && !nmaController.getCorrMapByStruct(s).isEmpty())
                .collect(Collectors.toSet());

        if (computedStructures.isEmpty()) {
            notifyToggleStateChanged(false, selectedStructures);
        } else {
            // If at least one structure is "on," we show the toggle as selected
            boolean anyStructureOn = computedStructures.stream()
                    .anyMatch(s -> nmaController.getCorrelationStickBooleanStructMap()
                    .getOrDefault(s, false));
            notifyToggleStateChanged(anyStructureOn, selectedStructures);
        }
    }
}
