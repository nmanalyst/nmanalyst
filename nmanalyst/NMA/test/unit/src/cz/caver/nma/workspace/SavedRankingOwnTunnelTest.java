package cz.caver.nma.workspace;

import com.caversoft.structure.Structure;
import com.caversoft.tunnel.controller.TunnelController;
import com.caversoft.tunnel.model.Tunnel;
import com.caversoft.tunnel.model.TunnelResult;
import cz.caver.nma.NMAController;
import cz.caver.nma.StorableSuggestionResult;
import cz.caver.nma.SuggestionResult;
import cz.caver.nma.computation.SafePoints;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.vecmath.Vector4f;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.openide.util.Lookup;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * (T2-4, check 213 R1) A saved ranking is restored only on the tunnel it was computed for. A tunnel's internal id comes
 * from one counter of the whole run, so after a reopen another tunnel of the structure can carry the id a ranking was
 * saved with. After the renumbering by name, the restore finds the structure's tunnel that carries the id and restores
 * the ranking only when that tunnel carries the saved name; otherwise one WARN names both and nothing is restored. Two
 * tunnels A and B of one structure, in one of its tunnel sets as a load leaves them, B active; the rankings are
 * whole-tunnel ones, so no range check takes part. The class removes its structures and its set at the end.
 */
public class SavedRankingOwnTunnelTest {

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

    /** A ranking saved for A, with the id B carries now: B shows it today; after the fix nothing, and one WARN names A and B. */
    @Test
    public void aRankingSavedForAnotherTunnelIsNotShownOnTheTunnelCarryingItsId() throws Exception {
        Two t = two("own_other");
        StorableSuggestionResult saved = t.savedForA;
        saved.tunnelInternalId = t.b.getInternalId();
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        boolean restored = restore(t.p.structure, saved);
        assertNull("nothing for B (it shows A's ranking as its own when filed under B's id)",
                NetworkFixture.nma.getSuggestionResult(t.p.structure, t.b.getInternalId()));
        assertFalse("not restored", restored);
        List<String> warns = warnings(from);
        assertEquals("one WARN: " + warns, 1, warns.size());
        assertTrue("it names A and B: " + warns, warns.get(0).contains(t.a.getName()) && warns.get(0).contains(t.b.getName()));
    }

    /** The control: the same ranking naming B, with B's id, still restores on B. */
    @Test
    public void theSameRankingNamingTheTunnelThatCarriesItsIdRestores() throws Exception {
        Two t = two("own_same");
        StorableSuggestionResult saved = t.savedForA;
        saved.tunnelInternalId = t.b.getInternalId();
        saved.tunnelName = t.b.getName();
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        assertTrue("restored", restore(t.p.structure, saved));
        SuggestionResult back = NetworkFixture.nma.getSuggestionResult(t.p.structure, t.b.getInternalId());
        assertNotNull("on B", back);
        assertEquals("the same order and scores", SuggestSphereRangeTest.scores(t.ranking), SuggestSphereRangeTest.scores(back));
        assertEquals("no WARN", new ArrayList<String>(), warnings(from));
    }

    /** A ranking whose id no tunnel of the structure carries is not filed under it to wait: one WARN, nothing restored. */
    @Test
    public void aRankingWhoseIdNoTunnelCarriesIsNotRestored() throws Exception {
        Two t = two("own_none");
        StorableSuggestionResult saved = t.savedForA;
        int none = new Tunnel(1).getInternalId();   // an id no tunnel of the structure carries
        saved.tunnelInternalId = none;
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        boolean restored = restore(t.p.structure, saved);
        assertNull("nothing filed under the id to wait for a tunnel that carries it",
                NetworkFixture.nma.getSuggestionResult(t.p.structure, none));
        assertFalse("not restored", restored);
        List<String> warns = warnings(from);
        assertEquals("one WARN: " + warns, 1, warns.size());
        assertTrue("it names A and the id: " + warns, warns.get(0).contains(t.a.getName()) && warns.get(0).contains(String.valueOf(none)));
    }

