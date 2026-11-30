package cz.caver.nma.computation;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The sphere range of the SNMV ranking: two sphere numbers, the chart's row numbers (from 0), first and last included.
 * Its words and stored form, and the dialog's refusals, which name the problem and never clamp or stretch a value.
 */
public class SphereRangeTest {

    @Test
    public void aRangeKeepsItsTwoNumbersAndNamesThem() {
        SphereRange r = SphereRange.of(38, 55);
        assertEquals(38, r.getFirst());
        assertEquals(55, r.getLast());
        assertEquals(18, r.size());
        assertEquals("spheres 38 to 55", r.label());
        assertEquals("38-55", r.dumpField());
        assertEquals(Arrays.asList(38, 55), r.toStored());
        assertEquals(r, SphereRange.fromStored(Arrays.asList(38, 55)));
        assertEquals(r, SphereRange.of(38, 55));
        assertEquals(r.hashCode(), SphereRange.of(38, 55).hashCode());
        assertNotEquals(r, SphereRange.of(38, 54));
        assertNotEquals(r, SphereRange.of(39, 55));
        assertEquals("spheres 50 to 50", SphereRange.of(50, 50).label());
        assertEquals(1, SphereRange.of(50, 50).size());
    }

    @Test
    public void aRangeFitsOnlyATunnelThatHoldsItsLastSphere() {
        assertTrue(SphereRange.of(38, 55).fits(56));
        assertFalse(SphereRange.of(38, 55).fits(55));
        assertTrue(SphereRange.of(0, 0).fits(1));
        assertFalse(SphereRange.of(0, 0).fits(0));
    }

    @Test
    public void aRangeOutOfOrderOrBelowZeroIsNotMade() {
        for (int[] bad : new int[][]{{40, 38}, {-1, 5}, {-3, -1}}) {
            try {
                SphereRange.of(bad[0], bad[1]);
                fail("made a range " + bad[0] + " to " + bad[1]);
            } catch (IllegalArgumentException expected) {
                assertTrue(expected.getMessage(), expected.getMessage().contains(String.valueOf(bad[0])));
            }
        }
    }

    @Test
    public void aStoredFormThatIsNotTwoOrderedSpheresIsRefused() {
        assertNull("no stored range is the whole tunnel", SphereRange.fromStored(null));
        for (java.util.List<Integer> bad : Arrays.asList(Collections.<Integer>emptyList(), Arrays.asList(38),
                Arrays.asList(38, 55, 60), Arrays.asList(40, 38), Arrays.asList(-1, 3), Arrays.asList(null, 3))) {
            try {
                SphereRange.fromStored(bad);
                fail("read a range from " + bad);
            } catch (IllegalArgumentException expected) {
                assertTrue(expected.getMessage(), expected.getMessage().contains(String.valueOf(bad)));
            }
        }
    }

    @Test
    public void theDialogsRefusalsNameTheProblemAndNeverClamp() {
        assertNull(SphereRange.refusal("38", "55", 56));
        assertNull(SphereRange.refusal(" 38 ", "55 ", 56));
        assertNull(SphereRange.refusal("0", "55", 56));
        assertEquals(SphereRange.of(38, 55), SphereRange.parse(" 38 ", "55", 56));
        assertEquals("Sphere 56 is outside this tunnel, whose spheres are 0 to 55.", SphereRange.refusal("38", "56", 56));
        assertEquals("Sphere -1 is outside this tunnel, whose spheres are 0 to 55.", SphereRange.refusal("-1", "5", 56));
        assertEquals("Sphere 70 is outside this tunnel, whose spheres are 0 to 55.", SphereRange.refusal("70", "80", 56));
        assertEquals("From sphere 40 is after To sphere 38.", SphereRange.refusal("40", "38", 56));
        assertEquals("From sphere must be a whole number from 0 to 55.", SphereRange.refusal("", "55", 56));
        assertEquals("From sphere must be a whole number from 0 to 55.", SphereRange.refusal(null, "55", 56));
        assertEquals("To sphere must be a whole number from 0 to 55.", SphereRange.refusal("38", "5.5", 56));
        assertEquals("To sphere must be a whole number from 0 to 55.", SphereRange.refusal("38", "abc", 56));
        assertEquals("The tunnel's spheres are not known: only the whole tunnel can be ranked.",
                SphereRange.refusal("1", "2", 0));
        try {
            SphereRange.parse("38", "56", 56);
            fail("parsed a refused pair");
        } catch (IllegalArgumentException expected) {
            // parse gives a range only where refusal gives none
        }
    }
    @Test
    public void aRefusalIsFoundUnderTheExceptionsThatCarryIt() {
        SphereRangeRefusedException refused = new SphereRangeRefusedException("Suggest refused for outp: spheres 50 to 56 do not fit");
        assertEquals(refused, SphereRangeRefusedException.in(refused));
        assertEquals(refused, SphereRangeRefusedException.in(new RuntimeException(new java.util.concurrent.ExecutionException(refused))));
        assertNull(SphereRangeRefusedException.in(new RuntimeException("other")));
        assertNull(SphereRangeRefusedException.in(null));
        assertTrue(refused instanceof IllegalArgumentException);
    }
}
