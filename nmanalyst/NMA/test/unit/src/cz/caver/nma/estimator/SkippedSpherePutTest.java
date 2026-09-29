package cz.caver.nma.estimator;

import com.caversoft.structure.primary.Atom;
import cz.caver.nma.NMAController;
import cz.caver.nma.SphereOverlapPair;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * A sphere whose {@code sphereAtomMap.put} is skipped must read like a sphere the map has never seen.
 *
 * <p><b>WHY THIS EXISTS.</b> {@code compSphereVecLocal} skips the put for a sphere whose candidate shell is empty
 * ({@code atomList.isEmpty()}, the "No atoms found within detection radius" DEBUG line) and returns the original
 * sphere for it. The overlap readers ({@code calculateSphereOverlapCleanPair} for the SNMV, the CNMV twin, the
 * Suggest context build) then read whatever entry an EARLIER call left under that key. In the first call there is
 * none and the read gives {@code SphereOverlapPair.ZERO}; in a later call the stale list of an earlier mode, of a
 * Suggest shell fill or of another computation is used with THIS call's displacements and yields a number that
 * belongs to no selection. The CNMV loop already avoids this by clearing the map before every combination
 * (commit 476a03c3a); the SNMV does not.</p>
 *
 * <p><b>THE ASSERTION.</b> After a call that skips a sphere's put, that sphere has no entry, and the real SNMV
 * overlap read gives exactly what a controller that never saw the sphere gives. The controls prove that a put
 * which is NOT skipped is left alone, and that {@code recordSphereMaps = false} still touches nothing.</p>
 *
 * <p>Runs the real {@code compSphereVecLocal} and the real private overlap dispatcher on a synthetic tunnel.</p>
 */
public class SkippedSpherePutTest {

    private static NMAController controller;

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws Exception {
        controller = SphereMapsFixture.installController();
    }

    /** Index of the sphere whose shell is emptied in the second call. */
    private static final int TARGET = 20;

    private SphereMapsFixture fixture() throws Exception {
        return new SphereMapsFixture(20260929L, 0.05, 2);
    }

    /** Call 1 (mode 0, whole reference): every sphere gets its five-nearest selection. */
    private void firstCall(SphereMapsFixture f) {
        controller.clearSphereComputationMaps();
        List<Vector4f> out = controller.compSphereVecLocal(f.tunnel, f.reference, f.modes.get(0), false);
        assertEquals("one sphere out per sphere in", SphereMapsFixture.SPHERES, out.size());
        for (Vector4f sphere : f.spheres) {
            assertTrue("precondition: the first call must put every sphere", controller.getSphereAtomMap().containsKey(sphere));
        }
    }

    /**
     * Call 2 (mode 1) with the target's shell emptied. Asserts the precondition that the skip branch really ran,
     * so the test cannot pass by never reaching it.
     */
    private List<Vector4f> secondCallSkippingTarget(SphereMapsFixture f) {
        Vector4f target = f.spheres.get(TARGET);
        List<Vector4f> out = controller.compSphereVecLocal(f.tunnel, f.referenceWithoutShellOf(target), f.modes.get(1), false);
        assertTrue("precondition: the target sphere must take the 'preserve the original sphere' branch (empty shell), "
                + "otherwise nothing here tests a skipped put",
                SphereMapsFixture.returnedUnchanged(out.get(TARGET), target));
        return out;
    }

    /**
     * The state the readers see. Before the fix the map keeps the list call 1 stored for the target, so the target
     * looks as if this call had selected it.
     */
    @Test
    public void aSkippedPutLeavesTheSphereWithNoEntry() throws Exception {
        SphereMapsFixture f = fixture();
        firstCall(f);
        List<Atom> afterFirst = controller.getSphereAtomMap().get(f.spheres.get(TARGET));
        assertNotNull(afterFirst);

        secondCallSkippingTarget(f);

        Map<Vector4f, List<Atom>> map = controller.getSphereAtomMap();
        assertFalse("the skipped sphere must have NO entry, the state a first call finds; "
                + "found the stale list of the earlier call: " + map.get(f.spheres.get(TARGET)),
                map.containsKey(f.spheres.get(TARGET)));
    }

