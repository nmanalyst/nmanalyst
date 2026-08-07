package cz.caver.nma.util;

import static org.junit.Assert.assertEquals;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.vecmath.Vector4f;
import org.junit.Test;

/**
 * Unit test for {@link SphereMatchingUtility#findSphereIndex}, the resolution the
 * eager SPHERE_ID cache is meant to agree with.
 *
 * <p>Run with a NULL tunnel throughout. That is not a convenience: a null tunnel
 * skips the last-resort branch, which is only entered for a dynamic structure and
 * which assigns indices from a {@code ThreadLocal} counter by call order rather
 * than by identity. That branch is deliberately LEFT ALONE by the caching work and
 * is deliberately NOT exercised here — it is stateful and thread-dependent, and a
 * test that depended on it would be testing call ordering, not matching.</p>
 *
 * <p>With a null tunnel the method is pure: exact-match scan, then a
 * tolerance-bounded nearest search.</p>
 *
 * @author pierreb
 */
public class SphereMatchingUtilityIndexTest {

    /** A small tunnel-like run of spheres, well separated relative to the tolerance. */
    private static List<Vector4f> sphereRun() {
        return new ArrayList<>(Arrays.asList(
                new Vector4f(50.137f, 20.023f, 71.007f, 3.130f),
                new Vector4f(51.200f, 20.500f, 71.400f, 2.980f),
                new Vector4f(52.310f, 21.040f, 71.900f, 3.220f),
                new Vector4f(53.480f, 21.610f, 72.330f, 2.870f),
                new Vector4f(54.660f, 22.180f, 72.800f, 3.410f)));
    }

    /**
     * THE EQUIVALENCE THE CACHE RELIES ON. For every position in the list, asking
     * for the element AT that position resolves back to that position. This is what
     * makes recording the construction loop index equivalent to resolving it, in
     * the ordinary case.
     */
    @Test
    public void resolvesEveryElementToItsOwnIndex() {
        List<Vector4f> spheres = sphereRun();
        for (int i = 0; i < spheres.size(); i++) {
            assertEquals("sphere at index " + i + " must resolve to " + i,
                    i, SphereMatchingUtility.findSphereIndex(null, spheres.get(i), spheres));
        }
    }

    /**
     * A DOCUMENTED DIVERGENCE, not a bug report. {@code javax.vecmath.Tuple4f}
     * implements equals component-wise, and findSphereIndex tries
     * {@code sphereList.indexOf(target)} first, so a duplicated sphere resolves to
     * the FIRST occurrence — never the second.
     * <p>
     * This is exactly where an eagerly recorded construction index and the resolved
     * index disagree: an item built at index 3 would resolve to 1. The tunnel-id
     * guard does not help here, since both are the same tunnel. Asserting it means
     * the divergence is written down and will be noticed if it ever starts to
     * matter, rather than discovered as a mystery.
     */
    @Test
    public void duplicateSphereResolvesToTheFirstOccurrence() {
        List<Vector4f> spheres = sphereRun();
        Vector4f duplicate = new Vector4f(spheres.get(1));
        spheres.set(3, duplicate);

        assertEquals("indexOf semantics: the first equal element wins",
                1, SphereMatchingUtility.findSphereIndex(null, duplicate, spheres));
        assertEquals("and the element now AT index 3 resolves to 1, not 3",
                1, SphereMatchingUtility.findSphereIndex(null, spheres.get(3), spheres));
    }

    /** A sphere from elsewhere resolves to nothing rather than to a nearby index. */
    @Test
    public void unrelatedSphereDoesNotResolve() {
        assertEquals(-1, SphereMatchingUtility.findSphereIndex(
                null, new Vector4f(999f, 999f, 999f, 1f), sphereRun()));
    }

    /** Degenerate inputs resolve to -1 rather than throwing. */
    @Test
    public void nullAndEmptyInputsResolveToMinusOne() {
        assertEquals(-1, SphereMatchingUtility.findSphereIndex(null, null, sphereRun()));
        assertEquals(-1, SphereMatchingUtility.findSphereIndex(
                null, sphereRun().get(0), new ArrayList<>()));
        assertEquals(-1, SphereMatchingUtility.findSphereIndex(
                null, sphereRun().get(0), null));
    }
}
