package cz.caver.nma.estimator;

import com.caversoft.configuration.Configuration;
import com.caversoft.log.LogController;
import com.caversoft.structure.Structure;
import com.caversoft.structure.controller.StructureController;
import com.caversoft.structure.dynamics.DynamicsController;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Chain;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.FastAtomPositions;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.SphereOverlapPair;
import cz.caver.nma.model.ModeType;
import cz.caver.nma.model.NMA;
import cz.caver.nma.model.NMAResult;
import cz.caver.nma.model.NMAs;
import cz.caver.workspace.impl.WorkspaceControllerImpl;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertNotNull;
import org.netbeans.junit.MockServices;
import org.openide.util.Lookup;

/**
 * Shared fixture of the sphere-map tests: a synthetic tunnel built from the REAL structure, residue, atom, tunnel
 * and NMA classes, and the two entry points they need on the real controller.
 *
 * <p>The tunnel is 56 spheres along z, 0.5 A apart, radius 2.5 to 3.3 A, lined by 318 carbon atoms placed at random
 * on a cylinder shell 4.6 to 7.4 A from the axis, so that almost every sphere has wall atoms inside the 2.8 A
 * candidate window of {@code compSphereVecLocal}. The "modes" are smooth random displacement fields of about 0.05 A,
 * the size of a real single-mode displacement at amplitude 5 (see the JUMP_DIAG7 line of a run log). Residues are
 * ALA so that {@code isAminoAcid()} holds and the real overlap kernel does not skip every atom.</p>
 *
 * <p>Not named {@code *Test}: the runner executes only classes with that suffix.</p>
 */
final class SphereMapsFixture {

    static final int SPHERES = 56;
    static final int ATOMS = 318;

    final Structure structure = new Structure();
    final List<Atom> atoms = new ArrayList<>();
    final Tunnel tunnel;
    final List<Vector4f> spheres = new ArrayList<>();
    final Map<Atom, Vector3f> reference = new LinkedHashMap<>();
    final List<Map<Atom, Vector3f>> modes = new ArrayList<>();
    final List<Vector3f> initialPositions;
    final NMA nma;

