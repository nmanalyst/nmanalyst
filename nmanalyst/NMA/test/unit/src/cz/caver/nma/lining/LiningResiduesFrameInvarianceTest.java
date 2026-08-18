package cz.caver.nma.lining;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.search.LiningResidues;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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
 * The tunnel lining must be a function of (structure, tunnel, keyframe) and
 * nothing else.
 *
 * <p>WHY THIS EXISTS. {@code LiningResidues.getAtomSearchResults} declares a
 * {@code keyframe} parameter and honours it for the tunnel's SPHERES, while
 * reading the ATOM coordinates through the no-argument
 * {@code Atom.getPosition()} — which resolves against the structure's current
 * DISPLAY frame, not the keyframe. The surface constraint compounds it by
 * asking for the level-set surface at a hardcoded snapshot 0. So a single call
 * can mix three different conformations, and with animation interpolation
 * enabled the atom coordinates are a Hermite blend of four keyframes, i.e. a
 * conformation that was never generated at all.</p>
 *
 * <p>Observed consequence on 4TPO tunnel {@code tun_cl_025_1}: the same tunnel
 * at the same reference snapshot returned five different linings across a
 * single afternoon — 33/274, 36/303, 38/313, 38/324 and 52/423 residues/atoms —
 * with the variation tracking nothing in the arguments. One of those selections
 * omitted His176 entirely, which supplies five of the twelve atoms in the gate
 * sphere's contact shell.</p>
 *
 * <p>These tests state the invariant rather than any particular lining, so they
 * also catch a future regression that reintroduces a read of mutable global
 * state.</p>
 */
public class LiningResiduesFrameInvarianceTest {

    /** Structure snapshots in the synthetic fixture. */
    private static final int SNAPSHOTS = 5;

    /** The keyframe every invariance test queries. */
    private static final int QUERY_KEYFRAME = 2;

    /** A second keyframe, with different tunnel geometry, for the converse test. */
    private static final int OTHER_KEYFRAME = 4;

    private static final int RESIDUES = 10;
    private static final int ATOMS_PER_RESIDUE = 3;

    private Structure structure;
    private Tunnel tunnel;

    /**
     * Install the MacroGridController through MockServices rather than letting
     * {@code Lookup.getDefault()} find it.
     *
     * <p>{@code LiningResidues} looks the controller up itself, so the test cannot
     * avoid the lookup. Left to the ambient Lookup, that boots the entire NetBeans
     * module system, which raises a modal "could not install some modules" dialog
     * for a list of modules none of this needs — JavaFX, the Windows and Linux
     * filesystems, HTML UI, the Welcome Screen — and blocks until someone clicks
     * it. A suite that stops for a dialog cannot gate anything.</p>
     *
     * <p>MockServices installs a Lookup WITHOUT starting the module system. The
     * controller it registers is a REAL one, not a stub: {@code MacroGridController}
     * is final, and a pass-through could not reject anything, which would make
     * {@code surfaceConstraintIsALiveRejector} vacuous.</p>
     */
    @BeforeClass
    public static void installControllerWithoutBootingTheModuleSystem() {
        MockServices.setServices(MacroGridController.class);
    }

    @Before
    public void buildFixture() {
        buildStructure(SNAPSHOTS);

        tunnel = new Tunnel(1);
        tunnel.addTunnelSnapshot(sphereRun(QUERY_KEYFRAME, 0.0f));
        tunnel.addTunnelSnapshot(sphereRun(OTHER_KEYFRAME, 3.0f));
    }

    /**
     * Builds the two-ring structure with {@code snapshots} frames.
     *
     * <p>Parameterised only so the degenerate single-frame case can reuse it. With
     * one snapshot {@code Structure.isDynamic()} is false — it tests
     * {@code getSnapshotCount() > 1} — and that is a branch no other test in this
     * class reaches.</p>
     */
    private void buildStructure(int snapshots) {
        buildStructure(snapshots, -1);
    }

