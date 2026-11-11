package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.structure.primary.Atom;
import com.caversoft.structure.primary.Residue;
import com.caversoft.structure.tertiary.AtomPositions;
import com.caversoft.loader.pdb.PDBStructureExporter;
import cz.caver.nma.StorableNMATrajectory;
import cz.caver.nma.model.NMA;
import cz.caver.nma.util.EDTStructureModifier;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import javax.vecmath.Vector3f;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * What a trajectory's frame must be, whatever the structure: it holds every atom
 * once; reading it by atom id gives each atom's own place; at zero displacement every atom stays; a non-node never moves;
 * a node's CA goes where the displacement says; a merged residue moves as one; the list and the map agree; a save keeps
 * it; an export writes it. Raw 4TPO's HIS A 0, and a residue whose CA was removed, enter no frame today, and every later
 * atom reads its neighbour's place.
 */
public class TrajectoryFrameInvariantsTest {

    private static final float CLOSE = 0.001f;
    private static final Map<String, NetworkFixture.Prepared> PREPARED = new HashMap<>();

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install();
    }

    @AfterClass
    public static void uninstall() throws Exception {
        PREPARED.clear();
        NetworkFixture.uninstall();
    }

    private static NetworkFixture.Prepared raw4tpo() throws Exception {
        return prepared("raw4tpo", NetworkFixture.raw4tpo(), "A");
    }

    private static NetworkFixture.Prepared cqwNoCa() throws Exception {
        return prepared("cqw_noca", NetworkFixture.cqwWithoutACa());
    }

    private static NetworkFixture.Prepared t3rNoCa() throws Exception {
        return prepared("t3r_noca", NetworkFixture.t3rWithoutACaInB());
    }

    private static NetworkFixture.Prepared t3r() throws Exception {
        return prepared("t3r", NetworkFixture.t3r());
    }

    private static NetworkFixture.Prepared insertion() throws Exception {
        return prepared("ins", NetworkFixture.outpWithInsertionCode());
    }

    private static NetworkFixture.Prepared outp() throws Exception {
        return prepared("outp_traj", NetworkFixture.outp());
    }

    private static NetworkFixture.Prepared z8o() throws Exception {
        return prepared("z8o_traj", NetworkFixture.z8o());
    }

    private static NetworkFixture.Prepared t3rChainA() throws Exception {
        return prepared("t3r_a", NetworkFixture.t3r(), "A");
    }

    private static NetworkFixture.Prepared prepared(String name, File pdb, String... chains) throws Exception {
        NetworkFixture.Prepared p = PREPARED.get(name);
        if (p == null) {
            p = new NetworkFixture.Prepared(pdb, name, null, chains);
            PREPARED.put(name, p);
        }
        return p;
    }

    private static List<Atom> allAtoms(Structure s) {
        return new ArrayList<>(s.getAllAtoms());
    }

    private static float distance(Vector3f a, Vector3f b) {
        Vector3f d = new Vector3f(a);
        d.sub(b);
        return d.length();
    }

    private static List<Vector3f> asTheLoopStoresIt(Map<Atom, Vector3f> frame) {
        return frame.entrySet().stream().sorted(Comparator.comparing(Map.Entry::getKey)).map(Map.Entry::getValue).collect(Collectors.toList());
    }

    // ---------------------------------------------------------------- 1, a frame holds every atom once

    private static void assertEveryAtomOnce(NetworkFixture.Prepared p) throws Exception {
        Map<Atom, Vector3f> frame = p.frame(7, 5f);
        List<Atom> all = allAtoms(p.structure);
        List<String> missing = all.stream().filter(a -> !frame.containsKey(a)).limit(6)
                .map(a -> NetworkFixture.id(a.getResidue()) + "/" + a.getName()).collect(Collectors.toList());
        assertEquals("atoms in no frame", new ArrayList<String>(), missing);
        assertEquals(all.size(), frame.size());
        assertEquals("the store's own count", p.structure.getAtomPositions().getSnapshot(0).size(), frame.size());
    }

    @Test
    public void raw4tpoFrameHoldsEveryAtom() throws Exception {
        assertEveryAtomOnce(raw4tpo());
    }

    @Test
    public void cqwWithoutACaFrameHoldsEveryAtom() throws Exception {
        assertEveryAtomOnce(cqwNoCa());
    }

    @Test
    public void t3rWithoutACaFrameHoldsEveryAtom() throws Exception {
        assertEveryAtomOnce(t3rNoCa());
    }

    @Test
    public void t3rFrameHoldsEveryAtom() throws Exception {
        assertEveryAtomOnce(t3r());
    }

    @Test
    public void insertionCopyFrameHoldsEveryAtom() throws Exception {
        assertEveryAtomOnce(insertion());
    }

    @Test
    public void outpFrameHoldsEveryAtom() throws Exception {
        assertEveryAtomOnce(outp());
    }

    // ---------------------------------------------------------------- 2, reading by id gives the frame's own value

    private static void assertReadingByIdGivesOwnValue(NetworkFixture.Prepared p) throws Exception {
        Map<Atom, Vector3f> frame = p.frame(7, 5f);
        AtomPositions store = p.structure.getAtomPositions();
        store.addSnapshot(asTheLoopStoresIt(frame));
        int snapshot = store.getSnapshotCount() - 1;
        try {
            int wrong = 0;
            float largest = 0;
            for (Atom a : allAtoms(p.structure)) {
                Vector3f own = frame.get(a);
                if (own == null) {
                    wrong++;
                    continue;
                }
                float d;
                try {
                    d = distance(a.getPosition(snapshot), own);
                } catch (IndexOutOfBoundsException past) {
                    wrong++;
                    continue;
                }
                if (d > CLOSE) {
                    wrong++;
                    largest = Math.max(largest, d);
                }
            }
            assertEquals("atoms reading another atom's place, by up to " + largest + " A", 0, wrong);
        } finally {
            store.removeSnapshot(snapshot);
        }
    }

    @Test
    public void raw4tpoReadingByIdGivesEachAtomsOwnPlace() throws Exception {
        assertReadingByIdGivesOwnValue(raw4tpo());
    }

    @Test
    public void cqwWithoutACaReadingByIdGivesEachAtomsOwnPlace() throws Exception {
        assertReadingByIdGivesOwnValue(cqwNoCa());
    }

    @Test
    public void t3rWithoutACaReadingByIdGivesEachAtomsOwnPlace() throws Exception {
        assertReadingByIdGivesOwnValue(t3rNoCa());
    }

    @Test
    public void t3rReadingByIdGivesEachAtomsOwnPlace() throws Exception {
        assertReadingByIdGivesOwnValue(t3r());
    }

    @Test
    public void insertionCopyReadingByIdGivesEachAtomsOwnPlace() throws Exception {
        assertReadingByIdGivesOwnValue(insertion());
    }

    @Test
    public void outpReadingByIdGivesEachAtomsOwnPlace() throws Exception {
        assertReadingByIdGivesOwnValue(outp());
    }

    /** The store refuses a frame short of an atom, loudly, and holds what it held. */
    @Test
    public void aShortFrameIsRefusedLoudly() throws Exception {
        // its own structure: a store that takes the short frame is spoiled for every other test
        NetworkFixture.Prepared p = prepared("short_frame", NetworkFixture.cqwWithoutACa());
        List<Vector3f> full = new ArrayList<>(p.structure.getAtomPositions().getSnapshot(0));
        List<List<Vector3f>> frames = new ArrayList<>();
        frames.add(full);
        frames.add(new ArrayList<>(full.subList(0, full.size() - 2)));
        EDTStructureModifier.TrajectoryModificationResult result = new EDTStructureModifier.TrajectoryModificationResult(
                frames, new ArrayList<>(), 0, false, 0, 2, new ArrayList<>());
        Method apply = EDTStructureModifier.class.getDeclaredMethod("applyModificationsWithNotification", Structure.class, EDTStructureModifier.TrajectoryModificationResult.class);
        apply.setAccessible(true);
        int before = p.structure.getAtomPositions().getSnapshotCount();
        final Throwable[] thrown = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                apply.invoke(null, p.structure, result);
            } catch (InvocationTargetException ex) {
                thrown[0] = ex.getCause();
            } catch (IllegalAccessException ex) {
                thrown[0] = ex;
            }
        });
        assertEquals("a short frame was stored", before, p.structure.getAtomPositions().getSnapshotCount());
        assertTrue("no loud refusal, or another failure: " + thrown[0], thrown[0] instanceof IllegalStateException && thrown[0].getMessage().contains("atoms"));
    }

    // ---------------------------------------------------------------- 3, at zero displacement every atom stays

    /** A non-preferred atom takes its preferred twin's place, by design: ModeTrajectory says it means to. */
    private static void assertStaysAtZero(NetworkFixture.Prepared p) throws Exception {
        Map<Atom, Vector3f> frame = p.frame(7, 0f);
        int moved = 0;
        int absent = 0;
        for (Atom a : allAtoms(p.structure)) {
            Vector3f at = frame.get(a);
            if (at == null) {
                absent++;
            } else if (distance(at, a.getPosition(0)) > CLOSE) {
                Residue r = a.getResidue();
                boolean nonPreferred = a.getAlternateLocation() != '\0' && a.getAlternateLocation() != r.getPreferredAlternateLocation();
                Atom twin = nonPreferred ? r.getAtoms().stream().filter(t -> t.getName().equals(a.getName())).findFirst().orElse(null) : null;
                if (twin == null || distance(at, twin.getPosition(0)) > CLOSE) {
                    moved++;
                }
            }
        }
        assertEquals("absent from the frame, moved at zero displacement", "0 0", absent + " " + moved);
    }

    @Test
    public void raw4tpoStaysAtZeroDisplacement() throws Exception {
        assertStaysAtZero(raw4tpo());
    }

    @Test
    public void cqwWithoutACaStaysAtZeroDisplacement() throws Exception {
        assertStaysAtZero(cqwNoCa());
    }

    @Test
    public void t3rWithoutACaStaysAtZeroDisplacement() throws Exception {
        assertStaysAtZero(t3rNoCa());
    }

    @Test
    public void t3rStaysAtZeroDisplacement() throws Exception {
        assertStaysAtZero(t3r());
    }

    @Test
    public void insertionCopyStaysAtZeroDisplacement() throws Exception {
        assertStaysAtZero(insertion());
    }

    @Test
    public void outpStaysAtZeroDisplacement() throws Exception {
        assertStaysAtZero(outp());
    }

    // ---------------------------------------------------------------- 4, a non-node never moves

    private static void assertNonNodesDoNotMove(NetworkFixture.Prepared p) throws Exception {
        Set<Residue> nodes = new HashSet<>(NetworkFixture.ruleResidues(p.structure));
        for (float coefficient : new float[]{25f, -25f}) {
            Map<Atom, Vector3f> frame = p.frame(7, coefficient);
            List<String> wrong = new ArrayList<>();
            for (Atom a : allAtoms(p.structure)) {
                if (nodes.contains(a.getResidue())) {
                    continue;
                }
                Vector3f at = frame.get(a);
                if (at == null) {
                    wrong.add(NetworkFixture.id(a.getResidue()) + "/" + a.getName() + " absent");
                } else if (distance(at, a.getPosition(0)) > CLOSE) {
                    wrong.add(NetworkFixture.id(a.getResidue()) + "/" + a.getName() + " moved");
                }
            }
            assertEquals("at " + coefficient, new ArrayList<String>(), wrong.stream().limit(6).collect(Collectors.toList()));
        }
    }

    @Test
    public void raw4tpoSubstrateAndNonNodesDoNotMove() throws Exception {
        assertNonNodesDoNotMove(raw4tpo());
    }

    @Test
    public void cqwWithoutACaItsNonNodesDoNotMove() throws Exception {
        assertNonNodesDoNotMove(cqwNoCa());
    }

    @Test
    public void t3rWithoutACaItsNonNodesDoNotMove() throws Exception {
        assertNonNodesDoNotMove(t3rNoCa());
    }

    @Test
    public void z8oHemeDoesNotMove() throws Exception {
        assertNonNodesDoNotMove(z8o());
    }

    @Test
    public void aChainNotChosenDoesNotMove() throws Exception {
        assertNonNodesDoNotMove(t3rChainA());
    }

    @Test
    public void insertionCopyItsNonNodesDoNotMove() throws Exception {
        assertNonNodesDoNotMove(insertion());
    }

    @Test
    public void t3rItsNonNodesDoNotMove() throws Exception {
        assertNonNodesDoNotMove(t3r());
    }

    @Test
    public void outpItsNonNodesDoNotMove() throws Exception {
        assertNonNodesDoNotMove(outp());
    }

    /** The frames the Suggest ranking and the SNMV read: the same rule. */
    @Test
    public void raw4tpoRankingFrameDoesNotMoveTheSubstrate() throws Exception {
        NetworkFixture.Prepared p = raw4tpo();
        Residue substrate = p.structure.getChain("A").getResidue("505");
        Map<Atom, Vector3f> frame = p.trajectory.localCompSnapshotRebuildSC(p.nodes, new ArrayList<>(Arrays.asList(NetworkFixture.mode(p.result, 7))), new ArrayList<>(Arrays.asList(25f)));
        List<String> moved = substrate.getAtoms().stream().filter(a -> frame.containsKey(a) && distance(frame.get(a), a.getPosition(0)) > CLOSE)
                .map(Atom::getName).collect(Collectors.toList());
        assertEquals(new ArrayList<String>(), moved);
    }

    // ---------------------------------------------------------------- 5, a node's CA goes where the displacement says

    private static void assertCaFollowsTheDisplacement(NetworkFixture.Prepared p) throws Exception {
        NMA mode = NetworkFixture.mode(p.result, 7);
        Map<Atom, Vector3f> ca = p.caOnly(7, 25f);
        Map<Atom, Vector3f> frame = p.frame(7, 25f);
        Map<Atom, Vector3f> vibrational = mode.getVibrationalAtomMap();
        int off = 0;
        int offInFrame = 0;
        for (Atom a : p.nodes) {
            // the modes are in nanometres, the coordinates in Angstrom: the trajectory's own arithmetic
            Vector3f vibration = vibrational.get(a);
            Vector3f base = a.getPosition(0);
            Vector3f wanted = new Vector3f((base.x * 0.1f + vibration.x * 25f) / 0.1f, (base.y * 0.1f + vibration.y * 25f) / 0.1f, (base.z * 0.1f + vibration.z * 25f) / 0.1f);
            if (distance(ca.get(a), wanted) > CLOSE) {
                off++;
            }
            if (distance(frame.get(a), ca.get(a)) > CLOSE) {
                offInFrame++;
            }
        }
        assertEquals("CA off its displacement, CA moved by the side-chain rebuild", "0 0", off + " " + offInFrame);
    }

    @Test
    public void outpCaFollowsTheDisplacement() throws Exception {
        assertCaFollowsTheDisplacement(outp());
    }

    @Test
    public void raw4tpoCaFollowsTheDisplacement() throws Exception {
        assertCaFollowsTheDisplacement(raw4tpo());
    }

    @Test
    public void t3rCaFollowsTheDisplacementWithAlternateLocations() throws Exception {
        assertCaFollowsTheDisplacement(t3r());
    }

    @Test
    public void cqwWithoutACaCaFollowsTheDisplacement() throws Exception {
        assertCaFollowsTheDisplacement(cqwNoCa());
    }

    @Test
    public void t3rWithoutACaCaFollowsTheDisplacement() throws Exception {
        assertCaFollowsTheDisplacement(t3rNoCa());
    }

    @Test
    public void insertionCopyCaFollowsTheDisplacement() throws Exception {
        assertCaFollowsTheDisplacement(insertion());
    }

    // ---------------------------------------------------------------- 6, a merged residue moves as one

    @Test
    public void theMergedResidueMovesAsOne() throws Exception {
        NetworkFixture.Prepared p = insertion();
        Residue merged = p.structure.getChain("A").getResidue("99");
        List<Atom> atoms = new ArrayList<>(merged.getAtoms());
        Map<Atom, Vector3f> frame = p.frame(7, 25f);
        Atom first = merged.getAlphaCarbon();
        assertTrue("the first CA moved", distance(frame.get(first), first.getPosition(0)) > 0.01f);
        // the CA is placed at its own displaced place and the rest of the residue by the window's fit: measured from N
        Atom n = atoms.stream().filter(a -> a.getName().equals("N")).findFirst().get();
        int stretched = 0;
        for (Atom a : atoms) {
            if (a != first && Math.abs(distance(frame.get(a), frame.get(n)) - distance(a.getPosition(0), n.getPosition(0))) > 0.01f) {
                stretched++;
            }
        }
        assertEquals("atoms of the merged residue that left it, its second CA among them", 0, stretched);
    }

    /**
     * Stage C item 11 (apply 97 B2-2): in the frames the Suggest ranking and the SNMV read (localCompSnapshotRebuildSC),
     * the merged residue moves as one too: its second CA, no node, with the rest of it (it stayed at its initial place).
     */
    @Test
    public void theMergedResidueMovesAsOneInTheRankingFrames() throws Exception {
        NetworkFixture.Prepared p = insertion();
        Residue merged = p.structure.getChain("A").getResidue("99");
        List<Atom> atoms = new ArrayList<>(merged.getAtoms());
        Map<Atom, Vector3f> frame = p.trajectory.localCompSnapshotRebuildSC(p.nodes,
                new ArrayList<>(Arrays.asList(NetworkFixture.mode(p.result, 7))), new ArrayList<>(Arrays.asList(25f)));
        Atom first = merged.getAlphaCarbon();
        assertTrue("the first CA moved", distance(frame.get(first), first.getPosition(0)) > 0.01f);
        Atom n = atoms.stream().filter(a -> a.getName().equals("N")).findFirst().get();
        int stretched = 0;
        for (Atom a : atoms) {
            if (a != first && frame.containsKey(a)
                    && Math.abs(distance(frame.get(a), frame.get(n)) - distance(a.getPosition(0), n.getPosition(0))) > 0.01f) {
                stretched++;
            }
        }
        assertEquals("atoms of the merged residue that left it, its second CA among them", 0, stretched);
    }

    // ---------------------------------------------------------------- 7, map and list agree, on the application's own path

    private static void assertMapAndListAgree(NetworkFixture.Prepared p) throws Exception {
        p.trajectory.setTrajRange(2);
        EDTStructureModifier.TrajectoryModificationResult result = p.trajectory.compTrajectoryUnified(new LinkedHashSet<>(Arrays.asList(NetworkFixture.mode(p.result, 7))), null);
        assertTrue("no frames", !result.getSnapshots().isEmpty());
        int atoms = p.structure.getAtomPositions().getSnapshot(0).size();
        Map<Integer, Map<Atom, Vector3f>> maps = p.trajectory.getCurrSnapMapBySnapId();
        assertTrue("maps of frames", !maps.isEmpty() && maps.size() <= result.getSnapshots().size());
        for (Integer id : new java.util.TreeSet<>(maps.keySet())) {
            // the loop keys its maps by the number of frames so far: frame k is list k - 1
            List<Vector3f> list = result.getSnapshots().get(id - 1);
            assertEquals("frame " + id + " holds every atom", atoms, list.size());
            Map<Atom, Vector3f> map = maps.get(id);
            for (Atom a : allAtoms(p.structure)) {
                assertTrue(a + " in the map of frame " + id, map.containsKey(a));
                assertEquals(a + " in frame " + id, 0f, distance(list.get(a.getId()), map.get(a)), CLOSE);
            }
        }
    }

    @Test
    public void raw4tpoMapAndListAgree() throws Exception {
        assertMapAndListAgree(raw4tpo());
    }

    @Test
    public void cqwWithoutACaMapAndListAgree() throws Exception {
        assertMapAndListAgree(cqwNoCa());
    }

    @Test
    public void outpMapAndListAgree() throws Exception {
        assertMapAndListAgree(outp());
    }

    @Test
    public void t3rWithoutACaMapAndListAgree() throws Exception {
        assertMapAndListAgree(t3rNoCa());
    }

    @Test
    public void t3rMapAndListAgree() throws Exception {
        assertMapAndListAgree(t3r());
    }

    @Test
    public void insertionCopyMapAndListAgree() throws Exception {
        assertMapAndListAgree(insertion());
    }

    // ---------------------------------------------------------------- 8, a saved trajectory reopens the same

    private static void assertSavedFrameReopens(NetworkFixture.Prepared p) throws Exception {
        Map<Atom, Vector3f> frame = p.frame(7, 5f);
        AtomPositions store = p.structure.getAtomPositions();
        store.addSnapshot(asTheLoopStoresIt(frame));
        int snapshot = store.getSnapshotCount() - 1;
        try {
            StorableNMATrajectory saved = new StorableNMATrajectory(5f, 1, NetworkFixture.chosenChains(p.structure), "", store.getSnapshotCount(), 0, new ArrayList<>(Arrays.asList(7)), store, false);
            Method read = cz.caver.nma.NMAController.class.getDeclaredMethod("convertSerializableSnapshot", List.class);
            read.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<Vector3f> back = (List<Vector3f>) read.invoke(NetworkFixture.nma, saved.atomPositionsData.get(snapshot));
            assertEquals("the saved frame holds every atom", store.getSnapshot(0).size(), back.size());
            int wrong = 0;
            for (Atom a : allAtoms(p.structure)) {
                if (distance(back.get(a.getId()), frame.get(a)) > CLOSE) {
                    wrong++;
                }
            }
            assertEquals("atoms off their place in the reopened frame", 0, wrong);
        } finally {
            store.removeSnapshot(snapshot);
        }
    }

    @Test
    public void raw4tpoSavedFrameReopensTheSame() throws Exception {
        assertSavedFrameReopens(raw4tpo());
    }

    @Test
    public void t3rSavedFrameReopensTheSame() throws Exception {
        assertSavedFrameReopens(t3r());
    }

    @Test
    public void outpSavedFrameReopensTheSame() throws Exception {
        assertSavedFrameReopens(outp());
    }

    @Test
    public void cqwWithoutACaSavedFrameReopensTheSame() throws Exception {
        assertSavedFrameReopens(cqwNoCa());
    }

    @Test
    public void t3rWithoutACaSavedFrameReopensTheSame() throws Exception {
        assertSavedFrameReopens(t3rNoCa());
    }

    @Test
    public void insertionCopySavedFrameReopensTheSame() throws Exception {
        assertSavedFrameReopens(insertion());
    }

    // ---------------------------------------------------------------- 9, exported frames hold every atom in its place

    private static void assertExportedFrame(NetworkFixture.Prepared p) throws Exception {
        Map<Atom, Vector3f> frame = p.frame(7, 5f);
        AtomPositions store = p.structure.getAtomPositions();
        store.addSnapshot(asTheLoopStoresIt(frame));
        int snapshot = store.getSnapshotCount() - 1;
        try {
            File file = new File(RoundTrip.folder("exported"), p.structure.getName() + ".pdb");
            new PDBStructureExporter().exportStructure(p.structure, snapshot, file, false);
            Map<Integer, Atom> bySerial = new HashMap<>();
            for (Atom a : allAtoms(p.structure)) {
                bySerial.put(a.getSerialNumber(), a);
            }
            int lines = 0;
            int wrong = 0;
            for (String l : Files.readAllLines(file.toPath())) {
                if (l.startsWith("ATOM") || l.startsWith("HETATM")) {
                    lines++;
                    Atom a = bySerial.get(Integer.parseInt(l.substring(6, 11).trim()));
                    Vector3f written = new Vector3f(Float.parseFloat(l.substring(30, 38)), Float.parseFloat(l.substring(38, 46)), Float.parseFloat(l.substring(46, 54)));
                    if (a == null || !frame.containsKey(a) || distance(written, frame.get(a)) > 0.002f) {
                        wrong++;
                    }
                }
            }
            assertEquals("lines off their atom's place", 0, wrong);
            assertTrue("the export wrote the atoms", lines >= p.structure.getAtoms().size());
        } finally {
            store.removeSnapshot(snapshot);
        }
    }

    @Test
    public void raw4tpoExportedFrameHoldsEveryAtomInItsPlace() throws Exception {
        assertExportedFrame(raw4tpo());
    }

    @Test
    public void cqwWithoutACaExportedFrameHoldsEveryAtomInItsPlace() throws Exception {
        assertExportedFrame(cqwNoCa());
    }

    @Test
    public void outpExportedFrameHoldsEveryAtomInItsPlace() throws Exception {
        assertExportedFrame(outp());
    }

    @Test
    public void t3rWithoutACaExportedFrameHoldsEveryAtomInItsPlace() throws Exception {
        assertExportedFrame(t3rNoCa());
    }

    @Test
    public void t3rExportedFrameHoldsEveryAtomInItsPlace() throws Exception {
        assertExportedFrame(t3r());
    }

    @Test
    public void insertionCopyExportedFrameHoldsEveryAtomInItsPlace() throws Exception {
        assertExportedFrame(insertion());
    }
}
