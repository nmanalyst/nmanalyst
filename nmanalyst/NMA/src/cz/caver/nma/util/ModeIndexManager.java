/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package cz.caver.nma.util;

/**
 * Centralized index management for Normal Mode Analysis components. This class
 * ensures consistency between different indexing schemes: - Mode numbers
 * (1-based, as displayed to users) - Array indices (0-based, for internal data
 * structures) - JList indices (relative to displayed range) - SNMV column
 * indices (relative to chart display)
 *
 * @author Pierre
 */
public final class ModeIndexManager {
// Private constructor to prevent instantiation

    private ModeIndexManager() {
    }

    /**
     * Converts a mode number (1-based) to array index (0-based). Mode #1 →
     * Index 0, Mode #32 → Index 31
     */
    public static int modeNumberToArrayIndex(int modeNumber) {
        if (modeNumber < 1) {
            throw new IllegalArgumentException("Mode number must be >= 1, got: " + modeNumber);
        }
        return modeNumber - 1;
    }

    /**
     * Converts an array index (0-based) to mode number (1-based). Index 0 →
     * Mode #1, Index 31 → Mode #32
     */
    public static int arrayIndexToModeNumber(int arrayIndex) {
        if (arrayIndex < 0) {
            throw new IllegalArgumentException("Array index must be >= 0, got: " + arrayIndex);
        }
        return arrayIndex + 1;
    }

    /**
     * Converts a mode number to JList index based on the list's range. If list
     * starts at mode 7 and mode 32 is selected, returns index 25 (32-7).
     *
     * @param modeNumber The mode number to convert
     * @param listStartMode The first mode number displayed in the list
     * @return The list index for selection
     */
    public static int modeNumberToListIndex(int modeNumber, int listStartMode) {
        if (modeNumber < listStartMode) {
            throw new IllegalArgumentException(
                    String.format("Mode number %d is before list start %d", modeNumber, listStartMode));
        }
        return modeNumber - listStartMode;
    }

    /**
     * Converts a JList index to mode number based on the list's range.
     *
     * @param listIndex The index in the JList
     * @param listStartMode The first mode number displayed in the list
     * @return The actual mode number
     */
    public static int listIndexToModeNumber(int listIndex, int listStartMode) {
        if (listIndex < 0) {
            throw new IllegalArgumentException("List index must be >= 0, got: " + listIndex);
        }
        return listIndex + listStartMode;
    }

    /**
     * Converts mode numbers to JList selection indices. Handles discontinuous
     * selections properly.
     *
     * @param modeNumbers List of mode numbers to select
     * @param listStartMode The first mode displayed in the list
     * @return Array of list indices for setSelectedIndices()
     */
    public static int[] modeNumbersToListIndices(java.util.List<Integer> modeNumbers, int listStartMode) {
        return modeNumbers.stream()
                .filter(mode -> mode >= listStartMode) // Only include modes within range
                .mapToInt(mode -> modeNumberToListIndex(mode, listStartMode))
                .sorted()
                .toArray();
    }

    /**
     * Converts a mode number to SNMV column index. CRITICAL: This ensures SNMV
     * highlighting matches JList selection exactly.
     *
     * @param modeNumber The mode number to highlight
     * @param chartStartMode The first mode displayed in the chart (usually 1)
     * @return The column index in the SNMV chart
     */
    public static int modeNumberToSNMVColumnIndex(int modeNumber, int chartStartMode) {
        // SNMV typically shows all modes starting from mode 1
        // Column 0 = Mode 1, Column 31 = Mode 32
        return modeNumberToArrayIndex(modeNumber);
    }

    /**
     * Validates and adjusts a mode range to ensure consistency.
     *
     * @param lowerBound The lower bound (inclusive, 1-based)
     * @param upperBound The upper bound (inclusive, 1-based)
     * @param totalModes Total number of modes available
     * @return Adjusted range as int[2] {lower, upper}
     */
    public static int[] validateModeRange(int lowerBound, int upperBound, int totalModes) {
        int adjustedLower = Math.max(1, Math.min(lowerBound, totalModes));
        int adjustedUpper = Math.max(adjustedLower, Math.min(upperBound, totalModes));
        return new int[]{adjustedLower, adjustedUpper};
    }

    /**
     * Converts a slider value to mode number. Sliders use mode numbers directly
     * (1-based).
     */
    public static int sliderValueToModeNumber(int sliderValue) {
        return sliderValue; // Sliders should display mode numbers directly
    }

    /**
     * Converts mode number to slider value.
     */
    public static int modeNumberToSliderValue(int modeNumber) {
        return modeNumber; // Direct mapping for user clarity
    }

    /**
     * Whether a set of mode numbers is discontinuous, i.e. once sorted there is a gap
     * greater than 1 between consecutive entries (e.g. {10,12,14,16}). Fewer than two
     * entries (or {@code null}) is never discontinuous. Pure and order-independent.
     *
     * @param modeNumbers the mode numbers in any numbering scheme (e.g. NMA.getNumber())
     * @return true iff the sorted sequence has at least one gap &gt; 1
     */
    public static boolean isDiscontinuous(java.util.Collection<Integer> modeNumbers) {
        if (modeNumbers == null || modeNumbers.size() < 2) {
            return false;
        }
        java.util.List<Integer> sorted = new java.util.ArrayList<>(modeNumbers);
        java.util.Collections.sort(sorted);
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i) > sorted.get(i - 1) + 1) {
                return true;
            }
        }
        return false;
    }

    /**
     * Maps a selection expressed as mode numbers to the set of POSITIONS those modes
     * occupy in the ordered list of all available mode numbers. Preserves discontinuity
     * (no range collapsing) and ignores selected numbers absent from {@code allModeNumbers}.
     * Pure; {@code null} inputs yield an empty set.
     *
     * @param allModeNumbers ordered list of every available mode's number
     * @param selectedModeNumbers the selected mode numbers
     * @return positions {@code i} where {@code allModeNumbers.get(i)} is selected
     */
    public static java.util.Set<Integer> computeSelectedIndices(
            java.util.List<Integer> allModeNumbers, java.util.Set<Integer> selectedModeNumbers) {
        java.util.Set<Integer> indices = new java.util.HashSet<>();
        if (allModeNumbers == null || selectedModeNumbers == null) {
            return indices;
        }
        for (int i = 0; i < allModeNumbers.size(); i++) {
            if (selectedModeNumbers.contains(allModeNumbers.get(i))) {
                indices.add(i);
            }
        }
        return indices;
    }

    /**
     * The active modes after a mode-range slider move: exactly the contiguous range from the lower
     * to the upper slider value, inclusive, whatever the prior active set was (widening or
     * narrowing). The prior set is passed only to make the discard explicit; it is intentionally
     * ignored, which is the fix for the discontinuous-union growth of the old slider handler.
     *
     * @param oldActiveModeNumbers the modes active before the move (ignored: the move replaces them)
     * @param lowerValue the slider's lower value (1-based mode number)
     * @param upperValue the slider's upper value (1-based mode number)
     * @return the mode numbers lowerValue..upperValue inclusive, or an empty list if lowerValue &gt; upperValue
     */
    public static java.util.List<Integer> activeModesForSliderMove(
            java.util.Collection<Integer> oldActiveModeNumbers, int lowerValue, int upperValue) {
        java.util.List<Integer> result = new java.util.ArrayList<>();
        for (int m = lowerValue; m <= upperValue; m++) {
            result.add(m);
        }
        return result;
    }
}