    /**
     * Same recipe as {@code SphereRadiusClearanceTest}. Chemistry is already initialised by SuiteBootstrapTest.
     */
    static NMAController installController() throws Exception {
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
                Files.createTempDirectory("nma-sphere-maps-test").toString());
        return new NMAController();
    }

    SphereMapsFixture(long seed, double amplitude, int modeCount) throws Exception {
        Random rnd = new Random(seed);
        Chain chain = new Chain();
        chain.setIdentifier("A");
        chain.setStructure(structure);
        structure.addChain(chain);
        Residue residue = null;
        for (int i = 0; i < ATOMS; i++) {
            if (i % 8 == 0) {
                residue = new Residue();
                residue.setSequenceNumber(chain.getResidues().size() + 1);
                residue.setIdentifier("ALA");
                residue.setChain(chain);
                chain.addResidue(residue);
                structure.addResidue(residue);
            }
            Atom atom = new Atom();
            atom.setName(i % 8 == 0 ? "CA" : "C" + i);   // each residue a polymer residue with a CA (NetworkNodes)
            atom.setElement((byte) 6);
            residue.addAtom(atom);      // assigns the id and registers, see LiningResiduesFrameInvarianceTest
            atoms.add(atom);
        }
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        for (int s = 0; s < SPHERES; s++) {
            float r = (float) (2.9 + 0.4 * Math.sin(s / 6.0));
            Vector4f sphere = new Vector4f((float) (0.3 * Math.sin(s / 9.0)), 0f, s * 0.5f, r);
            spheres.add(sphere);
            snapshot.addSphere(sphere);
        }
        tunnel = new Tunnel(1);
        tunnel.setName("sphere-maps-fixture");
        tunnel.addTunnelSnapshot(snapshot);
        for (Atom atom : atoms) {
            double theta = rnd.nextDouble() * 2 * Math.PI;
            double rho = 4.6 + 2.8 * rnd.nextDouble();
            double z = -1.0 + rnd.nextDouble() * (SPHERES * 0.5 + 2.0);
            reference.put(atom, new Vector3f((float) (rho * Math.cos(theta)), (float) (rho * Math.sin(theta)), (float) z));
        }
        for (int m = 0; m < modeCount; m++) {
            double[] k = new double[9];
            for (int i = 0; i < 9; i++) {
                k[i] = rnd.nextGaussian();
            }
            double phase = rnd.nextDouble() * 6.28;
            double wavelength = 6 + 20 * rnd.nextDouble();
            Map<Atom, Vector3f> deformed = new LinkedHashMap<>();
            for (Atom atom : atoms) {
                Vector3f p = reference.get(atom);
                double w = Math.sin(p.z / wavelength * 2 * Math.PI + phase);
                double c = Math.cos(p.z / wavelength * 2 * Math.PI + phase);
                double th = Math.atan2(p.y, p.x);
                deformed.put(atom, new Vector3f(
                        (float) (p.x + amplitude * (k[0] * w + k[1] * c + k[2] * Math.cos(th))),
                        (float) (p.y + amplitude * (k[3] * w + k[4] * c + k[5] * Math.sin(th))),
                        (float) (p.z + amplitude * (k[6] * w + k[7] * c + 0.3 * k[8]))));
            }
            modes.add(deformed);
        }
        // Real snapshot-0 positions, indexed by the GENERATED atom id, for the real overlap kernel.
        Vector3f[] frame = new Vector3f[atoms.size()];
        for (Atom atom : atoms) {
            frame[atom.getId()] = new Vector3f(reference.get(atom));
        }
        FastAtomPositions positions = new FastAtomPositions();
        positions.addSnapshot(new ArrayList<>(Arrays.asList(frame)));
        structure.setAtomPositions(positions);
        structure.setLastFrame(0);
        structure.setAnimationStep(1);
        initialPositions = new ArrayList<>(Arrays.asList(frame));
        NMAResult result = new NMAResult(1, structure);
        NMAs nmas = new NMAs(1, result, ModeType.values()[0]);
        nma = new NMA(1, 6, nmas);
    }

    /**
     * The reference map with every atom of {@code sphere}'s candidate shell removed: the window
     * {@code compSphereVecLocal} tests is dist in [w, w + 2.8] A of the centre. The sphere then has an empty
     * {@code atomList}, which is the branch that skips the {@code sphereAtomMap.put}. Neighbouring spheres lose
     * the atoms they share and may skip too; the caller checks which spheres came back unchanged.
     */
    Map<Atom, Vector3f> referenceWithoutShellOf(Vector4f sphere) {
        Vector3f centre = new Vector3f(sphere.x, sphere.y, sphere.z);
        Map<Atom, Vector3f> kept = new LinkedHashMap<>();
        for (Map.Entry<Atom, Vector3f> e : reference.entrySet()) {
            Vector3f d = new Vector3f(e.getValue());
            d.sub(centre);
            double dist = Math.abs(d.length());
            boolean inShell = dist >= sphere.w ? dist - sphere.w <= 2.8 : Math.abs(dist - sphere.w) <= 1e-30 * dist;
            if (!inShell) {
                kept.put(e.getKey(), e.getValue());
            }
        }
        return kept;
    }

    /** True when {@code compSphereVecLocal} returned {@code sphere} untouched, i.e. took a "preserve the original sphere" branch. */
    static boolean returnedUnchanged(Vector4f returned, Vector4f original) {
        return returned.x == original.x && returned.y == original.y && returned.z == original.z && returned.w == original.w;
    }

    /**
     * The REAL private SNMV overlap dispatcher, {@code NMAController.calculateSphereOverlapPair}, on the clean path
     * (all five legacy flags false). This is the call {@code processModeForLocalSpheresChart} makes per cell, and
     * its first act is the read of {@code getSphereAtomMap()} that these tests are about.
     */
    SphereOverlapPair snmvOverlap(NMAController controller, Vector4f sphere, Map<Atom, Vector3f> deformed) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("calculateSphereOverlapPair", Vector4f.class, NMA.class,
                Map.class, Map.class, List.class, boolean.class, boolean.class, boolean.class, boolean.class, boolean.class);
        m.setAccessible(true);
        return (SphereOverlapPair) m.invoke(controller, sphere, nma, deformed, new HashMap<Atom, Vector3f>(),
                initialPositions, false, false, false, false, false);
    }
}