    /**
     * As {@link #buildStructure(int)}, but with {@code frozenAt >= 0} every snapshot
     * carries the geometry of that one frame.
     *
     * <p>This is what lets a test anchor on GEOMETRY instead of on an index: a
     * one-snapshot structure frozen at frame K holds exactly frame K's coordinates
     * and nothing else, so a lining computed from it is the lining of frame K's
     * conformation by construction, with no frame selection involved to get wrong.</p>
     */
    private void buildStructure(int snapshots, int frozenAt) {
        structure = new Structure();
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);

        // Residue.addAtom is NOT a passive accessor: it assigns the id via
        // Structure.generateAtomId(), sets the back-reference, and registers the
        // atom with both the chain and the structure. Calling setId or
        // structure.addAtom here as well produces an id that is immediately
        // overwritten -- which matters, because AtomPositions is indexed by the
        // GENERATED id -- and NPEs if the chain/structure wiring is not in place
        // first. The platform's exception reporter swallows that NPE, so a
        // fixture broken this way fails silently and every test goes green on an
        // empty lining. Hence atomsLoaded() below, which is permanent.
        List<Atom> ordered = new ArrayList<>();
        for (int r = 0; r < RESIDUES; r++) {
            Residue residue = new Residue();
            residue.setSequenceNumber(r + 1);
            residue.setChain(chain);
            chain.addResidue(residue);
            structure.addResidue(residue);
            for (int a = 0; a < ATOMS_PER_RESIDUE; a++) {
                Atom atom = new Atom();
                atom.setName(a == 0 ? "CA" : "C" + a);
                atom.setElement((byte) 6);      // carbon; Chemistry supplies the vdW radius
                residue.addAtom(atom);          // assigns the id and registers
                ordered.add(atom);
            }
        }

