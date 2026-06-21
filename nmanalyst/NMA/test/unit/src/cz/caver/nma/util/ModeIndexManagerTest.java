package cz.caver.nma.util;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * Pins the pure index/number helpers that back the discontinuous-selection fixes:
 * <ul>
 *   <li>{@link ModeIndexManager#isDiscontinuous} — the predicate the open-time guard uses
 *       to avoid flattening a custom working group to its slider span.</li>
 *   <li>{@link ModeIndexManager#computeSelectedIndices} — the index memo computation that
 *       must run on workspace load even when the NMA TopComponent is closed.</li>
 * </ul>
 * Mode numbers here are whatever {@code NMA.getNumber()} yields; the helpers are agnostic.
 */
public class ModeIndexManagerTest {

    // ---- isDiscontinuous (backs the open-time guard) ----

    @Test
    public void discontinuousSetIsDetected() {
        assertTrue(ModeIndexManager.isDiscontinuous(Arrays.asList(10, 12, 14, 16)));
    }

    @Test
    public void contiguousSetIsNotDiscontinuous() {
        assertFalse(ModeIndexManager.isDiscontinuous(Arrays.asList(10, 11, 12, 13, 14, 15, 16)));
        assertFalse(ModeIndexManager.isDiscontinuous(Arrays.asList(7, 8, 9)));
    }

    @Test
    public void orderDoesNotMatter() {
        assertTrue(ModeIndexManager.isDiscontinuous(Arrays.asList(16, 10, 14, 12)));
        assertTrue(ModeIndexManager.isDiscontinuous(Arrays.asList(7, 33)));
        // also works on an (unordered) Set, not just a List
        assertTrue(ModeIndexManager.isDiscontinuous(new HashSet<>(Arrays.asList(9, 11, 13, 15))));
    }

    @Test
    public void fewerThanTwoOrNullIsNotDiscontinuous() {
        assertFalse(ModeIndexManager.isDiscontinuous(Collections.singletonList(16)));
        assertFalse(ModeIndexManager.isDiscontinuous(Collections.<Integer>emptyList()));
        assertFalse(ModeIndexManager.isDiscontinuous(null));
    }

    // ---- computeSelectedIndices (backs the load-time index memo) ----

    @Test
    public void returnsPositionsNotModeNumbers() {
        // all modes [6,7,8,9,10] -> the values 7 and 9 sit at positions 1 and 3
        Set<Integer> result = ModeIndexManager.computeSelectedIndices(
                Arrays.asList(6, 7, 8, 9, 10), new HashSet<>(Arrays.asList(7, 9)));
        assertEquals(new HashSet<>(Arrays.asList(1, 3)), result);
    }

    @Test
    public void selectedValuesAbsentFromAllAreIgnored() {
        Set<Integer> result = ModeIndexManager.computeSelectedIndices(
                Arrays.asList(6, 7, 8), new HashSet<>(Arrays.asList(7, 99)));
        assertEquals(new HashSet<>(Collections.singletonList(1)), result);
    }

    @Test
    public void discontinuousSelectionOverFullListMapsToSameIndices() {
        // when all modes are the full ordered list (position == number), indices == numbers
        java.util.List<Integer> allList = new java.util.ArrayList<>();
        for (int i = 0; i <= 16; i++) {
            allList.add(i);
        }
        Set<Integer> result = ModeIndexManager.computeSelectedIndices(
                allList, new HashSet<>(Arrays.asList(9, 11, 13, 15)));
        assertEquals(new HashSet<>(Arrays.asList(9, 11, 13, 15)), result);
    }

    @Test
    public void emptyOrNullInputsYieldEmptySet() {
        assertTrue(ModeIndexManager.computeSelectedIndices(
                Collections.<Integer>emptyList(), new HashSet<Integer>()).isEmpty());
        assertTrue(ModeIndexManager.computeSelectedIndices(
                null, new HashSet<>(Arrays.asList(1, 2))).isEmpty());
        assertTrue(ModeIndexManager.computeSelectedIndices(
                Arrays.asList(1, 2, 3), null).isEmpty());
    }
}
