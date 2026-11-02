package cz.caver.nma.estimator;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * An atom that moves INTO a tunnel sphere must constrain its radius, even if it
 * started far enough away to be outside the candidate shell.
 *
 * <p><b>WHY THIS EXISTS.</b> {@code compSphereVecLocal} chose the candidate wall
 * atoms once, on the REFERENCE geometry, with a 2.8 A tolerance around each
 * reference sphere, and never re-derived that set at the deformed frame. An atom
 * starting outside the window was therefore never reconsidered, no matter how far
 * it moved inward. Since a minimum over a subset is greater than or equal to the
 * minimum over the whole set, the error was ONE-SIGNED: the reported radius could
 * only ever be too LARGE, so a tunnel that had closed read as narrow-but-open.</p>
 *
 * <p>Measured on 4TPO before the fix, at trajectory amplitude 25: 30 of 56 spheres
 * were over-estimated, the worst by 2.70 A, and the gate sphere itself on 11 of 17
 * frames — on two of them reported at +0.5031 A when the true nearest wall was at
 * -0.0859 A, i.e. reported open while actually shut. It fired on BOTH sweep
 * branches, so it was never a closing-branch-only concern.</p>
 *
 * <p><b>WHAT THE FIX DOES, and what it deliberately leaves alone.</b> The candidate
 * shell still selects the atoms whose mean displacement moves the sphere CENTRE, so
 * {@code newCenter} is bit-for-bit unchanged and there is no circularity to resolve
 * (the shell would otherwise determine the centre that determines the shell). Only
 * the RADIUS minimum is widened, from the frozen shell to every atom with a valid
 * displacement. That is what a maximal inscribed radius means: the minimum over all
 * wall atoms, not over a subset chosen on different coordinates.</p>
 *
 * <p>Composes with the clash fix rather than duplicating it: this test finds the
 * constraining atom, and when that atom lies inside the centre the existing
 * zero-clamp reports it — see {@link #anAtomThatMovesRightThroughTheCentreReadsZero}
 * and {@link SphereRadiusClearanceTest}.</p>
 *
 * @author pierreb
 */
public class SphereShellReDerivationTest {

    /** atomVDWRadii.xml, {@code <vdw id="6" radius="1.700"/>}. */
    private static final float CARBON_VDW = 1.700f;

    private static final float SPHERE_R = 1.6f;

    /**
     * Reference distance that IS inside the candidate shell: the test at
     * {@code NMAController:19439-19446} admits an atom when
     * {@code |dist - 1.6| <= 2.8}, i.e. anywhere in [1.6, 4.4].
     */
    private static final float INSIDE_SHELL = 3.3f;

    /**
     * Reference distance safely OUTSIDE it. {@code |6.0 - 1.6| = 4.4 > 2.8}, so the
     * frozen shell never contains this atom however far it later moves inward.
     */
    private static final float OUTSIDE_SHELL = 6.0f;

    private static final float TOL = 1e-5f;

    /** Six wall directions; opposed pairs so displacements cancel exactly. */
    private static final Vector3f[] AXES = {
        new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0),
        new Vector3f(0, 1, 0), new Vector3f(0, -1, 0),
        new Vector3f(0, 0, 1), new Vector3f(0, 0, -1)};

    private static NMAController controller;
    private Structure structure;
    private Tunnel tunnel;
    private Vector4f sphere;
    private List<Atom> wall;      // six, inside the shell, stationary
    private Atom escaper;         // one, outside the shell, moves inward

    @BeforeClass
    public static void installControllersWithoutBootingTheModuleSystem() throws IOException {
        MockServices.setServices(
                Configuration.class,
                LogController.class,
                StructureController.class,
                DynamicsController.class,
                TunnelController.class,
                WorkspaceControllerImpl.class);
        Configuration configuration = Lookup.getDefault().lookup(Configuration.class);
        assertNotNull("Configuration service did not install", configuration);
        configuration.setParameter(Configuration.PARAM_CAVER_HOME_DIR,
                Files.createTempDirectory("nma-shell-test").toString());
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
        escaper = newCarbon(chain, "ESC");

        sphere = new Vector4f(0f, 0f, 0f, SPHERE_R);
        TunnelSnapshot ts = new TunnelSnapshot(1, 0);
        ts.addSphere(sphere);
        tunnel = new Tunnel(1);
        tunnel.setName("shell-rederivation-fixture");
        tunnel.addTunnelSnapshot(ts);
    }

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

    /**
     * Reference geometry: six wall atoms on the axes at the in-shell distance, and
     * the escaper far out on +x, beyond the shell window.
     */
    private Map<Atom, Vector3f> referencePositions() {
        Map<Atom, Vector3f> pos = new LinkedHashMap<>();
        for (int i = 0; i < AXES.length; i++) {
            pos.put(wall.get(i), scaled(AXES[i], INSIDE_SHELL));
        }
        pos.put(escaper, new Vector3f(OUTSIDE_SHELL, 0f, 0f));
        return pos;
    }

    /**
     * Deformed geometry: the six wall atoms do not move — so the shell's mean
     * displacement is exactly zero and the re-fitted centre provably stays at the
     * origin — while the escaper moves along +x to {@code escaperDistance}.
     *
     * <p>The escaper is outside the shell, so it never entered the mean either way.
     * That is what makes this fixture clean: the ONLY thing that changes between the
     * frozen-shell answer and the correct one is whether this atom is allowed to
     * constrain the radius.</p>
     */
    private Map<Atom, Vector3f> deformedPositions(float escaperDistance) {
        Map<Atom, Vector3f> pos = new LinkedHashMap<>();
        for (int i = 0; i < AXES.length; i++) {
            pos.put(wall.get(i), scaled(AXES[i], INSIDE_SHELL));
        }
        pos.put(escaper, new Vector3f(escaperDistance, 0f, 0f));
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
        assertEquals("centre drifted in x", 0f, out.get(0).x, TOL);
        assertEquals("centre drifted in y", 0f, out.get(0).y, TOL);
        assertEquals("centre drifted in z", 0f, out.get(0).z, TOL);
        return out.get(0).w;
    }

    /** The stationary wall alone gives 3.300 - 1.700. */
    private static float wallOnlyRadius() {
        return INSIDE_SHELL - CARBON_VDW;
    }

    // ---------------------------------------------------------------- cases

    /**
     * CONTROL, must not move. The escaper stays where it started, far outside the
     * sphere, so the stationary wall is genuinely the nearest thing and the frozen
     * shell was never wrong here. This is the case that proves the fix is surgical:
     * where the reference shell already contained the constraining atom, the value
     * is unchanged.
     */
    @Test
    public void whereTheReferenceShellWasAlreadyCorrectTheRadiusIsUnchanged() {
        float radius = refit(referencePositions(), deformedPositions(OUTSIDE_SHELL));
        assertEquals("an undisturbed frame must still report the wall clearance",
                wallOnlyRadius(), radius, TOL);
    }

    /**
     * THE ESCAPE. The escaper moves from 6.000 A — outside the 2.8 A shell window —
     * to 1.900 A of the centre, a true clearance of 1.900 - 1.700 = 0.200 A. It is
     * now by far the nearest wall atom.
     *
     * <p>The frozen shell cannot see it and answers 1.600 from the stationary ring:
     * an aperture eight times too wide. The corrected estimator must answer
     * 0.200.</p>
     */
    @Test
    public void anAtomThatMovesInFromOutsideTheShellConstrainsTheRadius() {
        float radius = refit(referencePositions(), deformedPositions(1.9f));

        assertEquals("the inward-moving atom must set the radius: 1.900 - 1.700",
                0.200f, radius, TOL);
        assertTrue("the frozen-shell answer (the stationary ring at 1.600) must not survive",
                radius < wallOnlyRadius() - 0.5f);
    }

    /**
     * COMPOSITION WITH THE CLASH FIX. Same escape, but the atom travels far enough
     * that its van der Waals surface passes the centre: 1.400 A away, true clearance
     * 1.400 - 1.700 = -0.300 A.
     *
     * <p>Two defects have to be handled in sequence for this to come out right. The
     * shell re-derivation has to FIND the atom at all, and then the zero-clamp has to
     * report the negative clearance as a closed sphere rather than reflecting it into
     * a plausible +0.300. Before either fix this frame read 1.600 — wide open.</p>
     */
    @Test
    public void anAtomThatMovesRightThroughTheCentreReadsZero() {
        float radius = refit(referencePositions(), deformedPositions(1.4f));

        assertEquals("found by the re-derived shell, then clamped by the clash fix",
                0f, radius, 0f);
        Float clearance = controller.getSphereSignedClearanceMap().get(sphere);
        assertNotNull("the clash must be recorded in the diagnostic", clearance);
        assertEquals("and the diagnostic must carry the true signed depth",
                -0.300f, clearance, TOL);
    }

    /**
     * The correction is one-signed, which is the property that makes the pre-fix
     * exports biased rather than merely noisy. Sweeping the escaper inward, the
     * reported radius must be monotonically non-increasing and never exceed the
     * frozen-shell answer.
     */
    @Test
    public void theCorrectionOnlyEverReducesTheReportedRadius() {
        float previous = Float.MAX_VALUE;
        for (float d : new float[]{OUTSIDE_SHELL, 4.5f, 3.0f, 2.5f, 2.0f, 1.8f, 1.4f}) {
            float radius = refit(referencePositions(), deformedPositions(d));
            assertTrue("radius grew as the wall atom moved closer, at d=" + d,
                    radius <= previous + TOL);
            assertTrue("radius exceeded the frozen-shell answer at d=" + d
                    + ", so the correction was not one-signed",
                    radius <= wallOnlyRadius() + TOL);
            previous = radius;
        }
    }
}