        // Positions. Frame dependence has to come from OCCLUSION, not from range:
        // a ring that merely drifts outward stays wholly visible at every frame and
        // the search returns all ten residues regardless, which makes every
        // invariance test pass for the wrong reason.
        //
        // So the fixture is two concentric rings at the same five angles. The INNER
        // ring sits at the contact distance (sphere radius 1.6 + carbon vdW 1.7 =
        // 3.3 A) and occludes the OUTER ring behind it. The inner ring then ROTATES
        // 0.25 rad per snapshot while the outer ring stays put, so the outer
        // residues emerge from behind their occluders as the frame advances. That
        // makes the visible set a genuine function of the coordinates the search
        // reads -- which is the display frame today, and the keyframe once fixed.
        FastAtomPositions positions = new FastAtomPositions();
        int atomCount = ordered.size();
        int rings = RESIDUES / 2;
        for (int snap = 0; snap < snapshots; snap++) {
            Vector3f[] frame = new Vector3f[atomCount];
            int i = 0;
            for (int r = 0; r < RESIDUES; r++) {
                boolean inner = r < rings;
                double baseTheta = 2 * Math.PI * (r % rings) / rings;
                int geom = frozenAt >= 0 ? frozenAt : snap;
                double theta = inner ? baseTheta + 0.25 * geom : baseTheta;
                float radial = inner ? 3.3f : 5.5f;
                for (int a = 0; a < ATOMS_PER_RESIDUE; a++) {
                    // Index by the GENERATED id: AtomPositions is keyed on it, and
                    // it is not guaranteed to match construction order.
                    frame[ordered.get(i).getId()] = new Vector3f(
                            (float) (radial * Math.cos(theta)),
                            (float) (radial * Math.sin(theta)),
                            2.0f * a);
                    i++;
                }
            }
            positions.addSnapshot(new ArrayList<>(java.util.Arrays.asList(frame)));
        }
        structure.setAtomPositions(positions);
        structure.setLastFrame(snapshots - 1);
        structure.setAnimationStep(1);
    }

    /** A short axial run of spheres, offset in x so two keyframes differ. */
    private TunnelSnapshot sphereRun(int snapshotId, float xOffset) {
        TunnelSnapshot ts = new TunnelSnapshot(snapshotId, snapshotId);
        for (int i = 0; i < 3; i++) {
            ts.addSphere(new Vector4f(xOffset, 0f, 2.0f * i, 1.6f));
        }
        return ts;
    }

    private void showFrame(int displayFrame, boolean interpolation) {
        structure.setInterpolationEnabled(interpolation);
        structure.setCurrentFrame(displayFrame);
    }

    private Set<String> residueKeys(int keyframe) {
        Set<String> out = new TreeSet<>();
        for (Residue r : new LiningResidues().getResidues(structure, tunnel, keyframe)) {
            out.add(r.getChain().getIdentifier() + ":" + r.getSequenceNumber());
        }
        return out;
    }

    private Set<String> atomKeys(int keyframe) {
        Set<String> out = new TreeSet<>();
        for (Atom a : new LiningResidues().getAtoms(structure, tunnel, keyframe)) {
            out.add(a.getResidue().getSequenceNumber() + ":" + a.getName());
        }
        return out;
    }

    private List<String> atomOrder(int keyframe) {
        List<String> out = new ArrayList<>();
        for (Atom a : new LiningResidues().getAtoms(structure, tunnel, keyframe)) {
            out.add(a.getResidue().getSequenceNumber() + ":" + a.getName());
        }
        return out;
    }


    @Test
    public void fixtureActuallyLoadedItsAtomsAndProducesANonEmptyLining() {
        // PERMANENT GUARD. The platform swallows NPEs thrown while assembling the
        // fixture, so a broken fixture does not error -- it silently yields no
        // atoms, every lining comes back empty, and the frame-invariance tests
        // below pass by comparing [] to []. That happened. This assertion is what
        // makes the rest of the suite mean anything.
        assertEquals("The fixture did not register its atoms with the structure."
                + " Residue.addAtom performs the registration; if the chain and"
                + " structure back-references are not wired before it is called it"
                + " throws, the platform logs and swallows the throw, and the whole"
                + " suite then passes vacuously.",
                RESIDUES * ATOMS_PER_RESIDUE, structure.getAtoms().size());

        showFrame(0, false);
        assertFalse("The fixture registered its atoms but produced an EMPTY lining at"
                + " keyframe " + QUERY_KEYFRAME + ". Nothing is close enough to the"
                + " tunnel spheres to be a candidate, so no test in this class is"
                + " exercising the search. Move the ring toward the contact distance"
                + " (sphere radius + atom vdW radius).",
                residueKeys(QUERY_KEYFRAME).isEmpty());
    }

    // ------------------------------------------------------------------ //
    // The invariant                                                       //
    // ------------------------------------------------------------------ //

    @Test
    public void liningAtOneKeyframeIsTheSameWhicheverFrameIsDisplayed() {
        showFrame(0, false);
        Set<String> atFrameZero = residueKeys(QUERY_KEYFRAME);
        for (int displayFrame = 0; displayFrame < SNAPSHOTS; displayFrame++) {
            showFrame(displayFrame, false);
            Set<String> here = residueKeys(QUERY_KEYFRAME);
            assertEquals("The lining of the tunnel at keyframe " + QUERY_KEYFRAME
                    + " changed when the structure was merely DISPLAYED at frame "
                    + displayFrame + ". The lining must be a function of"
                    + " (structure, tunnel, keyframe); the display frame is not an"
                    + " input to it. Frame 0 gave " + atFrameZero
                    + " but frame " + displayFrame + " gave " + here + ".",
                    atFrameZero, here);
        }
    }

    @Test
    public void liningAtOneKeyframeIsTheSameWithAnimationInterpolationEnabled() {
        showFrame(0, true);
        Set<String> atFrameZero = residueKeys(QUERY_KEYFRAME);
        for (int displayFrame = 0; displayFrame < SNAPSHOTS; displayFrame++) {
            showFrame(displayFrame, true);
            Set<String> here = residueKeys(QUERY_KEYFRAME);
            assertEquals("With animation interpolation ENABLED the lining at keyframe "
                    + QUERY_KEYFRAME + " changed with the display frame (" + displayFrame
                    + "). This is the strongest form of the defect: interpolated"
                    + " coordinates are a Hermite blend of four keyframes, so the"
                    + " search is testing a conformation that was never generated."
                    + " Frame 0 gave " + atFrameZero + ", frame " + displayFrame
                    + " gave " + here + ".",
                    atFrameZero, here);
        }
    }

    @Test
    public void atomIdentitiesAreAlsoIndependentOfTheDisplayFrame() {
        // Residue COUNT is not enough: on 4TPO a stable count of 38 residues was
        // observed with three different atom counts (313, 318, 324). Only the
        // identities distinguish those cases.
        showFrame(0, false);
        Set<String> atFrameZero = atomKeys(QUERY_KEYFRAME);
        showFrame(SNAPSHOTS - 1, false);
        Set<String> atLastFrame = atomKeys(QUERY_KEYFRAME);
        assertEquals("The ATOM identities of the lining at keyframe " + QUERY_KEYFRAME
                + " changed with the display frame. A residue-count assertion would"
                + " not have caught this: the same residue count can carry different"
                + " atoms. Frame 0 gave " + atFrameZero.size() + " atoms, frame "
                + (SNAPSHOTS - 1) + " gave " + atLastFrame.size() + ".",
                atFrameZero, atLastFrame);
    }

    // ------------------------------------------------------------------ //
    // The converse, so the invariant cannot pass by returning a constant  //
    // ------------------------------------------------------------------ //

    @Test
    public void differentKeyframesAreAllowedToGiveDifferentLinings() {
        showFrame(0, false);
        Set<String> atQuery = residueKeys(QUERY_KEYFRAME);
        Set<String> atOther = residueKeys(OTHER_KEYFRAME);
        assertFalse("The two keyframes carry tunnel geometry offset by 3 A, so their"
                + " linings should differ. Both returned " + atQuery + ". If the"
                + " search returned a constant, the frame-invariance tests above"
                + " would pass vacuously.",
                atQuery.equals(atOther));
    }

    // ------------------------------------------------------------------ //
    // Determinism                                                         //
    // ------------------------------------------------------------------ //

    @Test
    public void repeatedCallsAtOneFrameAgreeInSetAndInIterationOrder() {
        showFrame(1, false);
        List<String> first = atomOrder(QUERY_KEYFRAME);
        List<String> second = atomOrder(QUERY_KEYFRAME);
        assertEquals("Two identical calls returned different atom ORDER. The search"
                + " walks hash-ordered collections; an unstable order makes any"
                + " downstream index-based pairing unreproducible even when the set"
                + " is right.", first, second);
        assertEquals("Two identical calls returned different atom SETS.",
                new LinkedHashSet<>(first), new LinkedHashSet<>(second));
    }

    // ------------------------------------------------------------------ //
    // The surface constraint                                             //
    // ------------------------------------------------------------------ //

    @Test
    public void surfaceConstraintIsALiveRejector() {
        // Guards the MacroGrid/LevelSetSurface case against being vacuous: if the
        // surface never rejects anything, the test below cannot fail and a
        // LiningResidues-only fix would look complete when it is not.
        MacroGridController controller
                = Lookup.getDefault().lookup(MacroGridController.class);
        assertNotNull("No MacroGridController in the default Lookup. The surface"
                + " constraint at LiningResidues:306 dereferences this immediately,"
                + " so without it the search cannot run at all and every other test"
                + " here is meaningless.", controller);

        showFrame(0, false);
        Set<String> atQuery = residueKeys(QUERY_KEYFRAME);
        Set<String> atOther = residueKeys(OTHER_KEYFRAME);
        assertTrue("The surface constraint admitted EVERY residue at BOTH keyframes,"
                + " so it is not rejecting anything and no test in this class is"
                + " exercising it. Widen the fixture until the occluded ring is"
                + " actually hidden at one of the keyframes. Keyframe "
                + QUERY_KEYFRAME + " -> " + atQuery.size() + " residues, keyframe "
                + OTHER_KEYFRAME + " -> " + atOther.size() + ", of " + RESIDUES + ".",
                atQuery.size() < RESIDUES || atOther.size() < RESIDUES);
    }

    @Test
    public void anAtomThatChangesGridCellBetweenFramesIsStillReturned() {
        // Option B depends on the level-set grid being a CONSERVATIVE prefilter: it
        // is built once at snapshot 0, buckets by residue, and admits every atom of
        // an admitted residue; the exact per-atom test at the corrected keyframe
        // then decides. This test pins that property.
        //
        // It deliberately holds the display frame EQUAL to the query keyframe, so
        // that the display-frame defect cannot influence it. That is what makes it
        // a stable guard rather than a second copy of the invariance tests: it is
        // green before the fix and must stay green after. The inner ring has
        // rotated 0.25 rad per snapshot, so at keyframe 2 its atoms sit several
        // grid cells away from where the snapshot-0 grid saw them.
        showFrame(QUERY_KEYFRAME, false);
        Set<String> lining = residueKeys(QUERY_KEYFRAME);
        assertFalse("Every atom moved to a different grid cell between snapshot 0 and"
                + " keyframe " + QUERY_KEYFRAME + ", and the lining came back EMPTY."
                + " THIS TEST GUARDS GRID CONSERVATIVENESS: the fix leaves the"
                + " level-set surface bucketed at snapshot 0 and relies on it only"
                + " ever admitting a superset, with the exact per-atom test at the"
                + " correct keyframe removing false admits. If the grid is ever made"
                + " non-conservative, or rebuilt per-frame in a way that breaks"
                + " residue bucketing, true candidates are rejected and this fires.",
                lining.isEmpty());
        assertTrue("The snapshot-0 grid dropped the rotated inner ring at keyframe "
                + QUERY_KEYFRAME + ". Those residues are the ones that changed grid"
                + " cell, so their loss is exactly the non-conservative failure this"
                + " test exists to catch. Lining was " + lining + ".",
                lining.contains("A:1"));
    }

    /**
     * The degenerate one-frame case, which must be green on BOTH sides of the fix.
     *
     * <p>Every other test here runs the five-snapshot fixture, where the display
     * frame and the requested keyframe can disagree. With a single snapshot they
     * cannot: frame 0 is the only frame there is, so the old display-frame read and
     * the keyframe read return identical coordinates. This case therefore proves
     * nothing about the defect — that is the point. It pins the branch where
     * {@code isDynamic()} is false, which the fix must not have broken, and it is
     * the shape a fixture must NOT have if it is meant to expose the defect.</p>
     */
    @Test
    public void aSingleSnapshotStructureIsUnaffectedByTheKeyframeRead() {
        buildStructure(1);
        tunnel = new Tunnel(1);
        tunnel.addTunnelSnapshot(sphereRun(0, 0.0f));

        assertFalse("The single-snapshot fixture still reports isDynamic(), so this"
                + " test is not exercising the static branch it exists for.",
                structure.isDynamic());

        showFrame(0, false);
        Set<String> lining = residueKeys(0);
        assertFalse("A static, single-snapshot structure produced an EMPTY lining."
                + " getPosition(0) must resolve on a structure whose only frame is 0;"
                + " if this fires, the keyframe read has broken static structures.",
                lining.isEmpty());

        showFrame(0, true);
        assertEquals("Enabling animation interpolation changed the lining of a"
                + " structure that has only one frame. There is nothing to blend, so"
                + " the two must agree.",
                lining, residueKeys(0));
    }

    /**
     * A static structure asked for a reference snapshot it does not have.
     *
     * <p>Not hypothetical: a {@code JUMP_DIAG9_SELECTION} line on 2026-08-18 carried
     * {@code lastFrame=0} — a one-frame structure — alongside a request for snapshot
     * 4. While the lining read followed the display frame that was harmless. Reading
     * by index makes it a crash, because the position store is
     * {@code positions.get(snapshotId).get(atomId)} over plain lists. The clamp in
     * {@code LiningResidues.snapshotInRange} turns it back into a correct answer: on
     * a static structure every index denotes the one conformation there is.</p>
     */
    @Test
    public void aStaticStructureSurvivesAnOutOfRangeReferenceSnapshot() {
        buildStructure(1);
        tunnel = new Tunnel(1);
        // Identical spheres at both ids, so the ONLY difference between the two
        // queries below is the snapshot index: 0 is in range, QUERY_KEYFRAME is not.
        tunnel.addTunnelSnapshot(sphereRun(0, 0.0f));
        tunnel.addTunnelSnapshot(sphereRun(QUERY_KEYFRAME, 0.0f));
        showFrame(0, false);

        Set<String> outOfRange = residueKeys(QUERY_KEYFRAME);
        assertFalse("A one-frame structure asked for snapshot " + QUERY_KEYFRAME
                + " came back with an EMPTY lining. It must neither throw nor return"
                + " nothing: the clamp should read the only frame the structure has.",
                outOfRange.isEmpty());
        assertEquals("The out-of-range request did not resolve to the structure's only"
                + " frame. With identical spheres at both tunnel snapshot ids, asking for"
                + " an index the structure lacks must give the same lining as asking for"
                + " snapshot 0.",
                residueKeys(0), outOfRange);
    }

    /**
     * The property that actually confirmed the fix in the running program, and the
     * one whose absence let the defect hide behind a green suite.
     *
     * <p>The other invariance tests assert that the lining does not CHANGE as the
     * viewport moves. That is necessary but not sufficient: a read wired to a
     * constant frame would satisfy it while being constantly wrong. This test
     * anchors on geometry instead. It computes the lining on the trajectory at
     * {@code QUERY_KEYFRAME} with the viewport parked elsewhere, then computes it
     * again on a STATIC structure holding nothing but {@code QUERY_KEYFRAME}'s
     * coordinates, where no frame can be selected wrongly because there is only
     * one. The two must agree.</p>
     *
     * <p>It fails if the read follows the viewport, if it is pinned to a constant
     * frame, or if it blends frames — without needing to know which.</p>
     */
    @Test
    public void theLiningIsTheReferenceFramesGeometryNotTheViewports() {
        // Viewport deliberately AWAY from the frame being requested. Frame 0's
        // inner ring is 0.5 rad from frame 2's, so the two occlusion patterns
        // genuinely differ; see differentKeyframesAreAllowedToGiveDifferentLinings.
        showFrame(0, false);
        Set<String> fromTrajectory = residueKeys(QUERY_KEYFRAME);
        assertFalse("The trajectory lining came back empty, so this test is comparing"
                + " nothing against nothing.", fromTrajectory.isEmpty());

        // Same spheres (xOffset 0.0f, as at QUERY_KEYFRAME), same geometry, but the
        // structure has a single frame -- so this lining is frame QUERY_KEYFRAME's
        // conformation by construction.
        buildStructure(1, QUERY_KEYFRAME);
        tunnel = new Tunnel(1);
        tunnel.addTunnelSnapshot(sphereRun(0, 0.0f));
        showFrame(0, false);
        Set<String> fromReferenceGeometry = residueKeys(0);

        assertEquals("The lining computed on the trajectory at keyframe " + QUERY_KEYFRAME
                + " does not match the lining of that frame's ACTUAL COORDINATES, taken"
                + " from a static structure that holds only them. The read is not seeing"
                + " keyframe " + QUERY_KEYFRAME + "'s geometry -- most likely it followed"
                + " the viewport, which this test parked at frame 0.",
                fromReferenceGeometry, fromTrajectory);
    }
}
