package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.StorableTunnel;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import com.caversoft.tunnel.model.TunnelSnapshot;
import cz.caver.nma.NMAController;
import cz.caver.nma.StorableNMAChart;
import cz.caver.nma.StorableSuggestionResult;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import cz.caver.workspace.LoadContext;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openide.util.Lookup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * (apply 219's review, T1-1 to T1-3) A workspace load gives a saved result to the tunnel it was saved for, never to
 * another tunnel that happens to share its name, its CAVER id or this run's internal id:
 * <ul>
 * <li>T1-1: a saved ranking is restored only on the tunnel the load bound the saved chart's active tunnel to, not on a
 * tunnel of another set with the same name (CAVER names tunnels by priority, so every set has a tun_cl_001_1);</li>
 * <li>T1-2: a chart file is never taken by this run's internal id, which a file of another tunnel can carry by its
 * CAVER id;</li>
 * <li>T1-3: without the load's binding, the saved active tunnel is looked for only in its own structure's tunnel sets,
 * by its CAVER id and its saved name, and only when one tunnel matches.</li>
 * <li>(apply 220's review, F1, F2 and F4) a chart file named without a tunnel set goes to a tunnel only when exactly
 * one of the structure's tunnels can take it, in the load's binding and in the directory scan; a tunnel of another
 * structure takes no chart file of this one.</li>
 * </ul>
 * The class removes its structures and tunnel sets at the end of each test.
 */
public class LoadedTunnelIdentityTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static TunnelController tunnels;

    @BeforeClass
    public static void install() throws Exception {
        NetworkFixture.install(AsyncTrackingTest.RecordingDialogs.class);
        tunnels = Lookup.getDefault().lookup(TunnelController.class);
    }

    @AfterClass
    public static void uninstall() throws Exception {
        NetworkFixture.uninstall();
    }

    @After
    public void close() throws Exception {
        SafePoints.clear();
        ChartStopTest.waitForCharts();
        for (Structure s : new ArrayList<>(RoundTrip.structures.getStructures())) {
            forgetSets(s);
            NetworkFixture.close(s);
        }
        ChartStopTest.waitForCharts();
    }

    // ---------------------------------------------------------------- T1-1

    /**
     * The ranking saved for A (set A); after a reopen the display tunnel is B, set B's tunnel with A's very name, and
     * A carries a new id. The load bound the saved chart's active tunnel to A: B must not show A's ranking.
     */
    @Test
    public void aRankingIsNotRestoredOnASameNamedTunnelOfAnotherSet() throws Exception {
        Sets t = sets("ident_rank");
        StorableSuggestionResult saved = t.saved;
        saved.tunnelInternalId = new Tunnel(1).getInternalId();   // the id A had in the saving run
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        boolean restored = restore(t.p.structure, saved, t.a);
        assertNull("nothing for B (it shows A's ranking as its own)",
                NetworkFixture.nma.getSuggestionResult(t.p.structure, t.b.getInternalId()));
        assertFalse("not restored", restored);
        List<String> warns = warnings(from);
        assertEquals("one WARN: " + warns, 1, warns.size());
        assertTrue("it names both sets: " + warns, warns.get(0).contains("SET#A") && warns.get(0).contains("SET#B"));
    }

    /** The control: when the load bound the chart's active tunnel to the display tunnel, its ranking is restored there. */
    @Test
    public void aRankingIsRestoredOnTheTunnelTheLoadBoundItTo() throws Exception {
        Sets t = sets("ident_bound");
        StorableSuggestionResult saved = t.saved;
        saved.tunnelInternalId = new Tunnel(1).getInternalId();
        NetworkFixture.nma.setActiveTunnel(t.a, true);
        SuggestSphereRangeTest.drain();
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        assertTrue("restored", restore(t.p.structure, saved, t.a));
        SuggestionResult back = NetworkFixture.nma.getSuggestionResult(t.p.structure, t.a.getInternalId());
        assertNotNull("on A", back);
        assertEquals(SuggestSphereRangeTest.scores(t.ranking), SuggestSphereRangeTest.scores(back));
        assertNull("nothing for B", NetworkFixture.nma.getSuggestionResult(t.p.structure, t.b.getInternalId()));
        assertEquals("no WARN", new ArrayList<String>(), warnings(from));
    }

    // ---------------------------------------------------------------- T1-2

    /** A file named by a number that is this run's internal id of the tunnel, and another tunnel's CAVER id, is not its file. */
    @Test
    public void aChartFileIsNeverTakenByThisRunsInternalId() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "ident_file");
        Tunnel x = tunnel(s, 3, "tun_cl_003_1");
        File dir = tmp.newFolder("run");
        for (String kind : new String[]{"single-nma", "combine-nma"}) {
            File other = new File(dir, s.getName() + "_" + kind + "_tunnel_" + x.getInternalId() + ".dat");
            assertTrue(other.createNewFile());
        }
        assertNull("SNMV: no file of its own, and the one named by its internal id is not taken",
                locate("locateSnmvFileForTunnel", s, x, dir));
        assertNull("CNMV: the same", locate("locateCnmvFileForTunnel", s, x, dir));
        // its own file, by its CAVER id, is found
        for (String kind : new String[]{"single-nma", "combine-nma"}) {
            assertTrue(new File(dir, s.getName() + "_" + kind + "_tunnel_3.dat").createNewFile());
        }
        assertEquals(s.getName() + "_single-nma_tunnel_3.dat", locate("locateSnmvFileForTunnel", s, x, dir).getName());
        assertEquals(s.getName() + "_combine-nma_tunnel_3.dat", locate("locateCnmvFileForTunnel", s, x, dir).getName());
    }

    // ---------------------------------------------------------------- T1-3

    /** With no binding from the load, a tunnel of another structure with the saved CAVER id and name is not the saved one. */
    @Test
    public void aSavedActiveTunnelIsNeverFoundInAnotherStructure() throws Exception {
        Structure mine = NetworkFixture.open(NetworkFixture.outp(), "ident_mine");
        Structure other = NetworkFixture.open(NetworkFixture.outp(), "ident_other");
        register(mine, 1, "SET#MINE", tunnel(mine, 4, "tun_cl_004_1"));
        Tunnel theirs = tunnel(other, 9, "tun_cl_009_1");
        register(other, 2, "SET#OTHER", theirs);
        assertNull("not the other structure's tunnel", find(mine, stored(9, "tun_cl_009_1"), new LoadContext()));
    }

    /** With no binding, the saved CAVER id and name pick the structure's own tunnel; two that match pick none. */
    @Test
    public void aSavedActiveTunnelIsFoundInItsOwnSetsByItsIdAndName() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "ident_own");
        register(s, 1, "SET#1", tunnel(s, 60, "tun_cl_004_1"));
        Tunnel wanted = tunnel(s, 60, "tun_cl_025_1");
        register(s, 2, "SET#2", wanted);
        assertSame("the CAVER id and the name", wanted, find(s, stored(60, "tun_cl_025_1"), new LoadContext()));
        register(s, 3, "SET#3", tunnel(s, 60, "tun_cl_025_1"));
        int from = RoundTrip.log.lines.size();
        Tunnel taken = find(s, stored(60, "tun_cl_025_1"), new LoadContext());
        assertNotNull("two match: the structure's charts still load (review F5), on one of its own tunnels with the id", taken);
        assertEquals(60, taken.getId());
        assertEquals("one WARN says so: " + RoundTrip.linesWith("stored active tunnel"), 1, warningsWith(from, "stored active tunnel").size());
    }

    /** (review F5) A saved tunnel renamed since: no name matches, its own tunnel with the CAVER id is taken, with one WARN. */
    @Test
    public void aRenamedSavedActiveTunnelIsFoundInItsOwnSetsByItsId() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "ident_renamed");
        Tunnel own = tunnel(s, 60, "tun_cl_025_1_renamed");
        register(s, 1, "SET#1", own);
        int from = RoundTrip.log.lines.size();
        assertSame(own, find(s, stored(60, "tun_cl_025_1"), new LoadContext()));
        assertEquals(1, warningsWith(from, "stored active tunnel").size());
    }

    /**
     * (review F3, F6) Called from the load with no bound tunnel (the load bound the saved chart's active tunnel to none,
     * or the bound tunnel is not the one displayed): no ranking is restored, even on a tunnel that carries the saved
     * name and id, and one WARN says why.
     */
    @Test
    public void aRankingIsNotRestoredFromTheLoadWithoutItsBoundTunnel() throws Exception {
        Sets t = sets("ident_unbound");
        StorableSuggestionResult saved = t.saved;
        NetworkFixture.nma.setActiveTunnel(t.a, true);
        SuggestSphereRangeTest.drain();
        saved.tunnelInternalId = t.a.getInternalId();
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        boolean restored = restore(t.p.structure, saved, null);
        assertNull("nothing on A", NetworkFixture.nma.getSuggestionResult(t.p.structure, t.a.getInternalId()));
        assertFalse("not restored", restored);
        assertEquals("one WARN: " + warnings(from), 1, warnings(from).size());
    }

    /** The control: the load's binding wins, whatever the sets hold. */
    @Test
    public void theLoadsBindingWins() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "ident_bind");
        Tunnel bound = tunnel(s, 60, "tun_cl_025_1");
        register(s, 1, "SET#1", tunnel(s, 60, "tun_cl_025_1"));
        register(s, 2, "SET#2", bound);
        StorableTunnel st = stored(60, "tun_cl_025_1");
        LoadContext context = new LoadContext();
        context.addObject(st, bound);
        assertSame(bound, find(s, st, context));
    }

    // ---------------------------------------------------------------- apply 220's review, F1, F2 and F4

    private static final String[] KINDS = {"single-nma", "combine-nma"};

    /**
     * (review F1) A chart file named without a tunnel set (the first set's name, and every file of a workspace saved
     * before files were named by set) that two of the structure's bound tunnels could take goes to neither: the second
     * set's tunnel, whose own file is missing, does not take the first set's file, and the first set's tunnel, which
     * cannot be told from a former save's, does not keep it either. One WARN for each, naming it.
     */
    @Test
    public void aChartFileNamedWithoutASetThatTwoTunnelsCouldTakeGoesToNeither() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "f1_two");
        Tunnel first = tunnel(s, 60, "tun_cl_004_1");
        Tunnel second = tunnel(s, 60, "tun_cl_025_1");
        register(s, 1, "SET#1", first);
        register(s, 2, "SET#2", second);
        File dir = tmp.newFolder("f1_two");
        for (String kind : KINDS) {
            assertTrue(new File(dir, s.getName() + "_" + kind + "_tunnel_60.dat").createNewFile());
        }
        for (boolean combined : new boolean[]{false, true}) {
            int from = RoundTrip.log.lines.size();
            Map<Tunnel, File> files = bound(s, Arrays.asList(first, second), dir, combined);
            assertTrue("combined " + combined + ": neither takes it: " + files, files.isEmpty());
            List<String> warns = warningsWith(from, "named without a tunnel set");
            assertEquals("one WARN for each: " + warns, 2, warns.size());
            String all = String.join(" | ", warns);
            assertTrue(all, all.contains("tun_cl_004_1 of SET#1 gets no chart") && all.contains("tun_cl_025_1 of SET#2 gets no chart"));
        }
    }

    /**
     * (review F1, the control) Each tunnel takes its own set's file; a former save's file, named without a set, goes to
     * the one bound tunnel that can take it (the saved map holds only the tunnels whose charts were saved).
     */
    @Test
    public void eachTunnelTakesItsOwnSetsFileAndAFormerFileGoesToItsOneTaker() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "f1_own");
        Tunnel first = tunnel(s, 60, "tun_cl_004_1");
        Tunnel second = tunnel(s, 60, "tun_cl_025_1");
        register(s, 1, "SET#1", first);
        register(s, 2, "SET#2", second);
        File both = tmp.newFolder("f1_own");
        File former = tmp.newFolder("f1_former");
        for (String kind : KINDS) {
            assertTrue(new File(both, s.getName() + "_" + kind + "_tunnel_60.dat").createNewFile());
            assertTrue(new File(both, s.getName() + "_" + kind + "_set2_tunnel_60.dat").createNewFile());
            assertTrue(new File(former, s.getName() + "_" + kind + "_tunnel_60.dat").createNewFile());
        }
        for (boolean combined : new boolean[]{false, true}) {
            String kind = combined ? "combine-nma" : "single-nma";
            int from = RoundTrip.log.lines.size();
            Map<Tunnel, File> files = bound(s, Arrays.asList(first, second), both, combined);
            assertEquals(s.getName() + "_" + kind + "_tunnel_60.dat", files.get(first).getName());
            assertEquals(s.getName() + "_" + kind + "_set2_tunnel_60.dat", files.get(second).getName());
            Map<Tunnel, File> one = bound(s, Arrays.asList(second), former, combined);
            assertEquals("the former save's file goes to its one taker", s.getName() + "_" + kind + "_tunnel_60.dat",
                    one.get(second).getName());
            assertEquals("no WARN", new ArrayList<String>(), warningsWith(from, "named without a tunnel set"));
        }
    }

    /**
     * (apply 223, review R2) A tunnel whose saved dataset holds no items had no chart when the workspace was saved: it
     * takes no file named without a set unless it is its own and no tunnel with data reaches it, and it keeps no other
     * tunnel from its own. The first set's tunnel keeps its file beside a later set's tunnel without data; that later
     * tunnel alone takes nothing; a former save's file goes to the one tunnel with data, not to the first set's tunnel
     * without data whose name it has. No WARN in these cases.
     */
    @Test
    public void aTunnelWithoutSavedDataTakesNoOtherTunnelsFile() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "r2");
        Tunnel first = tunnel(s, 60, "tun_cl_004_1");
        Tunnel second = tunnel(s, 60, "tun_cl_025_1");
        register(s, 1, "SET#1", first);
        register(s, 2, "SET#2", second);
        File dir = tmp.newFolder("r2");
        for (String kind : KINDS) {
            assertTrue(new File(dir, s.getName() + "_" + kind + "_tunnel_60.dat").createNewFile());
        }
        for (boolean combined : new boolean[]{false, true}) {
            String name = s.getName() + "_" + (combined ? "combine-nma" : "single-nma") + "_tunnel_60.dat";
            int from = RoundTrip.log.lines.size();
            Map<Tunnel, File> files = bound(s, Arrays.asList(first, second), Collections.singleton(second), dir, combined);
            assertEquals("combined " + combined + ": the first set's tunnel keeps its own file: " + files, name,
                    files.get(first) == null ? null : files.get(first).getName());
            assertEquals("the later set's tunnel without data takes nothing: " + files, 1, files.size());
            Map<Tunnel, File> former = bound(s, Arrays.asList(first, second), Collections.singleton(first), dir, combined);
            assertEquals("a former save's file goes to the one tunnel with data: " + former, name,
                    former.get(second) == null ? null : former.get(second).getName());
            assertEquals(1, former.size());
            assertEquals("no WARN", new ArrayList<String>(), warningsWith(from, "named without a tunnel set"));
            // (apply 223's review, R1) alone, the later set's tunnel without data takes nothing, and the user is told
            int fromAlone = RoundTrip.log.lines.size();
            Map<Tunnel, File> alone = bound(s, Arrays.asList(second), Collections.singleton(second), dir, combined);
            assertTrue("alone, the later set's tunnel without data takes nothing: " + alone, alone.isEmpty());
            List<String> warns = warningsWith(fromAlone, "named without a tunnel set");
            assertEquals("one WARN names the file it does not get: " + warns, 1, warns.size());
            assertTrue(warns.get(0), warns.get(0).contains(name) && warns.get(0).contains("tun_cl_025_1 of SET#2 gets no chart"));
        }
    }

    /**
     * (apply 223's review, R1) A saved chart map keeps one dataset per tunnel, whichever variant the save met last: a
     * tunnel with an empty variant beside one with data can be saved without data while its file was written. So two
     * tunnels without saved data that reach one file named without a set cannot be told apart: neither gets it, one WARN
     * each. One such tunnel alone keeps the file when it has its own name (the first set's).
     */
    @Test
    public void aFileThatTwoTunnelsWithoutSavedDataReachGoesToNeither() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "r1");
        Tunnel first = tunnel(s, 60, "tun_cl_004_1");
        Tunnel eighth = tunnel(s, 60, "tun_cl_025_1");
        register(s, 1, "SET#1", first);
        register(s, 2, "SET#8", eighth);
        File dir = tmp.newFolder("r1");
        for (String kind : KINDS) {
            assertTrue(new File(dir, s.getName() + "_" + kind + "_tunnel_60.dat").createNewFile());
        }
        Set<Tunnel> neither = new HashSet<>(Arrays.asList(first, eighth));
        for (boolean combined : new boolean[]{false, true}) {
            String name = s.getName() + "_" + (combined ? "combine-nma" : "single-nma") + "_tunnel_60.dat";
            int from = RoundTrip.log.lines.size();
            Map<Tunnel, File> files = bound(s, Arrays.asList(first, eighth), neither, dir, combined);
            assertTrue("combined " + combined + ": neither takes it: " + files, files.isEmpty());
            List<String> warns = warningsWith(from, "named without a tunnel set");
            assertEquals("one WARN for each: " + warns, 2, warns.size());
            String all = String.join(" | ", warns);
            assertTrue(all, all.contains("tun_cl_004_1 of SET#1 gets no chart") && all.contains("tun_cl_025_1 of SET#8 gets no chart"));
            Map<Tunnel, File> own = bound(s, Arrays.asList(first), Collections.singleton(first), dir, combined);
            assertEquals("the first set's tunnel alone keeps its own file: " + own, name,
                    own.get(first) == null ? null : own.get(first).getName());
        }
    }

    /**
     * (review F2) The directory scan (a workspace with no saved datasets map, or none of whose entries bound): a file
     * named by a CAVER id two of the structure's tunnels share goes to neither, with one WARN naming the file and both
     * tunnels; a file of a CAVER id one tunnel has goes to it.
     */
    @Test
    public void theScansFileOfACaverIdTwoTunnelsShareGoesToNeither() throws Exception {
        Structure s = NetworkFixture.open(NetworkFixture.outp(), "f2_two");
        Tunnel first = tunnel(s, 60, "tun_cl_004_1");
        Tunnel second = tunnel(s, 60, "tun_cl_025_1");
        Tunnel alone = tunnel(s, 7, "tun_cl_007_1");
        register(s, 1, "SET#1", first);
        register(s, 2, "SET#2", second);
        register(s, 3, "SET#3", alone);
        File dir = tmp.newFolder("f2_two");
        for (boolean combined : new boolean[]{false, true}) {
            String kind = combined ? "combine-nma" : "single-nma";
            File shared = new File(dir, s.getName() + "_" + kind + "_tunnel_60.dat");
            File own = new File(dir, s.getName() + "_" + kind + "_tunnel_7.dat");
            assertTrue(shared.createNewFile() && own.createNewFile());
            Map<Integer, File> bySuffix = new LinkedHashMap<>();
            bySuffix.put(60, shared);
            bySuffix.put(7, own);
            int from = RoundTrip.log.lines.size();
            Map<Tunnel, File> files = scanned(s, bySuffix, combined);
            assertEquals("combined " + combined + ": only the CAVER id one tunnel has: " + files, 1, files.size());
            assertEquals(own, files.get(alone));
            List<String> warns = warningsWith(from, "named without a tunnel set");
            assertEquals("one WARN: " + warns, 1, warns.size());
            assertTrue(warns.get(0), warns.get(0).contains(shared.getName()) && warns.get(0).contains("tun_cl_004_1 of SET#1")
                    && warns.get(0).contains("tun_cl_025_1 of SET#2") && warns.get(0).contains("none of them gets"));
        }
    }

    /**
     * (review F4) A saved chart's datasets map holds the datasets of every structure's tunnels: a tunnel of another
     * structure takes no chart file of this one, even one named by its CAVER id; this structure's own tunnel keeps it.
     */
    @Test
    public void aTunnelOfAnotherStructureTakesNoChartFileOfThisOne() throws Exception {
        Structure mine = NetworkFixture.open(NetworkFixture.outp(), "f4_mine");
        Structure other = NetworkFixture.open(NetworkFixture.outp(), "f4_other");
        Tunnel own = tunnel(mine, 4, "tun_cl_004_1");
        register(mine, 1, "SET#MINE", own);
        Tunnel theirs = tunnel(other, 4, "tun_cl_004_1");
        register(other, 2, "SET#OTHER", theirs);
        File dir = tmp.newFolder("f4");
        for (String kind : KINDS) {
            assertTrue(new File(dir, mine.getName() + "_" + kind + "_tunnel_4.dat").createNewFile());
        }
        for (boolean combined : new boolean[]{false, true}) {
            String kind = combined ? "combine-nma" : "single-nma";
            Map<Tunnel, File> files = bound(mine, Arrays.asList(theirs, own), dir, combined);
            assertNull("combined " + combined + ": the other structure's tunnel takes nothing: " + files, files.get(theirs));
            assertEquals(mine.getName() + "_" + kind + "_tunnel_4.dat", files.get(own).getName());
            assertEquals(1, files.size());
        }
    }

    /**
     * (apply 222's review, R6) The directory scan reads only files named without a set: a file named for a tunnel set
     * (from the second set on) is given to no tunnel there, and one WARN names it.
     */
    @Test
    public void theScanNamesTheSetFilesItDoesNotRead() throws Exception {
        File dir = tmp.newFolder("r6");
        for (String kind : KINDS) {
            assertTrue(new File(dir, "r6_" + kind + "_set2_tunnel_7.dat").createNewFile());
            assertTrue(new File(dir, "r6_" + kind + "_tunnel_7.dat").createNewFile());
            int from = RoundTrip.log.lines.size();
            Map<Integer, File> found = scan(kind, dir);
            assertEquals("the file named without a set only: " + found, 1, found.size());
            assertEquals("r6_" + kind + "_tunnel_7.dat", found.get(7).getName());
            List<String> warns = warningsWith(from, "r6_" + kind + "_set2_tunnel_7.dat");
            assertEquals("one WARN names the set's file: " + warns, 1, warns.size());
        }
    }

    // ---------------------------------------------------------------- the sets

    private static final class Sets {
        ChartContextTest.Prepared p;
        Tunnel a;
        Tunnel b;
        SuggestionResult ranking;
        StorableSuggestionResult saved;
    }

    /** A with a whole-tunnel ranking, saved, in set A; then B, active, with A's name, in set B. */
    private static Sets sets(String name) throws Exception {
        Sets t = new Sets();
        t.p = new ChartContextTest().prepare(name);
        t.a = t.p.tunnel;
        t.ranking = SuggestSphereRangeTest.suggest(t.p, SuggestSphereRangeTest.CALPHA);
        t.saved = save(t.p.structure);
        assertEquals(t.a.getName(), t.saved.tunnelName);
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : t.a.getTunnelSnapshotById(0).getSpheres().subList(0, 20)) {
            spheres.add(new Vector4f(v));
        }
        t.b = SuggestSphereRangeTest.withTunnel(t.p, t.a.getName(), spheres);
        TunnelResult setA = t.a.getTunnelResult();
        setA.setName("SET#A");
        setA.addTunnel(t.a);
        TunnelResult setB = new TunnelResult();
        setB.setName("SET#B");
        setB.addTunnel(t.b);
        tunnels.addTunnelResult(t.p.structure, setA);
        tunnels.addTunnelResult(t.p.structure, setB);
        assertEquals("B is active", t.b, NetworkFixture.nma.getActiveTunnelByStruct(t.p.structure));
        return t;
    }

    private static Tunnel tunnel(Structure s, int caverId, String name) {
        TunnelSnapshot snapshot = new TunnelSnapshot(1, 0);
        snapshot.addSphere(new Vector4f(0f, 0f, 0f, 1.5f));
        Tunnel t = new Tunnel(caverId) {
            @Override
            public Structure getStructure() {
                return s;
            }
        };
        t.setName(name);
        t.addTunnelSnapshot(snapshot);
        return t;
    }

    private static void register(Structure s, int id, String name, Tunnel t) {
        TunnelResult set = TunnelSetsSharingCaverIdTest.setOf(s, id, name, t);
        tunnels.addTunnelResult(s, set);
    }

    private static StorableTunnel stored(int id, String name) {
        StorableTunnel st = new StorableTunnel();
        st.id = id;
        st.name = name;
        return st;
    }

    @SuppressWarnings("unchecked")
    private static void forgetSets(Structure s) throws Exception {
        Field f = TunnelController.class.getDeclaredField("tunnelResults");
        f.setAccessible(true);
        ((Map<Structure, List<TunnelResult>>) f.get(tunnels)).remove(s);
    }

    private static List<String> warnings(int from) {
        return warningsWith(from, "SNMV ranking");
    }

    private static List<String> warningsWith(int from, String fragment) {
        List<String> out = new ArrayList<>();
        for (String line : RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size())) {
            if (line.startsWith("WARN|") && line.contains(fragment)) {
                out.add(line);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- the controller's steps

    private static StorableSuggestionResult save(Structure s) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("toStorableSuggestionResult", Structure.class);
        m.setAccessible(true);
        StorableSuggestionResult saved = (StorableSuggestionResult) m.invoke(NetworkFixture.nma, s);
        assertNotNull("a ranking to save", saved);
        return saved;
    }

    private static boolean restore(Structure s, StorableSuggestionResult saved, Tunnel ranked) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("restoreSuggestionResult", Structure.class,
                StorableSuggestionResult.class, Tunnel.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(NetworkFixture.nma, s, saved, ranked);
    }

    private static File locate(String method, Structure s, Tunnel t, File dir) throws Exception {
        Method m = NMAController.class.getDeclaredMethod(method, Structure.class, Tunnel.class, File.class);
        m.setAccessible(true);
        return (File) m.invoke(NetworkFixture.nma, s, t, dir);
    }

    private static Map<Tunnel, File> bound(Structure s, List<Tunnel> bound, File dir, boolean combined) throws Exception {
        return bound(s, bound, Collections.<Tunnel>emptySet(), dir, combined);
    }

    /** The load's binding step; withoutData: the bound tunnels whose saved dataset holds no items. */
    @SuppressWarnings("unchecked")
    private static Map<Tunnel, File> bound(Structure s, List<Tunnel> bound, Set<Tunnel> withoutData, File dir,
            boolean combined) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("chartFilesOfBoundTunnels", Structure.class, List.class,
                Set.class, File.class, boolean.class);
        m.setAccessible(true);
        return (Map<Tunnel, File>) m.invoke(NetworkFixture.nma, s, bound, withoutData, dir, combined);
    }

    @SuppressWarnings("unchecked")
    private static Map<Tunnel, File> scanned(Structure s, Map<Integer, File> bySuffix, boolean combined) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("chartFilesByCaverId", Structure.class, Map.class, Set.class,
                boolean.class);
        m.setAccessible(true);
        return (Map<Tunnel, File>) m.invoke(NetworkFixture.nma, s, bySuffix, new HashSet<Tunnel>(), combined);
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, File> scan(String kind, File dir) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("findAllTunnelSpecificFiles", String.class, File.class);
        m.setAccessible(true);
        return (Map<Integer, File>) m.invoke(NetworkFixture.nma, kind, dir);
    }

    private static Tunnel find(Structure s, StorableTunnel st, LoadContext context) throws Exception {
        StorableNMAChart chart = new StorableNMAChart();
        chart.activeTunnel = Optional.of(st);
        Set<TunnelResult> all = new HashSet<>(tunnels.getTunnelResults());
        Method m = NMAController.class.getDeclaredMethod("findStoredActiveTunnel", StorableNMAChart.class, Structure.class,
                Set.class, LoadContext.class);
        m.setAccessible(true);
        return (Tunnel) m.invoke(NetworkFixture.nma, chart, s, all, context);
    }
}
