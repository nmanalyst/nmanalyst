package cz.caver.nma;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.asymmetric.macrogrid.MacroGridController;
import cz.caver.asymmetric.search.LiningResidues;
import healpix.essentials.HealpixMapFloat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.netbeans.junit.MockServices;

/**
 * One tunnel must give one lining, whichever code path asks for it — and every
 * sphere of that tunnel must be searched.
 *
 * <p><b>WHY THIS EXISTS.</b> There were two live implementations of the lining
 * search with different sphere coverage. The base,
 * {@code LiningResidues.getAtomSearchResults}, looped
 * {@code index < getSphereCount() - 1} and never searched the LAST sphere. The
 * subclass {@code NMAController.RobustLiningResidues} loops
 * {@code index <= min(count-1, healpixes.length-1)} and did search it. Same
 * tunnel, same frame, two different linings depending on which panel asked: the
 * CNMV chart and the trajectory took the exclusive path, the SNMV chart and
 * workspace load the inclusive one.</p>
 *
 * <p>Not academic. On the real 4TPO tunnel the two linings the application
 * logged differed by exactly {@code +[GLN71, ASP181]} — a strict superset,
 * nothing lost — and GLN71's OE1 sits 3.342 A from the last sphere's centre,
 * inside its 4.194 A candidate shell. The exclusive loop was dropping a genuine
 * wall atom, and the whole-tunnel bottleneck did land on that last sphere in
 * real runs.</p>
 *
 * <p><b>The exclusive loop was the off-by-one.</b> The base allocated
 * {@code healpixes} at {@code count} and filled {@code count-1}, leaving a hole
 * {@code writeHelpixesPoints} has to null-guard; it searched sphere 0's outward
 * cap but never the last sphere's, so the tunnel's two ends were treated
 * differently; and no comment anywhere justified a skip. Inherited CAVER code
 * from the initial import, apparently never reviewed.</p>
 *
 * <p><b>HOW COVERAGE IS ASSERTED, and why not by looking for a residue.</b>
 * {@code search} ends with an unconditional {@code healpixes[sphereIndex] =
 * searchDepths} ({@code LiningResidues:465}), so slot {@code i} is non-null if
 * and only if sphere {@code i} was searched. That is a direct oracle. The
 * obvious alternative — plant a residue only the last sphere can see and assert
 * it appears — was tried and rejected: whether a residue survives the cone and
 * MacroGrid surface filters is a second variable, so a failure would not tell
 * you which of the two things broke.</p>
 *
 * <p>Two distinct properties are pinned. {@link #everySphereIsSearched} pins
 * COVERAGE, and fails if either implementation goes back to skipping one.
 * {@link #bothImplementationsAgreeOnTheLining} pins PARITY, and fails if they
 * diverge again in any way and in either direction.</p>
 *
 * @author pierreb
 */
public class LiningCoverageParityTest {

    private static final int SNAPSHOTS = 3;

    private static final int RING_RESIDUES = 5;
    private static final int ATOMS_PER_RESIDUE = 3;

    /** Tunnel spheres along +z. The last is the one that used to be skipped. */
    private static final int SPHERES = 4;
    private static final float SPHERE_R = 1.6f;
    private static final float SPHERE_DZ = 2.0f;

    /** Carbon vdW 1.700 + sphere radius 1.6: the contact distance. */
    private static final float WALL_RADIAL = 3.3f;

    private Structure structure;
    private Tunnel tunnel;

    /**
     * {@code LiningResidues} looks the MacroGridController up itself, and leaving
     * that to the ambient Lookup boots the whole module system and blocks on a
     * modal dialog. MockServices installs a real one without it. Same reasoning
     * as LiningResiduesFrameInvarianceTest.
     */
    @BeforeClass
    public static void installControllerWithoutBootingTheModuleSystem() {
        MockServices.setServices(MacroGridController.class);
    }

    @Before
    public void buildFixture() {
        structure = new Structure();
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);

        // A ring of wall residues around every sphere, at the contact distance.
        List<Atom> ordered = new ArrayList<>();
        List<Vector3f> home = new ArrayList<>();
        int seq = 1;
        for (int s = 0; s < SPHERES; s++) {
            for (int r = 0; r < RING_RESIDUES; r++) {
                double theta = 2 * Math.PI * r / RING_RESIDUES;
                for (int a = 0; a < ATOMS_PER_RESIDUE; a++) {
                    home.add(new Vector3f(
                            (float) (WALL_RADIAL * Math.cos(theta)),
                            (float) (WALL_RADIAL * Math.sin(theta)),
                            SPHERE_DZ * s + 0.4f * a));
                }
                addResidue(chain, seq++, ordered);
            }
        }

        FastAtomPositions positions = new FastAtomPositions();
        for (int snap = 0; snap < SNAPSHOTS; snap++) {
            Vector3f[] frame = new Vector3f[ordered.size()];
            for (int i = 0; i < ordered.size(); i++) {
                // Index by the GENERATED id: AtomPositions is keyed on it and it is
                // not guaranteed to follow construction order.
                frame[ordered.get(i).getId()] = new Vector3f(home.get(i));
            }
            positions.addSnapshot(new ArrayList<>(Arrays.asList(frame)));
        }
        structure.setAtomPositions(positions);
        structure.setLastFrame(SNAPSHOTS - 1);
        structure.setAnimationStep(1);
        structure.setCurrentFrame(0);

