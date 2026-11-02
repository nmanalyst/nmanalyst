package cz.caver.nma.estimator;

import com.caversoft.configuration.Configuration;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.log.LogController;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * The re-fitted tunnel radius must be the SIGNED clearance to the nearest wall
 * atom, clamped at zero, and never the absolute value of it.
 *
 * <p><b>WHY THIS EXISTS.</b> {@code NMAController.compSphereVecLocal} folded the
 * sign twice. It ranked candidate wall atoms on {@code Math.abs(dist - vdw)} and
 * then recomputed the winner's radius as a vector length, which evaluates to the
 * same {@code |dist - vdw|}. {@code dist - vdw} is a signed clearance: positive
 * is free space, negative means the re-fitted sphere centre lies INSIDE a wall
 * atom's van der Waals sphere, i.e. the tunnel is shut there. Folding it had two
 * consequences, and the second is the worse one:</p>
 *
 * <ul>
 * <li>a clash was reported as a plausible small POSITIVE radius, so a closed
 * tunnel read as a narrow open one; and</li>
 * <li>because the ranking sorts ascending on the folded key and keeps only five
 * atoms, a DEEP clash sorted late and was dropped from the selection entirely,
 * letting a milder atom set the radius. The reported bottleneck was then at the
 * wrong sphere, not merely the wrong value.</li>
 * </ul>
 *
 * <p><b>THE GEOMETRY IS THE ASSERTION.</b> Every case below is built so the
 * correct answer is known by construction rather than by running the code and
 * recording what it said. Carbon's van der Waals radius is 1.700 A
 * (atomVDWRadii.xml, {@code id="6"}), the reference sphere has radius 1.6 A, and
 * every wall atom sits at a reference distance the shell test at
 * {@code NMAController:19407-19414} admits. Displacements are constructed to sum
 * to ZERO over the shell, so the re-fitted centre stays at the origin and each
 * atom's clearance is just its deformed distance minus 1.700.</p>
 *
 * <p><b>What is deliberately NOT asserted:</b> that a clash produces a negative
 * radius. It does not, by decision. A clashing sphere has no physical aperture,
 * so the reported radius is zero and the interpenetration depth is preserved
 * out-of-band in {@code getSphereSignedClearanceMap()}. A negative radius is not
 * a radius and would push the problem onto every downstream consumer.</p>
 *
 * @author pierreb
 */
public class SphereRadiusClearanceTest {

    /** atomVDWRadii.xml, {@code <vdw id="6" radius="1.700"/>}. */
    private static final float CARBON_VDW = 1.700f;

    /** Reference sphere radius. Any value in the shell window would do. */
    private static final float SPHERE_R = 1.6f;

    /**
     * Reference distance for a wall atom. The shell test admits an atom when
     * {@code |dist - SPHERE_R| <= 2.8}, so anything in [1.6, 4.4] is in.
     */
    private static final float WALL_REF = 3.3f;

    /** Reference distance for the ballast atoms; also inside the shell window. */
    private static final float BALLAST_REF = 4.0f;

    /** Float geometry through a square root; 1e-5 is four orders above the noise. */
    private static final float TOL = 1e-5f;