    /**
     * The value the reader returns. Sequence X runs call 1 then call 2; sequence Y runs call 2 alone, the first
     * mode's case. The target's SNMV overlap pair must be bit-identical in the two, and it is
     * {@code SphereOverlapPair.ZERO} (0, 0, computed).
     */
    @Test
    public void aSkippedPutReadsLikeTheFirstModeReads() throws Exception {
        SphereMapsFixture f = fixture();
        Vector4f target = f.spheres.get(TARGET);
        Map<Atom, Vector3f> deformed = f.modes.get(1);

        firstCall(f);
        secondCallSkippingTarget(f);
        SphereOverlapPair afterTwoCalls = f.snmvOverlap(controller, target, deformed);

        controller.clearSphereComputationMaps();
        secondCallSkippingTarget(f);
        SphereOverlapPair firstModeCase = f.snmvOverlap(controller, target, deformed);

        assertEquals("first mode's case is ZERO (deformation)", 0.0, firstModeCase.getDeformation(), 0.0);
        assertEquals("first mode's case is ZERO (total)", 0.0, firstModeCase.getTotal(), 0.0);
        assertTrue("first mode's case counts as computed", firstModeCase.hasTotal());
        assertEquals("deformation after an earlier call must equal the first mode's case, not a stale-list value",
                Double.doubleToLongBits(firstModeCase.getDeformation()), Double.doubleToLongBits(afterTwoCalls.getDeformation()));
        assertEquals("total after an earlier call must equal the first mode's case, not a stale-list value",
                Double.doubleToLongBits(firstModeCase.getTotal()), Double.doubleToLongBits(afterTwoCalls.getTotal()));
        assertEquals(firstModeCase.hasTotal(), afterTwoCalls.hasTotal());
    }

    /**
     * CONTROL, must not move. Every sphere whose put is NOT skipped holds exactly what the second call put, with
     * or without an earlier call, and its overlap read is bit-identical. This is the "changes no value when no put
     * is skipped" claim on the real code: a sphere that is not skipped never reaches the new statement.
     */
    @Test
    public void aPutThatIsNotSkippedIsLeftAlone() throws Exception {
        SphereMapsFixture f = fixture();
        Map<Atom, Vector3f> deformed = f.modes.get(1);

        firstCall(f);
        List<Vector4f> out = secondCallSkippingTarget(f);
        List<List<Atom>> afterTwoCalls = new ArrayList<>();
        List<SphereOverlapPair> pairsAfterTwoCalls = new ArrayList<>();
        for (Vector4f sphere : f.spheres) {
            List<Atom> l = controller.getSphereAtomMap().get(sphere);
            afterTwoCalls.add(l == null ? null : new ArrayList<>(l));
            pairsAfterTwoCalls.add(f.snmvOverlap(controller, sphere, deformed));
        }

        controller.clearSphereComputationMaps();
        secondCallSkippingTarget(f);

        int compared = 0;
        for (int s = 0; s < SphereMapsFixture.SPHERES; s++) {
            if (SphereMapsFixture.returnedUnchanged(out.get(s), f.spheres.get(s))) {
                continue;   // a skipped sphere: covered by the tests above
            }
            Vector4f sphere = f.spheres.get(s);
            assertEquals("sphere " + s + ": entry must be what the call itself put",
                    controller.getSphereAtomMap().get(sphere), afterTwoCalls.get(s));
            SphereOverlapPair alone = f.snmvOverlap(controller, sphere, deformed);
            assertEquals("sphere " + s + ": deformation bits", Double.doubleToLongBits(alone.getDeformation()),
                    Double.doubleToLongBits(pairsAfterTwoCalls.get(s).getDeformation()));
            assertEquals("sphere " + s + ": total bits", Double.doubleToLongBits(alone.getTotal()),
                    Double.doubleToLongBits(pairsAfterTwoCalls.get(s).getTotal()));
            compared++;
        }
        assertTrue("the control must compare the non-skipped spheres, compared " + compared, compared >= SphereMapsFixture.SPHERES - 5);
    }

    /**
     * CONTROL, must not move. With {@code recordSphereMaps = false} (the all-atom gate estimator's overload) the
     * method writes nothing to the shared maps, and a skipped sphere must not remove anything either.
     */
    @Test
    public void withRecordSphereMapsOffTheSharedMapIsNeverTouched() throws Exception {
        SphereMapsFixture f = fixture();
        firstCall(f);
        List<Atom> before = new ArrayList<>(controller.getSphereAtomMap().get(f.spheres.get(TARGET)));
        int sizeBefore = controller.getSphereAtomMap().size();

        List<Vector4f> out = controller.compSphereVecLocal(f.tunnel,
                f.referenceWithoutShellOf(f.spheres.get(TARGET)), f.modes.get(1), false, false);
        assertTrue("precondition: the target takes the skip branch",
                SphereMapsFixture.returnedUnchanged(out.get(TARGET), f.spheres.get(TARGET)));

        assertEquals("no entry may be added or removed", sizeBefore, controller.getSphereAtomMap().size());
        assertEquals("the target's entry must be exactly what call 1 stored", before,
                controller.getSphereAtomMap().get(f.spheres.get(TARGET)));
    }
}
