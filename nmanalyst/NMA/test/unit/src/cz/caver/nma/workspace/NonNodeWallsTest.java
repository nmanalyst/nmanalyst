package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.tunnel.model.Tunnel;
import cz.caver.nma.NMAController;
import cz.caver.nma.batch.AllAtomGateEstimator;
import cz.caver.nma.computation.CancellationToken;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.vecmath.Vector3f;
import javax.vecmath.Vector4f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Non-node atoms (substrate, heme, water, modified residues, residues without a CA) do not count as tunnel walls in
 * deformed frames, and do not move. A chain not chosen for the computation stays a wall, as today: its residues are
 * polymer, and only the chain's choice leaves them out of the network.
 */
public class NonNodeWallsTest {

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    private static List<String> namesIn(Iterable<Atom> atoms, String... residues) {
        List<String> wanted = Arrays.asList(residues);
        List<String> found = new ArrayList<>();
        for (Atom a : atoms) {
            String id = NetworkFixture.id(a.getResidue());
            if (wanted.contains(id) && !found.contains(id)) {
                found.add(id);
            }
        }
        return found;
    }

    /** The gate scan's wall pool: raw 4TPO's substrate and HIS A 0 are not in it. */
    @Test
    public void raw4tpoGateScanPoolHoldsNoNonNode() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "w4tpo", "A");
        try {
            Map<Atom, Vector3f> pool = AllAtomGateEstimator.buildAllAtomReference(s, 0, NetworkFixture.nma);
            assertEquals(new ArrayList<String>(), namesIn(pool.keySet(), "A:TRP505", "A:HIS0"));
            assertFalse(pool.isEmpty());
        } finally {
            NetworkFixture.close(s);
        }
    }

    @Test
    public void z8oGateScanPoolHoldsNoHeme() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.z8o(), "wz8o");
        try {
            Map<Atom, Vector3f> pool = AllAtomGateEstimator.buildAllAtomReference(s, 0, NetworkFixture.nma);
            assertTrue(pool.keySet().stream().noneMatch(a -> a.getResidue().getIdentifier().equals("HEM")));
            assertFalse(pool.isEmpty());
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A chain not chosen stays in the pool: a tunnel between chains keeps that wall, as today. */
    @Test
    public void aChainNotChosenStaysAWall() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.t3r(), "wt3r", "A");
        try {
            Map<Atom, Vector3f> pool = AllAtomGateEstimator.buildAllAtomReference(s, 0, NetworkFixture.nma);
            assertTrue(pool.keySet().stream().anyMatch(a -> a.getChain().getIdentifier().equals("B")));
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** Spheres beside every atom of the residues, a little off them, so that their nearest wall is one of those atoms. */
    private static List<Vector4f> spheresBeside(Residue... residues) {
        List<Vector4f> spheres = new ArrayList<>();
        for (Residue r : residues) {
            for (Atom a : r.getAtoms()) {
                Vector3f p = a.getPosition(0);
                spheres.add(new Vector4f(p.x + 2.2f, p.y, p.z, 0.8f));
                spheres.add(new Vector4f(p.x, p.y - 2.2f, p.z, 0.8f));
            }
        }
        return spheres;
    }

    /**
     * The pool as a caller hands it, with the non-node's atoms in it, as some legacy branches build theirs: the deformed
     * spheres are those of the pool without them.
     */
    private static void assertNotWalls(Structure s, NetworkFixture.Prepared p, Residue... residues) throws Exception {
        Tunnel tunnel = NetworkFixture.tunnel(s, "beside", spheresBeside(residues));
        NMAController nma = NetworkFixture.nma;
        Map<Atom, Vector3f> frame = p.frame(7, 5f);
        Map<Atom, Vector3f> without = new HashMap<>();
        for (Residue r : NetworkFixture.ruleResidues(s)) {
            for (Atom a : r.getAtoms()) {
                without.put(a, a.getPosition(0));
            }
        }
        Map<Atom, Vector3f> with = new HashMap<>(without);
        for (Residue r : residues) {
            for (Atom a : r.getAtoms()) {
                with.put(a, a.getPosition(0));
            }
        }
        List<Vector4f> a = nma.compSphereVecLocal(tunnel, with, frame, true, false);
        List<Vector4f> b = nma.compSphereVecLocal(tunnel, without, frame, true, false);
        assertEquals(b.size(), a.size());
        int differ = 0;
        float largest = 0;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).w != b.get(i).w) {
                differ++;
                largest = Math.max(largest, Math.abs(a.get(i).w - b.get(i).w));
            }
        }
        assertEquals("spheres of " + a.size() + " whose radius the non-node bounds, by up to " + largest + " A", 0, differ);
    }

    @Test
    public void raw4tpoSubstrateIsNotAWallInADeformedFrame() throws Exception {
        NetworkFixture.Prepared p = new NetworkFixture.Prepared(NetworkFixture.raw4tpo(), "w4tpo2", null, "A");
        try {
            assertNotWalls(p.structure, p, p.structure.getChain("A").getResidue("505"));
        } finally {
            NetworkFixture.close(p.structure);
        }
    }

    @Test
    public void z8oHemeIsNotAWallInADeformedFrame() throws Exception {
        NetworkFixture.Prepared p = new NetworkFixture.Prepared(NetworkFixture.z8o(), "wz8o2", null);
        try {
            Residue heme = p.structure.getResidues().stream().filter(r -> r.getIdentifier().equals("HEM")).findFirst().get();
            assertNotWalls(p.structure, p, heme);
        } finally {
            NetworkFixture.close(p.structure);
        }
    }

    /** The sphere map the SNMV and the Suggest ranking read their walls from holds nodes and other chains' polymer only. */
    @Test
    public void raw4tpoSphereMapHoldsNoSubstrate() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.raw4tpo(), "w4tpo3", "A");
        try {
            Residue substrate = s.getChain("A").getResidue("505");
            List<Vector4f> spheres = spheresBeside(substrate);
            // as the callers build it: the atoms of every residue named as an amino acid
            List<Atom> wall = new ArrayList<>();
            for (Residue r : s.getAminoAcidResidues()) {
                wall.addAll(r.getAtoms());
            }
            Method build = NMAController.class.getDeclaredMethod("buildSphereAtomMapWithSpatialGrid", List.class, List.class, int.class, CancellationToken.class);
            build.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<Vector4f, ArrayList<Atom>> map = (Map<Vector4f, ArrayList<Atom>>) build.invoke(NetworkFixture.nma, wall, spheres, 0, null);
            List<String> found = map.values().stream().flatMap(List::stream).filter(a -> !NetworkFixture.isPolymerResidueWithCa(a.getResidue()))
                    .map(a -> NetworkFixture.id(a.getResidue())).distinct().limit(6).collect(Collectors.toList());
            assertEquals(new ArrayList<String>(), found);
        } finally {
            NetworkFixture.close(s);
        }
    }

    /** A structure with no non-node beside its tunnel: the same pool as the amino acids, the same atoms in the same place. */
    @Test
    public void outpPoolIsAllItsAminoAcids() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "woutp");
        try {
            Map<Atom, Vector3f> pool = AllAtomGateEstimator.buildAllAtomReference(s, 0, NetworkFixture.nma);
            assertEquals(s.getAminoAcidResidues().stream().mapToInt(r -> r.getAtoms().size()).sum(), pool.size());
            assertEquals(3173, pool.size());
        } finally {
            NetworkFixture.close(s);
        }
    }
}
