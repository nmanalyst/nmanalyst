package cz.caver.nma;

import com.caversoft.log.Log;
import com.caversoft.structure.Structure;
import cz.caver.nma.computation.SphereRange;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Suggest's rankings of a session, by structure.
 *
 * <p>
 * Two maps. The shown map, the controller's {@code suggestionResultsByStructAndTunnel}, holds each tunnel's ranking on
 * screen, by tunnel id, as it always has; its rule is as before: at the limit, the oldest goes. The kept map holds every
 * ranking computed, by tunnel and sphere range (none: the whole tunnel), so a range ranking never replaces the whole
 * tunnel's, nor the reverse; at the limit the oldest that no tunnel shows goes. No lookup falls back to another key: a
 * key whose ranking has gone gives nothing.</p>
 */
final class SuggestionResultStore {

    private static final Log LOG_NMA = new Log(SuggestionResultStore.class);

    /** A tunnel and a sphere range (null: the whole tunnel). */
    static final class Key {

        final int tunnelId;
        final SphereRange range;

        Key(int tunnelId, SphereRange range) {
            this.tunnelId = tunnelId;
            this.range = range;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key && ((Key) o).tunnelId == tunnelId && Objects.equals(((Key) o).range, range);
        }

        @Override
        public int hashCode() {
            return 31 * tunnelId + Objects.hashCode(range);
        }
    }

    private final Map<Structure, Map<Integer, SuggestionResult>> shown;
    private final Map<Structure, Map<Key, SuggestionResult>> kept = new ConcurrentHashMap<>();

    SuggestionResultStore() {
        this(new ConcurrentHashMap<>());
    }

    /** @param shown the map of each tunnel's shown ranking, by structure then tunnel id, that the store keeps */
    SuggestionResultStore(Map<Structure, Map<Integer, SuggestionResult>> shown) {
        this.shown = shown;
    }

    /** Files the ranking under its tunnel and range, and makes it the one its tunnel shows. */
    synchronized void store(SuggestionResult result, int maxPerStructure) {
        Structure structure = result.getStructure();
        int tunnelId = result.getTunnelInternalId();
        Map<Integer, SuggestionResult> tunnels = shown.computeIfAbsent(structure, k -> new ConcurrentHashMap<>());
        // the shown map's rule, as before: at the limit the oldest goes, before the put
        if (tunnels.size() >= maxPerStructure) {
            evictOldest(tunnels);
        }
        tunnels.put(tunnelId, result);
        Map<Key, SuggestionResult> all = kept.computeIfAbsent(structure, k -> new LinkedHashMap<>());
        Key key = new Key(tunnelId, result.getSphereRange());
        if (!all.containsKey(key) && all.size() >= maxPerStructure) {
            evictOldestNotShown(all, tunnels);
        }
        all.put(key, result);
    }

    /** @return the ranking the tunnel shows, or null */
    synchronized SuggestionResult shown(Structure structure, int tunnelId) {
        Map<Integer, SuggestionResult> tunnels = shown.get(structure);
        return tunnels == null ? null : tunnels.get(tunnelId);
    }

    /** @return the tunnel's ranking over that range (null: the whole tunnel), or null when there is none */
    synchronized SuggestionResult get(Structure structure, int tunnelId, SphereRange range) {
        SuggestionResult onScreen = shown(structure, tunnelId);
        if (onScreen != null && Objects.equals(onScreen.getSphereRange(), range)) {
            return onScreen;
        }
        Map<Key, SuggestionResult> all = kept.get(structure);
        return all == null ? null : all.get(new Key(tunnelId, range));
    }

    /** @return the ids of the tunnels that show a ranking */
    synchronized Set<Integer> tunnelIds(Structure structure) {
        Map<Integer, SuggestionResult> tunnels = shown.get(structure);
        return tunnels == null ? Collections.<Integer>emptySet() : new HashSet<>(tunnels.keySet());
    }

    /** Removes every ranking of the tunnel; @return how many rankings went */
    synchronized int clearTunnel(Structure structure, int tunnelId) {
        Set<SuggestionResult> gone = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        Map<Integer, SuggestionResult> tunnels = shown.get(structure);
        if (tunnels != null) {
            SuggestionResult r = tunnels.remove(tunnelId);
            if (r != null) {
                gone.add(r);
            }
        }
        Map<Key, SuggestionResult> all = kept.get(structure);
        if (all != null) {
            for (Iterator<Map.Entry<Key, SuggestionResult>> it = all.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<Key, SuggestionResult> e = it.next();
                if (e.getKey().tunnelId == tunnelId) {
                    gone.add(e.getValue());
                    it.remove();
                }
            }
        }
        return gone.size();
    }

    /** Removes every ranking of the structure; @return how many tunnels showed one */
    synchronized int clearAll(Structure structure) {
        kept.remove(structure);
        Map<Integer, SuggestionResult> removed = shown.remove(structure);
        return removed == null ? 0 : removed.size();
    }

    private static void evictOldest(Map<Integer, SuggestionResult> tunnels) {
        Map.Entry<Integer, SuggestionResult> oldest = null;
        for (Map.Entry<Integer, SuggestionResult> entry : tunnels.entrySet()) {
            if (oldest == null || entry.getValue().getComputationTimestamp() < oldest.getValue().getComputationTimestamp()) {
                oldest = entry;
            }
        }
        if (oldest != null) {
            tunnels.remove(oldest.getKey());
            LOG_NMA.debug("Evicted oldest suggestion result for tunnel: " + oldest.getValue().getTunnelName());
        }
    }

    private static void evictOldestNotShown(Map<Key, SuggestionResult> all, Map<Integer, SuggestionResult> tunnels) {
        Set<SuggestionResult> onScreen = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        onScreen.addAll(tunnels.values());
        Map.Entry<Key, SuggestionResult> oldest = null;
        for (Map.Entry<Key, SuggestionResult> entry : all.entrySet()) {
            if (onScreen.contains(entry.getValue())) {
                continue;
            }
            if (oldest == null || entry.getValue().getComputationTimestamp() < oldest.getValue().getComputationTimestamp()) {
                oldest = entry;
            }
        }
        if (oldest != null) {
            all.remove(oldest.getKey());
            LOG_NMA.debug("Evicted oldest kept suggestion result for tunnel: " + oldest.getValue().getTunnelName()
                    + (oldest.getKey().range == null ? "" : ", " + oldest.getKey().range.label()));
        }
    }
}