        // One tunnel snapshot per keyframe, so the every-keyframe parity test has
        // geometry to ask for rather than a null snapshot.
        tunnel = new Tunnel(1);
        tunnel.setName("coverage-parity-fixture");
        for (int kf = 0; kf < SNAPSHOTS; kf++) {
            TunnelSnapshot ts = new TunnelSnapshot(kf, kf);
            for (int s = 0; s < SPHERES; s++) {
                ts.addSphere(new Vector4f(0.3f * kf, 0f, SPHERE_DZ * s, SPHERE_R));
            }
            tunnel.addTunnelSnapshot(ts);
        }
    }

    /**
     * Residue.addAtom assigns the id and wires the back-references, so the chain
     * must already belong to the structure before it is called.
     */
    private void addResidue(Chain chain, int seq, List<Atom> ordered) {
        Residue residue = new Residue();
        residue.setSequenceNumber(seq);
        residue.setChain(chain);
        chain.addResidue(residue);
        structure.addResidue(residue);
        for (int a = 0; a < ATOMS_PER_RESIDUE; a++) {
            Atom atom = new Atom();
            atom.setName(a == 0 ? "CA" : "C" + a);
            atom.setElement((byte) 6);   // carbon; Chemistry supplies 1.700 A
            residue.addAtom(atom);
            ordered.add(atom);
        }
    }

    private Set<String> residueKeys(LiningResidues impl, int kf) {
        Set<String> out = new TreeSet<>();
        for (Residue r : impl.getResidues(structure, tunnel, kf)) {
            out.add(r.getChain().getIdentifier() + ":" + r.getSequenceNumber());
        }
        return out;
    }

    private Set<String> atomKeys(LiningResidues impl, int kf) {
        Set<String> out = new TreeSet<>();
        for (Atom a : impl.getAtoms(structure, tunnel, kf)) {
            out.add(a.getResidue().getSequenceNumber() + ":" + a.getName());
        }
        return out;
    }

    /** Which sphere indices this implementation actually searched. */
    private Set<Integer> searchedSpheres(LiningResidues impl, int kf) {
        impl.getAtomSearchResults(structure, tunnel, kf);
        HealpixMapFloat[] maps = impl.getHealpixes();
        assertNotNull("no healpix array at all — the search never ran", maps);
        assertEquals("the healpix array must be sized to the sphere count",
                SPHERES, maps.length);
        Set<Integer> searched = new TreeSet<>();
        for (int i = 0; i < maps.length; i++) {
            if (maps[i] != null) {
                searched.add(i);
            }
        }
        return searched;
    }

    private static Set<Integer> allSpheres() {
        Set<Integer> all = new TreeSet<>();
        for (int i = 0; i < SPHERES; i++) {
            all.add(i);
        }
        return all;
    }

    /**
     * The fixture is worthless if the lining comes back empty — every set
     * comparison below would then pass by comparing [] to []. That has happened
     * in this codebase before, so the guard is permanent.
     */
    @Test
    public void fixtureProducesANonEmptyLining() {
        assertFalse("empty lining: the fixture never registered its atoms, and the"
                + " parity assertions would all pass vacuously",
                residueKeys(new LiningResidues(), 0).isEmpty());
    }

    /**
     * COVERAGE. Every sphere of the tunnel must be searched, the last one
     * included. Fails on the pre-fix base, whose loop stopped one short and left
     * the final healpix slot null.
     */
    @Test
    public void everySphereIsSearched() {
        assertEquals("the BASE skipped a sphere: with " + SPHERES + " spheres it must"
                + " search all of them, and the last index is the historic off-by-one",
                allSpheres(), searchedSpheres(new LiningResidues(), 0));
        assertEquals("the OVERRIDE skipped a sphere",
                allSpheres(), searchedSpheres(new NMAController.RobustLiningResidues(), 0));
    }

    /**
     * PARITY of coverage, stated independently of which rule is in force: whatever
     * set of spheres one searches, the other must search the same set.
     */
    @Test
    public void bothImplementationsSearchTheSameSpheres() {
        assertEquals("base and override searched different sphere sets for one tunnel",
                searchedSpheres(new LiningResidues(), 0),
                searchedSpheres(new NMAController.RobustLiningResidues(), 0));
    }

    /**
     * PARITY of the result. This is the test that fails if the two diverge again,
     * in either direction and for any reason, not only the sphere count.
     */
    @Test
    public void bothImplementationsAgreeOnTheLining() {
        LiningResidues base = new LiningResidues();
        LiningResidues override = new NMAController.RobustLiningResidues();

        assertEquals("base and override returned different RESIDUE sets for the same"
                + " tunnel and keyframe. One tunnel must give one lining, whichever"
                + " path asks for it.",
                residueKeys(base, 0), residueKeys(override, 0));

        assertEquals("base and override agreed on residues but differ on ATOMS, which"
                + " is the finer-grained pool compSphereVecLocal actually consumes.",
                atomKeys(base, 0), atomKeys(override, 0));
    }

    /**
     * Parity must hold at every keyframe, not only the displayed one. A divergence
     * visible only off the display frame is exactly the shape of defect the
     * frame-selection work already had to chase down once.
     */
    @Test
    public void bothImplementationsAgreeAtEveryKeyframe() {
        LiningResidues base = new LiningResidues();
        LiningResidues override = new NMAController.RobustLiningResidues();
        for (int kf = 0; kf < SNAPSHOTS; kf++) {
            assertEquals("base and override diverged on residues at keyframe " + kf,
                    residueKeys(base, kf), residueKeys(override, kf));
            assertEquals("base and override diverged on spheres searched at keyframe " + kf,
                    searchedSpheres(base, kf), searchedSpheres(override, kf));
        }
    }
}
