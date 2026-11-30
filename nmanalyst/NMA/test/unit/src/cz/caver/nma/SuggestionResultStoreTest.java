package cz.caver.nma;

import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SphereRange;
import cz.caver.nma.model.NMA;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

/**
 * The in-memory rankings, filed by structure, then by tunnel and sphere range (none: the whole tunnel). A range ranking
 * never replaces the whole-tunnel one, nor the reverse: each is kept under its own key, and each tunnel shows the last
 * stored for it. No lookup falls back to another key: a shown key whose ranking is gone gives nothing.
 */
public class SuggestionResultStoreTest {

    private static final SphereRange OUTER = SphereRange.of(38, 55);
    private static final SphereRange GATE = SphereRange.of(45, 55);

    @Test
    public void aRangeRankingIsKeptBesideTheWholeTunnelsAndShown() throws Exception {
        SuggestionResultStore store = new SuggestionResultStore();
        Structure s = structure(1);
        SuggestionResult whole = result(s, 7, null, 100);
        SuggestionResult outer = result(s, 7, OUTER, 200);
        store.store(whole, 10);
        assertSame(whole, store.shown(s, 7));
        store.store(outer, 10);
        assertSame("the tunnel shows the range ranking", outer, store.shown(s, 7));
        assertSame("the whole tunnel's is kept, the same object", whole, store.get(s, 7, null));
        assertSame(outer, store.get(s, 7, OUTER));
        assertNull("no ranking under a range not computed", store.get(s, 7, GATE));
        assertEquals(new HashSet<>(Collections.singletonList(7)), store.tunnelIds(s));
        SuggestionResult gate = result(s, 7, GATE, 300);
        store.store(gate, 10);
        assertSame(gate, store.shown(s, 7));
        assertSame("the first range is kept", outer, store.get(s, 7, OUTER));
        SuggestionResult wholeAgain = result(s, 7, null, 400);
        store.store(wholeAgain, 10);
        assertSame("the whole tunnel shown again", wholeAgain, store.shown(s, 7));
        assertSame(gate, store.get(s, 7, GATE));
    }

    @Test
    public void tunnelsAndStructuresKeepTheirOwnRankings() throws Exception {
        SuggestionResultStore store = new SuggestionResultStore();
        Structure s = structure(1);
        Structure t = structure(2);
        SuggestionResult sOuter = result(s, 7, OUTER, 100);
        SuggestionResult sOther = result(s, 8, null, 110);
        SuggestionResult tWhole = result(t, 7, null, 120);
        store.store(sOuter, 10);
        store.store(sOther, 10);
        store.store(tWhole, 10);
        assertSame(sOuter, store.shown(s, 7));
        assertSame(sOther, store.shown(s, 8));
        assertSame(tWhole, store.shown(t, 7));
        assertNull("t's tunnel 7 has no range ranking", store.get(t, 7, OUTER));
        assertNull("s's tunnel 7 has no whole-tunnel ranking", store.get(s, 7, null));
        assertEquals(new HashSet<>(Arrays.asList(7, 8)), store.tunnelIds(s));
    }

    @Test
    public void clearingATunnelClearsBothItsRankings() throws Exception {
        SuggestionResultStore store = new SuggestionResultStore();
        Structure s = structure(1);
        store.store(result(s, 7, null, 100), 10);
        store.store(result(s, 7, OUTER, 200), 10);
        SuggestionResult other = result(s, 8, null, 300);
        store.store(other, 10);
        assertEquals(2, store.clearTunnel(s, 7));
        assertNull(store.shown(s, 7));
        assertNull(store.get(s, 7, null));
        assertNull(store.get(s, 7, OUTER));
        assertSame(other, store.shown(s, 8));
        assertEquals(Collections.singleton(8), store.tunnelIds(s));
        assertEquals(1, store.clearAll(s));
        assertNull(store.shown(s, 8));
        assertEquals(Collections.emptySet(), store.tunnelIds(s));
    }

    @Test
    public void evictionTakesTheOldestNotShownAndNeverStandsInAnotherKey() throws Exception {
        SuggestionResultStore store = new SuggestionResultStore();
        Structure s = structure(1);
        SuggestionResult whole = result(s, 7, null, 300);
        // the range ranking stored last, so shown, but computed earliest, so the oldest
        SuggestionResult outer = result(s, 7, OUTER, 100);
        store.store(whole, 3);
        store.store(outer, 3);
        store.store(result(s, 8, null, 400), 3);
        assertSame(outer, store.shown(s, 7));
        // the kept rankings are full: the oldest that no tunnel shows goes, the whole tunnel's of tunnel 7
        store.store(result(s, 9, null, 500), 3);
        assertNull("the whole tunnel's went, and the range ranking does not answer for it", store.get(s, 7, null));
        assertSame(outer, store.shown(s, 7));
        assertSame(outer, store.get(s, 7, OUTER));
        // the shown rankings are full: the oldest shown goes, as before; nothing stands in for it
        store.store(result(s, 10, null, 600), 3);
        assertNull("tunnel 7 shows nothing", store.shown(s, 7));
        assertNull(store.get(s, 7, OUTER));
        assertNull(store.get(s, 7, null));
    }

    @Test
    public void aRankingPutIntoTheShownMapAloneIsServedUnderItsOwnKeyOnly() throws Exception {
        java.util.Map<Structure, java.util.Map<Integer, SuggestionResult>> shownMap = new java.util.concurrent.ConcurrentHashMap<>();
        SuggestionResultStore store = new SuggestionResultStore(shownMap);
        Structure s = structure(1);
        SuggestionResult whole = result(s, 7, null, 100);
        shownMap.computeIfAbsent(s, k -> new java.util.concurrent.ConcurrentHashMap<>()).put(7, whole);
        assertSame(whole, store.shown(s, 7));
        assertSame(whole, store.get(s, 7, null));
        assertNull(store.get(s, 7, OUTER));
        store.store(result(s, 7, OUTER, 200), 10);
        assertSame("the store's own map is the one given", OUTER, shownMap.get(s).get(7).getSphereRange());
    }

    // ---------------------------------------------------------------- the fixture

    /** A structure with its own id: the store files structures as the controller does, by equality (the id). */
    static Structure structure(int id) throws Exception {
        Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        u.setAccessible(true);
        Structure s = (Structure) ((sun.misc.Unsafe) u.get(null)).allocateInstance(Structure.class);
        Field f = Structure.class.getDeclaredField("id");
        f.setAccessible(true);
        f.setInt(s, id);
        return s;
    }

    static SuggestionResult result(Structure s, int tunnelId, SphereRange range, long time) {
        return new SuggestionResult.Builder().structure(s).tunnelInternalId(tunnelId).tunnelName("t" + tunnelId)
                .rankedModes(new LinkedHashMap<NMA, Double>()).computationTimestamp(time).sphereRange(range).build();
    }
}
