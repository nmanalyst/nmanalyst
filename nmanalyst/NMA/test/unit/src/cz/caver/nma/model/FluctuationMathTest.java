package cz.caver.nma.model;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/**
 * Pins the WEBnma3 v3.6 mean-square fluctuation weighting (1/f^2) and the chart-title rule.
 * The formula case below yields 83.3333 / 16.6667 under the corrected 1/f^2 weighting; the old
 * 1/f weighting of commit 98ee53a2 would give 80 / 20, so this test fails on the old code.
 */
public class FluctuationMathTest {

    @Test
    public void perResidueFormulaMatchesWebnma36() {
        // frequencies 1 and 2; |u|^2 residue1 = {4,4}, residue2 = {1,4}; masses 1 and 2
        double r1modeA = FluctuationMath.perModeContribution(4.0, 1.0);
        double r1modeB = FluctuationMath.perModeContribution(4.0, 2.0);
        double r2modeA = FluctuationMath.perModeContribution(1.0, 1.0);
        double r2modeB = FluctuationMath.perModeContribution(4.0, 2.0);
        // per-mode contributions 4, 1, 1 and 1
        assertEquals(4.0, r1modeA, 1e-4);
        assertEquals(1.0, r1modeB, 1e-4);
        assertEquals(1.0, r2modeA, 1e-4);
        assertEquals(1.0, r2modeB, 1e-4);

        // summed 5 and 2
        double sum1 = r1modeA + r1modeB;
        double sum2 = r2modeA + r2modeB;
        assertEquals(5.0, sum1, 1e-4);
        assertEquals(2.0, sum2, 1e-4);

        // divided by mass 5 and 1
        double f1 = FluctuationMath.byMass(sum1, 1.0);
        double f2 = FluctuationMath.byMass(sum2, 2.0);
        assertEquals(5.0, f1, 1e-4);
        assertEquals(1.0, f2, 1e-4);

        // normalized to a sum of 100: 83.3333 and 16.6667
        double total = f1 + f2;
        assertEquals(83.3333, FluctuationMath.normalizedToSum100(f1, total), 1e-4);
        assertEquals(16.6667, FluctuationMath.normalizedToSum100(f2, total), 1e-4);
    }

    @Test
    public void missingMassLeavesValueUndivided() {
        assertEquals(7.0, FluctuationMath.byMass(7.0, null), 1e-9);
        assertEquals(7.0, FluctuationMath.byMass(7.0, 0.0), 1e-9);
    }

    @Test
    public void contiguousMoreThanFiveModesShowAsRange() {
        List<Integer> sevenTo106 = new ArrayList<>();
        for (int m = 7; m <= 106; m++) {
            sevenTo106.add(m);
        }
        assertEquals("7 to 106", FluctuationMath.modeRangeLabel(sevenTo106));
    }

    @Test
    public void nonContiguousMoreThanFiveModesAreListed() {
        assertEquals("11, 33, 36, 61, 63, 69",
                FluctuationMath.modeRangeLabel(Arrays.asList(11, 33, 36, 61, 63, 69)));
    }

    @Test
    public void fiveOrFewerModesAreListed() {
        assertEquals("7, 8, 9", FluctuationMath.modeRangeLabel(Arrays.asList(7, 8, 9)));
    }

    @Test
    public void singletonsThenLongRunCompress() {
        // 7, 11 and 33..106 -> two singletons and one run
        List<Integer> modes = new ArrayList<>(Arrays.asList(7, 11));
        for (int m = 33; m <= 106; m++) {
            modes.add(m);
        }
        assertEquals("7, 11, 33 to 106", FluctuationMath.modeRangeLabel(modes));
    }

    @Test
    public void twoRunsCompress() {
        // 7..11 and 33..106 -> two runs
        List<Integer> modes = new ArrayList<>();
        for (int m = 7; m <= 11; m++) {
            modes.add(m);
        }
        for (int m = 33; m <= 106; m++) {
            modes.add(m);
        }
        assertEquals("7 to 11, 33 to 106", FluctuationMath.modeRangeLabel(modes));
    }

    @Test
    public void shortRunListedLongRunCompressed() {
        // 7, 8 (a run of two, listed) and 20..30 (a run of eleven, collapsed)
        List<Integer> modes = new ArrayList<>(Arrays.asList(7, 8));
        for (int m = 20; m <= 30; m++) {
            modes.add(m);
        }
        assertEquals("7, 8, 20 to 30", FluctuationMath.modeRangeLabel(modes));
    }

    @Test
    public void moreThanEightItemsSummarise() {
        // Nine scattered singletons -> the summary form (nine printed items, above the limit of eight)
        assertEquals("9 modes between 7 and 23, not contiguous",
                FluctuationMath.modeRangeLabel(Arrays.asList(7, 9, 11, 13, 15, 17, 19, 21, 23)));
    }
}
