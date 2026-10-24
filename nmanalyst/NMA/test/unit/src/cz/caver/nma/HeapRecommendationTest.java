package cz.caver.nma;

import cz.caver.gui.utilities.HeapDialog;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The maximum heap the Maximum Heap Size dialog recommends: half the total memory, rounded down to a multiple of
 * 256 MB, never below the shipped 4096 MB and never above 31744 MB (a heap of 32 GB or more loses compressed object
 * pointers).
 *
 * <p>No dialog: the rule is a static function of the total memory in bytes.</p>
 *
 * @author pierreb
 */
public class HeapRecommendationTest {

    private static final long MB = 1L << 20;
    private static final long GB = 1L << 30;

    private static long recommendedMB(long total) {
        return HeapDialog.recommended(total) / MB;
    }

    /** 8, 16, 32 and 64 GB, a machine of 16,328 MB and one of 36,864 MB, as Options, General shows them. */
    @Test
    public void halfTheTotalMemory() {
        assertEquals(4096, recommendedMB(8 * GB));
        assertEquals(8192, recommendedMB(16 * GB));
        assertEquals(7936, recommendedMB(17121476608L));
        assertEquals(16384, recommendedMB(32 * GB));
        assertEquals(18432, recommendedMB(36 * GB));
        assertEquals(31744, recommendedMB(64 * GB));
    }

    /** Where half would be less than the shipped 4096 MB, the recommendation is 4096 MB. */
    @Test
    public void neverBelowTheShippedMaximum() {
        assertEquals(4096, recommendedMB(0));
        assertEquals(4096, recommendedMB(2 * GB));
        assertEquals(4096, recommendedMB(4 * GB));
        assertEquals(4096, recommendedMB(6 * GB));
        assertEquals(4096, recommendedMB(8 * GB + 255 * MB));
        assertEquals(4352, recommendedMB(8 * GB + 512 * MB));
    }

    /** From 62 GB on, the recommendation stays at 31744 MB. */
    @Test
    public void neverAbove31744Megabytes() {
        assertEquals(31744, recommendedMB(62 * GB));
        assertEquals(31744, recommendedMB(62 * GB + 512 * MB));
        assertEquals(31744, recommendedMB(128 * GB));
        assertEquals(31744, recommendedMB(Long.MAX_VALUE));
    }

    /** Every recommendation is a whole number of 256 MB steps within the limits, and at most half the total above 8 GB. */
    @Test
    public void wholeStepsWithinTheLimits() {
        for (long total = 0; total <= 80 * GB; total += 37 * MB) {
            long recommended = HeapDialog.recommended(total);
            assertEquals("total " + total, 0, recommended % (256 * MB));
            assertTrue("total " + total, recommended >= 4096 * MB && recommended <= 31744 * MB);
            assertTrue("total " + total, recommended == 4096 * MB || recommended <= total / 2);
        }
    }
}