    /** The renumbering by name still comes first: A active again under a new id, the ranking saved with an old id is A's. */
    @Test
    public void aRankingOfTheActiveTunnelByNameIsRestoredUnderItsNewId() throws Exception {
        Two t = two("own_renumbered");
        StorableSuggestionResult saved = t.savedForA;
        saved.tunnelInternalId = new Tunnel(1).getInternalId();   // the id A had in the saving run
        NetworkFixture.nma.setActiveTunnel(t.a, true);
        SuggestSphereRangeTest.drain();
        NetworkFixture.nma.clearAllSuggestionResults(t.p.structure);
        int from = RoundTrip.log.lines.size();
        assertTrue("restored", restore(t.p.structure, saved));
        assertNotNull("on A", NetworkFixture.nma.getSuggestionResult(t.p.structure, t.a.getInternalId()));
        assertEquals("no WARN", new ArrayList<String>(), warnings(from));
    }

    // ---------------------------------------------------------------- the two tunnels

    private static final class Two {
        ChartContextTest.Prepared p;
        Tunnel a;
        Tunnel b;
        SuggestionResult ranking;
        StorableSuggestionResult savedForA;
    }

    /** A with a whole-tunnel ranking, saved; then B, active; both in one tunnel set of the structure. */
    private static Two two(String name) throws Exception {
        Two t = new Two();
        t.p = new ChartContextTest().prepare(name);
        t.a = t.p.tunnel;
        t.ranking = SuggestSphereRangeTest.suggest(t.p, SuggestSphereRangeTest.CALPHA);
        t.savedForA = save(t.p.structure);
        assertEquals(t.a.getName(), t.savedForA.tunnelName);
        assertEquals(t.a.getInternalId(), t.savedForA.tunnelInternalId);
        List<Vector4f> spheres = new ArrayList<>();
        for (Vector4f v : t.a.getTunnelSnapshotById(0).getSpheres().subList(0, 20)) {
            spheres.add(new Vector4f(v));
        }
        t.b = SuggestSphereRangeTest.withTunnel(t.p, "tun_" + name + "_b", spheres);
        TunnelResult set = t.a.getTunnelResult();
        set.addTunnel(t.a);
        set.addTunnel(t.b);
        tunnels.addTunnelResult(t.p.structure, set);
        assertTrue(tunnels.tunnelExists(t.a) && tunnels.tunnelExists(t.b));
        assertEquals("B is active", t.b, NetworkFixture.nma.getActiveTunnelByStruct(t.p.structure));
        return t;
    }

    @SuppressWarnings("unchecked")
    private static void forgetSets(Structure s) throws Exception {
        Field f = TunnelController.class.getDeclaredField("tunnelResults");
        f.setAccessible(true);
        ((Map<Structure, List<TunnelResult>>) f.get(tunnels)).remove(s);
    }

    private static List<String> warnings(int from) {
        List<String> out = new ArrayList<>();
        for (String line : RoundTrip.log.lines.subList(from, RoundTrip.log.lines.size())) {
            if (line.startsWith("WARN|") && line.contains("SNMV ranking")) {
                out.add(line);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- the controller's two steps

    private static StorableSuggestionResult save(Structure s) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("toStorableSuggestionResult", Structure.class);
        m.setAccessible(true);
        StorableSuggestionResult saved = (StorableSuggestionResult) m.invoke(NetworkFixture.nma, s);
        assertNotNull("a ranking to save", saved);
        return saved;
    }

    private static boolean restore(Structure s, StorableSuggestionResult saved) throws Exception {
        Method m = NMAController.class.getDeclaredMethod("restoreSuggestionResult", Structure.class, StorableSuggestionResult.class);
        m.setAccessible(true);
        return (Boolean) m.invoke(NetworkFixture.nma, s, saved);
    }
}
