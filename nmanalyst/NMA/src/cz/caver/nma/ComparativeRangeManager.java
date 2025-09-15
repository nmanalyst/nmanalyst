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
import com.caversoft.structure.Structure;
import cz.caver.nma.util.ModeIndexManager;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages range calculations and synchronization for comparative mode. FIXES:
 * Problem #1 - Ensures full mode spectrum availability in comparative mode
 */
public class ComparativeRangeManager {

    private final Map<Structure, Integer> totalModesByStructure = new ConcurrentHashMap<>();
    private final Map<Structure, Map.Entry<Integer, Integer>> fullRangeCache = new ConcurrentHashMap<>();
    private boolean useFullRangeInComparative = true;

    /**
     * Records the total number of modes for a structure. Should be called after
     * mode computation completes.
     */
    public void setTotalModes(Structure structure, int totalModes) {
        totalModesByStructure.put(structure, totalModes);
        // Cache the full range
        fullRangeCache.put(structure,
                new AbstractMap.SimpleEntry<>(1, totalModes));
    }

    /**
     * Gets the total number of modes for a structure.
     */
    public int getTotalModes(Structure structure) {
        return totalModesByStructure.getOrDefault(structure, 0);
    }

    /**
     * Gets the effective range for a structure based on the current mode. In
     * comparative mode, returns the full range. In single mode, returns the
     * current selection range.
     *
     * @param structure The structure to get range for
     * @param isComparative Whether comparative mode is active
     * @param currentRange The current selected range (may be null)
     * @return The effective range to use
     */
    public Map.Entry<Integer, Integer> getEffectiveRange(Structure structure,
            boolean isComparative,
            Map.Entry<Integer, Integer> currentRange) {

        if (isComparative && useFullRangeInComparative) {
            // Return full range for comparative mode
            Map.Entry<Integer, Integer> fullRange = fullRangeCache.get(structure);
            if (fullRange != null) {
                return fullRange;
            }
            // Fallback: compute full range
            int total = getTotalModes(structure);
            if (total > 0) {
                return new AbstractMap.SimpleEntry<>(1, total);
            }
        }

        // Use current range for single mode or if full range not available
        if (currentRange != null) {
            return currentRange;
        }

        // Default range
        return new AbstractMap.SimpleEntry<>(1, 100);
    }

    /**
     * Finds the common range across multiple structures for comparative mode.
     * Uses the minimum of maximum modes to ensure all structures can display.
     */
    public Map.Entry<Integer, Integer> getCommonRange(Collection<Structure> structures) {
        if (structures.isEmpty()) {
            return new AbstractMap.SimpleEntry<>(1, 100);
        }

        int minTotalModes = Integer.MAX_VALUE;

        for (Structure struct : structures) {
            int total = getTotalModes(struct);
            if (total > 0 && total < minTotalModes) {
                minTotalModes = total;
            }
        }

        if (minTotalModes == Integer.MAX_VALUE) {
            return new AbstractMap.SimpleEntry<>(1, 100);
        }

        return new AbstractMap.SimpleEntry<>(1, minTotalModes);
    }

    /**
     * Synchronizes range across all structures in comparative mode. Applies the
     * same range selection to all structures.
     */
    public void synchronizeRangeAcrossStructures(Collection<Structure> structures,
            int lower, int upper,
            NMAController controller) {

        for (Structure struct : structures) {
            // Validate range for each structure
            int total = getTotalModes(struct);
            int[] validRange = ModeIndexManager.validateModeRange(lower, upper, total);

            // Apply range to structure
            controller.setModeRangeSliderComparativeFluctsValue(struct,
                    validRange[0], validRange[1]);
        }
    }
}