    /** The six wall directions. Opposed pairs, so displacements can be cancelled. */
    private static final Vector3f[] AXES = {
        new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0),
        new Vector3f(0, 1, 0), new Vector3f(0, -1, 0),
        new Vector3f(0, 0, 1), new Vector3f(0, 0, -1)};

    private static NMAController controller;
    private Structure structure;
    private Tunnel tunnel;
    private Vector4f sphere;
    private List<Atom> wall;      // six atoms, one per axis, at WALL_REF
    private List<Atom> ballast;   // three atoms on +x/+y/+z at BALLAST_REF

    /**
     * Install the controllers {@code NMAController}'s constructor looks up,
     * without booting the module system.
     *
     * <p>{@code NMAController.init()} calls {@code addStructureListener},
     * {@code registerListener} and friends on four looked-up controllers, so a
     * bare {@code Lookup.getDefault()} with nothing registered NPEs before the
     * constructor returns. Left to the ambient Lookup instead, the module system
     * boots and raises a modal dialog about modules none of this needs, which
     * would hang the suite. MockServices gives real controller instances and no
     * module system.</p>
     *
     * <p>{@code LogController} is in the list for the same reason and is not
     * optional: {@code Log} and {@code LogHandler} each resolve it through
     * {@code Lookup} and both dereference it without a null check, so the very
     * first {@code LOG_NMA.info} inside {@code init()} NPEs without it. It in
     * turn needs {@code Configuration}, because its {@code FileLog} listener
     * builds the log path from {@code CAVER_HOME_DIR} — and if that lookup
     * fails the {@code LogController} constructor throws, MockServices silently
     * drops the service, and the symptom is the same NPE one level up.</p>
     *
     * <p>{@code CAVER_HOME_DIR} is redirected to a temp directory so a test run
     * does not deposit log files in the real one.</p>
     */
    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);

        // Must happen BEFORE anything triggers the LogController lookup, which is
        // what instantiates FileLog and reads this parameter.
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-estimator-test").toString());

        // Once only. NMAController registers its chart properties on a shared
        // PropertyController in its constructor, so a second instance logs a
        // duplicate-registration warning through java.util.logging — a second,
        // separate route into the log stack. The tests share one controller and
        // clear its sphere maps before each re-fit instead.
        controller = new NMAController();
    }

    @Before
    public void buildFixture() {
        structure = new Structure();
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);

        wall = new ArrayList<>();
        for (int i = 0; i < AXES.length; i++) {
            wall.add(newCarbon(chain, "W" + i));
        }
        ballast = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            ballast.add(newCarbon(chain, "B" + i));
        }

        // One sphere at the origin. Snapshot id 0 because
        // getActiveInitialTunnelSnapshotIdByTunnel returns 0 for a tunnel that
        // was never registered with the controller.
        sphere = new Vector4f(0f, 0f, 0f, SPHERE_R);
        TunnelSnapshot ts = new TunnelSnapshot(1, 0);
        ts.addSphere(sphere);
        tunnel = new Tunnel(1);
        tunnel.setName("clearance-fixture");
        tunnel.addTunnelSnapshot(ts);
    }

    /**
     * Residue.addAtom is what assigns the id and wires the back-references, so
     * the chain must already belong to the structure. See the same note in
     * LiningResiduesFrameInvarianceTest.
     */
    private Atom newCarbon(Chain chain, String name) {
        Residue residue = new Residue();
        residue.setSequenceNumber(chain.getResidues().size() + 1);
        residue.setIdentifier("ALA");   // a wall is a polymer residue with a CA (NetworkNodes)
        residue.setChain(chain);
        chain.addResidue(residue);
        structure.addResidue(residue);

        Atom atom = new Atom();
        atom.setName("CA");   // the residue's CA; the name given is the test's own label
        atom.setElement((byte) 6);   // carbon: Chemistry supplies 1.700 A
        residue.addAtom(atom);
        return atom;
    }

    /** Reference positions: the six wall atoms on their axes, ballast on +x/+y/+z. */
    private Map<Atom, Vector3f> referencePositions() {
        Map<Atom, Vector3f> pos = new LinkedHashMap<>();
        for (int i = 0; i < AXES.length; i++) {
            pos.put(wall.get(i), scaled(AXES[i], WALL_REF));
        }
        pos.put(ballast.get(0), new Vector3f(BALLAST_REF, 0, 0));
        pos.put(ballast.get(1), new Vector3f(0, BALLAST_REF, 0));
        pos.put(ballast.get(2), new Vector3f(0, 0, BALLAST_REF));
        return pos;
    }

    /**
     * Deformed positions placing wall atom {@code i} at {@code deformed[i]} along
     * its own axis, with the three ballast atoms absorbing exactly the leftover
     * displacement so the shell's mean displacement is zero and the re-fitted
     * centre stays at the origin.
     *
     * <p>The ballast lands far from the centre by construction, so it never
     * competes for the minimum and never perturbs what is being measured.</p>
     */
    private Map<Atom, Vector3f> deformedPositions(float[] deformed) {
        Map<Atom, Vector3f> pos = new LinkedHashMap<>();
        Vector3f drift = new Vector3f();
        for (int i = 0; i < AXES.length; i++) {
            Vector3f p = scaled(AXES[i], deformed[i]);
            pos.put(wall.get(i), p);
            Vector3f d = new Vector3f(p);
            d.sub(scaled(AXES[i], WALL_REF));
            drift.add(d);
        }
        // Cancel the drift one component per ballast atom.
        pos.put(ballast.get(0), new Vector3f(BALLAST_REF - drift.x, 0, 0));
        pos.put(ballast.get(1), new Vector3f(0, BALLAST_REF - drift.y, 0));
        pos.put(ballast.get(2), new Vector3f(0, 0, BALLAST_REF - drift.z));
        return pos;
    }

    private static Vector3f scaled(Vector3f unit, float length) {
        return new Vector3f(unit.x * length, unit.y * length, unit.z * length);
    }

    private float refit(Map<Atom, Vector3f> reference, Map<Atom, Vector3f> deformed) {
        controller.clearSphereComputationMaps();
        List<Vector4f> out = controller.compSphereVecLocal(tunnel, reference, deformed, false);
        assertNotNull("estimator returned null", out);
        assertEquals("one sphere in, one sphere out", 1, out.size());
        // The fixture cancels all displacement, so the centre must not have moved.
        assertEquals("centre drifted in x", 0f, out.get(0).x, TOL);
        assertEquals("centre drifted in y", 0f, out.get(0).y, TOL);
        assertEquals("centre drifted in z", 0f, out.get(0).z, TOL);
        return out.get(0).w;
    }

    private Float recordedClearance() {
        return controller.getSphereSignedClearanceMap().get(sphere);
    }

    // ---------------------------------------------------------------- cases

    /**
     * CONTROL, must not move. Every wall atom sits at 3.300 A, so every clearance
     * is 3.300 - 1.700 = 1.600 A and nothing is anywhere near a clash. This is the
     * case the fix must leave alone: where no clearance is negative,
     * {@code |x| == x}, the ranking order is identical and the returned value is
     * bit-for-bit what it always was.
     */
    @Test
    public void anOpenSphereReportsTheClearanceToTheNearestWall() {
        float[] undeformed = {WALL_REF, WALL_REF, WALL_REF, WALL_REF, WALL_REF, WALL_REF};
        float radius = refit(referencePositions(), deformedPositions(undeformed));

        assertEquals("open sphere must report 3.300 - 1.700",
                WALL_REF - CARBON_VDW, radius, TOL);
        assertEquals("and the diagnostic must agree with it",
                WALL_REF - CARBON_VDW, recordedClearance(), TOL);
    }

    /**
     * THE CLASH. Both x atoms close symmetrically to 1.400 A of the centre, which
     * is INSIDE carbon's 1.700 A van der Waals sphere: true clearance
     * 1.400 - 1.700 = -0.300 A. The other four stay at 1.600 A of clearance.
     *
     * <p>The folded code returned +0.300 — a tunnel reported as open, and open by
     * a perfectly plausible amount. The fix must report ZERO, and must carry the
     * -0.300 in the diagnostic rather than lose it to the clamp.</p>
     */
    @Test
    public void aClashingSphereReportsZeroRadiusAndKeepsTheDepth() {
        float[] squeezed = {1.4f, 1.4f, WALL_REF, WALL_REF, WALL_REF, WALL_REF};
        float radius = refit(referencePositions(), deformedPositions(squeezed));

        assertEquals("a clash has no aperture: radius must be exactly zero",
                0f, radius, 0f);
        assertNotNull("the clash must be recorded, not silently clamped away",
                recordedClearance());
        assertEquals("the diagnostic must carry the true signed clearance",
                -0.300f, recordedClearance(), TOL);
        assertTrue("and it must be negative, not the folded magnitude",
                recordedClearance() < 0f);
    }

    /**
     * THE RANKING FAILURE, which the clash case above cannot catch.
     *
     * <p>Deformed distances 0.5, 1.8, 1.9, 2.0, 2.1, 2.2 give signed clearances
     * -1.200, +0.100, +0.200, +0.300, +0.400, +0.500. Folded, the clash keys to
     * 1.200 and sorts SEVENTH; the five smallest folded keys are the five positive
     * atoms, so the clash is dropped by {@code limit(5)} and never reaches the
     * radius at all. The folded code therefore returned +0.100: not the magnitude
     * of the clash, not even the clashing atom — a different atom entirely, and a
     * reading of "open by a tenth of an angstrom" for a tunnel closed by 1.2.</p>
     *
     * <p>Ranked signed, -1.200 sorts FIRST and is necessarily the minimum, so the
     * truncation can no longer discard the constraining atom.</p>
     */
    @Test
    public void theDeepestClashCannotBeRankedOutOfTheSelection() {
        float[] mixed = {0.5f, 1.8f, 1.9f, 2.0f, 2.1f, 2.2f};
        float radius = refit(referencePositions(), deformedPositions(mixed));

        assertEquals("the deep clash sets the answer: closed, radius zero",
                0f, radius, 0f);
        assertEquals("the diagnostic must be the DEEPEST clearance, -1.200",
                0.5f - CARBON_VDW, recordedClearance(), TOL);

        List<Atom> selected = controller.getSphereAtomMap().get(sphere);
        assertNotNull("the sphere must have an atom selection", selected);
        assertTrue("the clashing atom must be IN the five, not ranked out",
                selected.contains(wall.get(0)));
        assertFalse("and the mildest atom must have been displaced from it",
                selected.contains(wall.get(5)));
    }

    /**
     * The clamp must not be a blanket floor. A sphere that is merely tight, not
     * clashing, still reports its real radius — otherwise "zero" would stop
     * meaning "closed".
     */
    @Test
    public void aTightButOpenSphereIsNotClampedToZero() {
        float[] tight = {1.75f, 1.75f, WALL_REF, WALL_REF, WALL_REF, WALL_REF};
        float radius = refit(referencePositions(), deformedPositions(tight));

        assertEquals("1.750 - 1.700 is a real, if small, aperture",
                0.050f, radius, TOL);
        assertTrue("and it must not be recorded as a clash",
                recordedClearance() > 0f);
    }

    /**
     * The barely-open sphere, one thousandth of an angstrom from shut.
     *
     * <p>This pins the distinction the whole change rests on. The clamp is on the
     * SIGN, not on the magnitude: {@code Math.max(0f, clearance)}. There is no
     * epsilon anywhere in the estimator, so an aperture of 0.001 A survives intact
     * and is reported as 0.001, while -0.001 collapses to zero. A threshold clamp
     * would erase both, quietly destroying real small apertures along with the
     * clashes, and that would be a different and worse bug than the fold it
     * replaced.</p>
     */
    @Test
    public void aBarelyOpenSphereKeepsItsThousandthOfAnAngstrom() {
        float[] hair = {1.701f, 1.701f, WALL_REF, WALL_REF, WALL_REF, WALL_REF};
        float radius = refit(referencePositions(), deformedPositions(hair));

        assertTrue("0.001 A of aperture must NOT be clamped away: it is open",
                radius > 0f);
        assertEquals("and it must be the true value, not a floor",
                0.001f, radius, TOL);
        assertEquals("the diagnostic must agree, positive and unrounded",
                0.001f, recordedClearance(), TOL);
    }

    /**
     * THE EXACT BOUNDARY, recorded as a decision rather than left to whichever way
     * a comparison operator happens to fall.
     *
     * <p>At {@code dist == vdw} the wall atom's van der Waals surface passes
     * exactly through the re-fitted centre: clearance is 0.000, the aperture is
     * nil, and the sphere is neither open nor interpenetrating. The reported radius
     * is 0.0 — the same number a clash reports, since both mean "no aperture".</p>
     *
     * <p>The CLASSIFICATION goes the other way: the test is {@code clearance < 0},
     * so exact zero is NOT treated as a clash. It is not logged as closed and the
     * diagnostic records +0.000, not a negative. The rationale is that zero is the
     * limit of the open side — there is no interpenetration depth to report — and
     * the reported radius is identical either way, so the choice affects only the
     * diagnostic and the log, never a chart or bottleneck value.</p>
     */
    @Test
    public void exactlyTouchingReadsZeroAndIsNotClassifiedAsAClash() {
        float[] touching = {CARBON_VDW, CARBON_VDW, WALL_REF, WALL_REF, WALL_REF, WALL_REF};
        float radius = refit(referencePositions(), deformedPositions(touching));

        assertEquals("a touching wall leaves no aperture", 0f, radius, TOL);
        assertNotNull("the sphere was still re-fitted", recordedClearance());
        assertFalse("but exact zero is the open limit, not a clash",
                recordedClearance() < 0f);
        assertEquals("and the recorded clearance is zero, not a negative depth",
                0f, recordedClearance(), TOL);
    }
}
